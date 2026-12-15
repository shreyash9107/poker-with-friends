package com.pokerfriends.engine;

public record Card(int rank, char suit) {

    private static final String RANKS = "23456789TJQKA";

    public static Card parse(String s) {
        return new Card(RANKS.indexOf(s.charAt(0)) + 2, s.charAt(1));
    }

    @Override
    public String toString() {
        return "" + RANKS.charAt(rank - 2) + suit;
    }
}
