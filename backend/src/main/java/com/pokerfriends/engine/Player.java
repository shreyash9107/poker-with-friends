package com.pokerfriends.engine;

import java.util.ArrayList;
import java.util.List;

public class Player {

    private final String id;
    private final String name;
    int chips;
    final List<Card> hole = new ArrayList<>(2);
    boolean inHand;
    boolean folded;
    boolean allIn;
    int bet;
    int totalBet;
    boolean hasActed;
    boolean canRaise = true;
    boolean sittingOut;
    boolean left;

    public Player(String id, String name, int chips) {
        this.id = id;
        this.name = name;
        this.chips = chips;
    }

    void resetForHand() {
        hole.clear();
        inHand = false;
        folded = false;
        allIn = false;
        bet = 0;
        totalBet = 0;
        hasActed = false;
        canRaise = true;
    }

    boolean canAct() {
        return inHand && !folded && !allIn;
    }

    boolean isContender() {
        return inHand && !folded;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public int getChips() { return chips; }
    public List<Card> getHole() { return List.copyOf(hole); }
    public boolean isInHand() { return inHand; }
    public boolean isFolded() { return folded; }
    public boolean isAllIn() { return allIn; }
    public int getBet() { return bet; }
    public int getTotalBet() { return totalBet; }
    public boolean mayRaise() { return canRaise; }
    public boolean isSittingOut() { return sittingOut; }
    public void setSittingOut(boolean sittingOut) { this.sittingOut = sittingOut; }
    public boolean isLeft() { return left; }
}
