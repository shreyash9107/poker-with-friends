package com.pokerfriends.engine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Texas Hold'em No-Limit rules. Not thread-safe: callers must synchronize. */
public class PokerTable {

    public static final int MAX_PLAYERS = 8;

    private final Supplier<Deck> deckFactory;
    private final List<Player> seats = new ArrayList<>();
    private final List<Card> community = new ArrayList<>(5);
    private TableSettings settings = TableSettings.DEFAULT;
    private Deck deck;
    private Stage stage = Stage.WAITING;
    private int handNumber;
    private int dealerIdx = -1;
    private String dealerId;
    private String smallBlindId;
    private String bigBlindId;
    private int currentIdx = -1;
    private int currentBet;
    private int minRaise;
    private long turnSeq;
    private HandResult lastResult;

    public PokerTable() {
        this(Deck::new);
    }

    public PokerTable(Supplier<Deck> deckFactory) {
        this.deckFactory = deckFactory;
    }

    // ---- seating ----

    public Player addPlayer(String id, String name) {
        long seated = seats.stream().filter(p -> !p.left).count();
        if (seated >= MAX_PLAYERS) {
            throw new GameException("Table is full (max " + MAX_PLAYERS + " players)");
        }
        if (seats.stream().anyMatch(p -> !p.left && p.getName().equalsIgnoreCase(name))) {
            throw new GameException("That nickname is already taken in this room");
        }
        Player p = new Player(id, name, settings.startingChips());
        seats.add(p);
        return p;
    }

    public void removePlayer(String id) {
        Player p = find(id).orElseThrow(() -> new GameException("Player not found"));
        if (p.isContender() && isHandRunning()) {
            forceFold(id);
        }
        p.left = true;
        if (!isHandRunning()) {
            purgeLeft();
        }
    }

    public void updateSettings(TableSettings newSettings) {
        if (handNumber > 0) {
            throw new GameException("Settings can only be changed before the first hand");
        }
        settings = newSettings;
        for (Player p : seats) {
            p.chips = newSettings.startingChips();
        }
    }

    public void rebuy(String id) {
        Player p = find(id).orElseThrow(() -> new GameException("Player not found"));
        if (!settings.allowRebuy()) {
            throw new GameException("Rebuys are turned off in this room");
        }
        if (p.chips > 0 || p.isContender() && isHandRunning()) {
            throw new GameException("You can only rebuy when you have 0 chips");
        }
        p.chips = settings.startingChips();
    }

    // ---- hand flow ----

    public boolean canStartHand() {
        return !isHandRunning() && seats.stream().filter(this::isEligible).count() >= 2;
    }

    public void startHand() {
        if (isHandRunning()) {
            throw new GameException("A hand is already running");
        }
        if (!canStartHand()) {
            throw new GameException("Need at least 2 players with chips to start");
        }
        int from = dealerId == null ? -1 : indexOfId(dealerId);
        if (from < 0) {
            from = dealerIdx;
        }
        int nextDealer = nextIndex(from, this::isEligible);
        dealerId = seats.get(nextDealer).getId();
        purgeLeft();
        dealerIdx = indexOfId(dealerId);

        handNumber++;
        deck = deckFactory.get();
        community.clear();
        lastResult = null;
        for (Player p : seats) {
            p.resetForHand();
            p.inHand = isEligible(p);
        }

        long inHand = seats.stream().filter(p -> p.inHand).count();
        int sb = inHand == 2 ? dealerIdx : nextIndex(dealerIdx, p -> p.inHand);
        int bb = nextIndex(sb, p -> p.inHand);
        smallBlindId = seats.get(sb).getId();
        bigBlindId = seats.get(bb).getId();

        for (int round = 0; round < 2; round++) {
            int i = dealerIdx;
            for (int k = 0; k < inHand; k++) {
                i = nextIndex(i, p -> p.inHand);
                seats.get(i).hole.add(deck.deal());
            }
        }

        put(seats.get(sb), settings.smallBlind());
        put(seats.get(bb), settings.bigBlind());
        currentBet = settings.bigBlind();
        minRaise = settings.bigBlind();
        stage = Stage.PREFLOP;
        currentIdx = bb;
        afterAction();
    }

    public void act(String playerId, ActionType type, int amount) {
        if (!isHandRunning() || currentIdx < 0) {
            throw new GameException("No hand in progress");
        }
        Player p = seats.get(currentIdx);
        if (!p.getId().equals(playerId)) {
            throw new GameException("It's not your turn");
        }
        int maxTo = p.bet + p.chips;
        switch (type) {
            case FOLD -> p.folded = true;
            case CHECK -> {
                if (p.bet != currentBet) {
                    throw new GameException("You can't check; there is a bet to call");
                }
            }
            case CALL -> {
                if (p.bet >= currentBet) {
                    throw new GameException("Nothing to call");
                }
                put(p, Math.min(currentBet - p.bet, p.chips));
            }
            case RAISE -> {
                if (!p.canRaise) {
                    throw new GameException("Raising is not allowed after an incomplete all-in raise");
                }
                if (amount <= currentBet) {
                    throw new GameException("Raise must be above the current bet of " + currentBet);
                }
                if (amount > maxTo) {
                    throw new GameException("You only have " + p.chips + " chips");
                }
                if (amount < currentBet + minRaise && amount != maxTo) {
                    throw new GameException("Minimum raise is to " + (currentBet + minRaise));
                }
                raiseTo(p, amount);
            }
            case ALL_IN -> {
                if (maxTo > currentBet && p.canRaise) {
                    raiseTo(p, maxTo);
                } else {
                    put(p, Math.min(Math.max(currentBet - p.bet, 0), p.chips));
                }
            }
        }
        p.hasActed = true;
        afterAction();
    }

    /** Applied when the turn timer runs out: check if possible, otherwise fold. */
    public void timeoutCurrent() {
        if (!isHandRunning() || currentIdx < 0) {
            return;
        }
        Player p = seats.get(currentIdx);
        act(p.getId(), p.bet == currentBet ? ActionType.CHECK : ActionType.FOLD, 0);
    }

    /** Folds a player even when it is not their turn (disconnect timeout, kick). */
    public void forceFold(String playerId) {
        Player p = find(playerId).orElseThrow(() -> new GameException("Player not found"));
        if (!isHandRunning() || !p.isContender()) {
            return;
        }
        if (currentIdx >= 0 && seats.get(currentIdx) == p) {
            act(playerId, ActionType.FOLD, 0);
            return;
        }
        p.folded = true;
        if (contenders().size() == 1) {
            awardFoldWin();
        } else if (roundComplete()) {
            nextStreet();
        }
    }

    private void raiseTo(Player p, int to) {
        int increment = to - currentBet;
        boolean fullRaise = increment >= minRaise;
        put(p, to - p.bet);
        currentBet = to;
        if (fullRaise) {
            minRaise = increment;
        }
        for (Player q : seats) {
            if (q == p || !q.canAct()) {
                continue;
            }
            if (fullRaise) {
                q.canRaise = true;
            } else if (q.hasActed) {
                q.canRaise = false;
            }
            q.hasActed = false;
        }
    }

    private void put(Player p, int amount) {
        int a = Math.min(amount, p.chips);
        p.chips -= a;
        p.bet += a;
        p.totalBet += a;
        if (p.chips == 0) {
            p.allIn = true;
        }
    }

    private void afterAction() {
        if (contenders().size() == 1) {
            awardFoldWin();
            return;
        }
        if (roundComplete()) {
            nextStreet();
            return;
        }
        currentIdx = nextIndex(currentIdx, Player::canAct);
        turnSeq++;
    }

    private boolean roundComplete() {
        List<Player> actors = seats.stream().filter(Player::canAct).toList();
        if (actors.isEmpty()) {
            return true;
        }
        if (actors.size() == 1 && actors.get(0).bet >= currentBet) {
            return true;
        }
        return actors.stream().allMatch(p -> p.hasActed && p.bet == currentBet);
    }

    private void nextStreet() {
        for (Player p : seats) {
            p.bet = 0;
            p.hasActed = false;
            p.canRaise = true;
        }
        currentBet = 0;
        minRaise = settings.bigBlind();
        while (true) {
            switch (stage) {
                case PREFLOP -> {
                    dealCommunity(3);
                    stage = Stage.FLOP;
                }
                case FLOP -> {
                    dealCommunity(1);
                    stage = Stage.TURN;
                }
                case TURN -> {
                    dealCommunity(1);
                    stage = Stage.RIVER;
                }
                default -> {
                    showdown();
                    return;
                }
            }
            if (seats.stream().filter(Player::canAct).count() >= 2) {
                currentIdx = nextIndex(dealerIdx, Player::canAct);
                turnSeq++;
                return;
            }
        }
    }

    private void dealCommunity(int n) {
        for (int i = 0; i < n; i++) {
            community.add(deck.deal());
        }
    }

    private void awardFoldWin() {
        Player winner = contenders().get(0);
        int total = seats.stream().mapToInt(p -> p.totalBet).sum();
        winner.chips += total;
        lastResult = new HandResult(true,
                List.of(new HandResult.PotResult(total, List.of(winner.getId()), null)), Map.of());
        endHand();
    }

    private void showdown() {
        List<Player> contenders = contenders();
        Map<String, HandValue> values = new LinkedHashMap<>();
        Map<String, HandResult.ShownHand> shown = new LinkedHashMap<>();
        for (Player p : contenders) {
            List<Card> seven = new ArrayList<>(p.hole);
            seven.addAll(community);
            HandValue v = HandEvaluator.best(seven);
            values.put(p.getId(), v);
            shown.put(p.getId(), new HandResult.ShownHand(List.copyOf(p.hole), v.category().label(), v.bestFive()));
        }

        List<HandResult.PotResult> results = new ArrayList<>();
        for (Pot pot : Pot.build(seats)) {
            List<Player> eligible = pot.eligible().isEmpty() ? contenders : pot.eligible();
            long best = eligible.stream().mapToLong(p -> values.get(p.getId()).score()).max().orElseThrow();
            List<Player> winners = eligible.stream()
                    .filter(p -> values.get(p.getId()).score() == best)
                    .sorted(Comparator.comparingInt(this::distanceFromDealer))
                    .toList();
            int share = pot.amount() / winners.size();
            int remainder = pot.amount() % winners.size();
            for (int i = 0; i < winners.size(); i++) {
                winners.get(i).chips += share + (i < remainder ? 1 : 0);
            }
            results.add(new HandResult.PotResult(pot.amount(),
                    winners.stream().map(Player::getId).toList(),
                    values.get(winners.get(0).getId()).category().label()));
        }
        lastResult = new HandResult(false, results, shown);
        endHand();
    }

    private void endHand() {
        stage = Stage.HAND_OVER;
        currentIdx = -1;
        turnSeq++;
        for (Player p : seats) {
            p.bet = 0;
        }
    }

    // ---- helpers ----

    private boolean isEligible(Player p) {
        return !p.left && !p.sittingOut && p.chips > 0;
    }

    private int distanceFromDealer(Player p) {
        int d = (seats.indexOf(p) - dealerIdx + seats.size()) % seats.size();
        return d == 0 ? seats.size() : d;
    }

    private List<Player> contenders() {
        return seats.stream().filter(Player::isContender).toList();
    }

    private int nextIndex(int from, Predicate<Player> pred) {
        int n = seats.size();
        for (int k = 1; k <= n; k++) {
            int i = Math.floorMod(from + k, n);
            if (pred.test(seats.get(i))) {
                return i;
            }
        }
        return -1;
    }

    private int indexOfId(String id) {
        for (int i = 0; i < seats.size(); i++) {
            if (seats.get(i).getId().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private void purgeLeft() {
        seats.removeIf(p -> p.left);
        if (dealerId != null) {
            dealerIdx = indexOfId(dealerId);
        }
    }

    // ---- read access ----

    public Optional<Player> find(String id) {
        return seats.stream().filter(p -> p.getId().equals(id)).findFirst();
    }

    public boolean isHandRunning() {
        return stage != Stage.WAITING && stage != Stage.HAND_OVER;
    }

    public List<Player> getSeats() { return List.copyOf(seats); }
    public List<Card> getCommunity() { return List.copyOf(community); }
    public TableSettings getSettings() { return settings; }
    public Stage getStage() { return stage; }
    public int getHandNumber() { return handNumber; }
    public String getDealerId() { return dealerId; }
    public String getSmallBlindId() { return smallBlindId; }
    public String getBigBlindId() { return bigBlindId; }
    public int getCurrentBet() { return currentBet; }
    public int getMinRaise() { return minRaise; }
    public long getTurnSeq() { return turnSeq; }
    public HandResult getLastResult() { return lastResult; }

    public Player getCurrentPlayer() {
        return currentIdx < 0 ? null : seats.get(currentIdx);
    }

    public int getPotTotal() {
        return seats.stream().mapToInt(p -> p.totalBet).sum();
    }
}
