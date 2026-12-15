package com.pokerfriends.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class HandEvaluator {

    private HandEvaluator() {
    }

    public static HandValue best(List<Card> cards) {
        if (cards.size() < 5) {
            throw new IllegalArgumentException("Need at least 5 cards");
        }
        HandValue best = null;
        int n = cards.size();
        for (int a = 0; a < n; a++)
            for (int b = a + 1; b < n; b++)
                for (int c = b + 1; c < n; c++)
                    for (int d = c + 1; d < n; d++)
                        for (int e = d + 1; e < n; e++) {
                            HandValue v = evaluateFive(List.of(cards.get(a), cards.get(b), cards.get(c), cards.get(d), cards.get(e)));
                            if (best == null || v.score() > best.score()) {
                                best = v;
                            }
                        }
        return best;
    }

    static HandValue evaluateFive(List<Card> five) {
        int[] counts = new int[15];
        boolean flush = true;
        for (Card c : five) {
            counts[c.rank()]++;
            if (c.suit() != five.get(0).suit()) {
                flush = false;
            }
        }
        int straightHigh = straightHigh(counts);

        // Ranks ordered by (count desc, rank desc) give the tiebreak order for every category.
        List<Integer> ordered = new ArrayList<>();
        for (int count = 4; count >= 1; count--) {
            for (int r = 14; r >= 2; r--) {
                if (counts[r] == count) {
                    ordered.add(r);
                }
            }
        }
        int[] shape = Arrays.stream(counts).filter(x -> x > 0).map(x -> -x).sorted().map(x -> -x).toArray();

        HandCategory category;
        List<Integer> kickers = ordered;
        if (straightHigh > 0 && flush) {
            category = straightHigh == 14 ? HandCategory.ROYAL_FLUSH : HandCategory.STRAIGHT_FLUSH;
            kickers = List.of(straightHigh);
        } else if (shape[0] == 4) {
            category = HandCategory.FOUR_OF_A_KIND;
        } else if (shape[0] == 3 && shape[1] == 2) {
            category = HandCategory.FULL_HOUSE;
        } else if (flush) {
            category = HandCategory.FLUSH;
        } else if (straightHigh > 0) {
            category = HandCategory.STRAIGHT;
            kickers = List.of(straightHigh);
        } else if (shape[0] == 3) {
            category = HandCategory.THREE_OF_A_KIND;
        } else if (shape[0] == 2 && shape[1] == 2) {
            category = HandCategory.TWO_PAIR;
        } else if (shape[0] == 2) {
            category = HandCategory.ONE_PAIR;
        } else {
            category = HandCategory.HIGH_CARD;
        }

        long score = category.ordinal();
        for (int i = 0; i < 5; i++) {
            score = score * 16 + (i < kickers.size() ? kickers.get(i) : 0);
        }
        return new HandValue(category, score, five);
    }

    private static int straightHigh(int[] counts) {
        for (int high = 14; high >= 6; high--) {
            boolean ok = true;
            for (int r = high; r > high - 5; r--) {
                if (counts[r] != 1) {
                    ok = false;
                    break;
                }
            }
            if (ok) {
                return high;
            }
        }
        if (counts[14] == 1 && counts[2] == 1 && counts[3] == 1 && counts[4] == 1 && counts[5] == 1) {
            return 5;
        }
        return 0;
    }
}
