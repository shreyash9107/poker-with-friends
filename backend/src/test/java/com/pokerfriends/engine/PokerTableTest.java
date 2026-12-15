package com.pokerfriends.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PokerTableTest {

    private static int totalChips(PokerTable t) {
        return t.getSeats().stream().mapToInt(p -> p.getChips() + p.getTotalBet() * (t.isHandRunning() ? 1 : 0)).sum();
    }

    @Test
    void headsUpDealerPostsSmallBlindAndActsFirst() {
        PokerTable t = new PokerTable();
        t.addPlayer("a", "A");
        t.addPlayer("b", "B");
        t.startHand();
        assertEquals(t.getDealerId(), t.getSmallBlindId());
        assertEquals(t.getDealerId(), t.getCurrentPlayer().getId());
        assertEquals(2, t.getCurrentPlayer().getHole().size());
    }

    @Test
    void foldingAwardsPotToLastPlayer() {
        PokerTable t = new PokerTable();
        t.addPlayer("a", "A");
        t.addPlayer("b", "B");
        t.addPlayer("c", "C");
        t.startHand();
        t.act(t.getCurrentPlayer().getId(), ActionType.FOLD, 0);
        t.act(t.getCurrentPlayer().getId(), ActionType.FOLD, 0);
        assertEquals(Stage.HAND_OVER, t.getStage());
        assertTrue(t.getLastResult().wonByFold());
        String winner = t.getLastResult().pots().get(0).winnerIds().get(0);
        assertEquals(t.getBigBlindId(), winner);
        assertEquals(1010, t.find(winner).orElseThrow().getChips());
        assertEquals(3000, totalChips(t));
    }

    @Test
    void bigBlindGetsOptionAndStreetsProgress() {
        PokerTable t = new PokerTable();
        t.addPlayer("a", "A");
        t.addPlayer("b", "B");
        t.addPlayer("c", "C");
        t.startHand();
        t.act(t.getCurrentPlayer().getId(), ActionType.CALL, 0);
        t.act(t.getCurrentPlayer().getId(), ActionType.CALL, 0);
        assertEquals(Stage.PREFLOP, t.getStage());
        assertEquals(t.getBigBlindId(), t.getCurrentPlayer().getId());
        t.act(t.getCurrentPlayer().getId(), ActionType.CHECK, 0);
        assertEquals(Stage.FLOP, t.getStage());
        assertEquals(3, t.getCommunity().size());
        assertEquals(t.getSmallBlindId(), t.getCurrentPlayer().getId());
        for (int street = 0; street < 3; street++) {
            for (int i = 0; i < 3; i++) {
                t.act(t.getCurrentPlayer().getId(), ActionType.CHECK, 0);
            }
        }
        assertEquals(Stage.HAND_OVER, t.getStage());
        assertEquals(3, t.getLastResult().shown().size());
        assertEquals(3000, totalChips(t));
    }

    @Test
    void raiseRulesAreEnforced() {
        PokerTable t = new PokerTable();
        t.addPlayer("a", "A");
        t.addPlayer("b", "B");
        t.addPlayer("c", "C");
        t.startHand();
        String utg = t.getCurrentPlayer().getId();
        assertThrows(GameException.class, () -> t.act(utg, ActionType.RAISE, 30));
        assertThrows(GameException.class, () -> t.act(utg, ActionType.CHECK, 0));
        t.act(utg, ActionType.RAISE, 60);
        assertEquals(40, t.getMinRaise());
        String next = t.getCurrentPlayer().getId();
        assertThrows(GameException.class, () -> t.act(next, ActionType.RAISE, 90));
        assertThrows(GameException.class, () -> t.act(utg, ActionType.FOLD, 0));
        t.act(next, ActionType.RAISE, 100);
        assertEquals(100, t.getCurrentBet());
    }

    @Test
    void allInCreatesSidePotsAndConservesChips() {
        PokerTable t = new PokerTable();
        t.addPlayer("a", "A");
        t.addPlayer("b", "B");
        t.addPlayer("c", "C");
        t.startHand();
        // Each player goes all-in in turn; whole board runs out automatically.
        while (t.isHandRunning()) {
            t.act(t.getCurrentPlayer().getId(), ActionType.ALL_IN, 0);
        }
        assertEquals(5, t.getCommunity().size());
        assertEquals(3000, t.getSeats().stream().mapToInt(Player::getChips).sum());
        assertNull(t.getCurrentPlayer());
    }

    @Test
    void sidePotsSplitByContribution() {
        Player a = new Player("a", "A", 0);
        Player b = new Player("b", "B", 0);
        Player c = new Player("c", "C", 0);
        for (Player p : new Player[]{a, b, c}) {
            p.inHand = true;
        }
        a.totalBet = 50;
        b.totalBet = 200;
        c.totalBet = 200;
        var pots = Pot.build(java.util.List.of(a, b, c));
        assertEquals(2, pots.size());
        assertEquals(150, pots.get(0).amount());
        assertEquals(3, pots.get(0).eligible().size());
        assertEquals(300, pots.get(1).amount());
        assertEquals(2, pots.get(1).eligible().size());
    }

    @Test
    void timeoutChecksOrFolds() {
        PokerTable t = new PokerTable();
        t.addPlayer("a", "A");
        t.addPlayer("b", "B");
        t.addPlayer("c", "C");
        t.startHand();
        String utg = t.getCurrentPlayer().getId();
        t.timeoutCurrent();
        assertTrue(t.find(utg).orElseThrow().isFolded());
    }

    @Test
    void bustedPlayersSitOutAndCanRebuy() {
        PokerTable t = new PokerTable();
        t.addPlayer("a", "A");
        t.addPlayer("b", "B");
        t.startHand();
        while (t.isHandRunning()) {
            t.act(t.getCurrentPlayer().getId(), ActionType.ALL_IN, 0);
        }
        Player loser = t.getSeats().stream().filter(p -> p.getChips() == 0).findFirst().orElse(null);
        if (loser != null) {
            assertTrue(!t.canStartHand());
            t.rebuy(loser.getId());
            assertEquals(1000, loser.getChips());
            assertTrue(t.canStartHand());
        }
    }
}
