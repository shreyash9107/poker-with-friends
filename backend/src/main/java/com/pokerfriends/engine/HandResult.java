package com.pokerfriends.engine;

import java.util.List;
import java.util.Map;

public record HandResult(boolean wonByFold, List<PotResult> pots, Map<String, ShownHand> shown) {

    public record PotResult(int amount, List<String> winnerIds, String handLabel) {
    }

    public record ShownHand(List<Card> hole, String handLabel, List<Card> bestFive) {
    }
}
