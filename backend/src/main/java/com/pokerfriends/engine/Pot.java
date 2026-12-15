package com.pokerfriends.engine;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public record Pot(int amount, List<Player> eligible) {

    /** Splits everyone's contributions into a main pot and side pots by all-in levels. */
    public static List<Pot> build(List<Player> players) {
        Set<Integer> levels = new TreeSet<>();
        for (Player p : players) {
            if (p.totalBet > 0) {
                levels.add(p.totalBet);
            }
        }
        List<Pot> pots = new ArrayList<>();
        int previous = 0;
        for (int level : levels) {
            int amount = 0;
            List<Player> eligible = new ArrayList<>();
            for (Player p : players) {
                amount += Math.min(p.totalBet, level) - Math.min(p.totalBet, previous);
                if (p.isContender() && p.totalBet >= level) {
                    eligible.add(p);
                }
            }
            previous = level;
            if (amount == 0) {
                continue;
            }
            Pot last = pots.isEmpty() ? null : pots.get(pots.size() - 1);
            if (eligible.isEmpty() && last != null) {
                pots.set(pots.size() - 1, new Pot(last.amount + amount, last.eligible));
            } else if (last != null && last.eligible.equals(eligible)) {
                pots.set(pots.size() - 1, new Pot(last.amount + amount, eligible));
            } else {
                pots.add(new Pot(amount, eligible));
            }
        }
        return pots;
    }
}
