package com.pokerfriends.engine;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class Deck {

    private static final Random RANDOM = new SecureRandom();
    private final List<Card> cards = new ArrayList<>(52);

    public Deck() {
        for (char suit : new char[]{'s', 'h', 'd', 'c'}) {
            for (int rank = 2; rank <= 14; rank++) {
                cards.add(new Card(rank, suit));
            }
        }
        Collections.shuffle(cards, RANDOM);
    }

    public Card deal() {
        return cards.remove(cards.size() - 1);
    }
}
