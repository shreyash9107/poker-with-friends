package com.pokerfriends.engine;

public record TableSettings(int startingChips, int smallBlind, int bigBlind, boolean allowRebuy) {

    public static final TableSettings DEFAULT = new TableSettings(1000, 10, 20, true);

    public TableSettings {
        if (smallBlind < 1 || bigBlind < smallBlind) {
            throw new GameException("Big blind must be at least the small blind, and blinds must be positive");
        }
        if (startingChips < bigBlind * 2 || startingChips > 1_000_000) {
            throw new GameException("Starting chips must be at least 2 big blinds and at most 1,000,000");
        }
    }
}
