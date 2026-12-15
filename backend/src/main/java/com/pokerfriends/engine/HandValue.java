package com.pokerfriends.engine;

import java.util.List;

public record HandValue(HandCategory category, long score, List<Card> bestFive) implements Comparable<HandValue> {

    @Override
    public int compareTo(HandValue o) {
        return Long.compare(score, o.score);
    }
}
