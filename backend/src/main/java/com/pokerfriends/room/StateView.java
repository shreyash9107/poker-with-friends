package com.pokerfriends.room;

import com.pokerfriends.engine.Card;
import com.pokerfriends.engine.HandResult;
import com.pokerfriends.engine.Player;
import com.pokerfriends.engine.PokerTable;
import com.pokerfriends.engine.Stage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Builds the per-player view of a room. Other players' hole cards are only included when shown at showdown. */
final class StateView {

    private StateView() {
    }

    static Map<String, Object> build(Room room, RoomPlayer viewer) {
        PokerTable t = room.table;
        HandResult result = t.getLastResult();
        boolean showResult = t.getStage() == Stage.HAND_OVER && result != null;
        Player current = t.getCurrentPlayer();

        List<Map<String, Object>> players = new ArrayList<>();
        for (Player p : t.getSeats()) {
            if (p.isLeft()) {
                continue;
            }
            RoomPlayer rp = room.playersById.get(p.getId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.getId());
            m.put("name", p.getName());
            m.put("chips", p.getChips());
            m.put("bet", p.getBet());
            m.put("inHand", p.isInHand());
            m.put("folded", p.isFolded());
            m.put("allIn", p.isAllIn());
            m.put("sittingOut", p.isSittingOut());
            m.put("connected", rp != null && rp.connected);
            m.put("hasCards", p.isInHand() && !p.isFolded() && !p.getHole().isEmpty());
            HandResult.ShownHand shown = showResult ? result.shown().get(p.getId()) : null;
            m.put("shownCards", shown == null ? null : cards(shown.hole()));
            m.put("shownHand", shown == null ? null : shown.handLabel());
            players.add(m);
        }

        Map<String, Object> me = new LinkedHashMap<>();
        Player self = t.find(viewer.id).orElse(null);
        me.put("id", viewer.id);
        me.put("hole", self == null ? List.of() : cards(self.getHole()));
        me.put("options", self != null && current == self ? options(t, self) : null);

        Map<String, Object> s = new LinkedHashMap<>();
        s.put("code", room.code);
        s.put("hostId", room.hostId);
        s.put("started", room.started);
        s.put("settings", t.getSettings());
        s.put("stage", t.getStage());
        s.put("handNumber", t.getHandNumber());
        s.put("community", cards(t.getCommunity()));
        s.put("pot", t.getPotTotal());
        s.put("currentBet", t.getCurrentBet());
        s.put("currentPlayerId", current == null ? null : current.getId());
        s.put("turnDeadline", current == null ? 0 : room.turnDeadline);
        s.put("nextHandAt", room.nextHandAt);
        s.put("dealerId", t.getDealerId());
        s.put("smallBlindId", t.getSmallBlindId());
        s.put("bigBlindId", t.getBigBlindId());
        s.put("players", players);
        s.put("me", me);
        s.put("lastResult", showResult ? result(result) : null);
        s.put("chat", List.copyOf(room.chat));
        s.put("serverTime", System.currentTimeMillis());
        return s;
    }

    private static Map<String, Object> options(PokerTable t, Player p) {
        int maxTo = p.getBet() + p.getChips();
        int minTo = Math.min(t.getCurrentBet() + t.getMinRaise(), maxTo);
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("canCheck", p.getBet() == t.getCurrentBet());
        o.put("callAmount", Math.min(Math.max(t.getCurrentBet() - p.getBet(), 0), p.getChips()));
        o.put("canRaise", p.mayRaise() && maxTo > t.getCurrentBet());
        o.put("minRaiseTo", minTo);
        o.put("maxRaiseTo", maxTo);
        return o;
    }

    private static Map<String, Object> result(HandResult r) {
        List<Map<String, Object>> pots = new ArrayList<>();
        for (HandResult.PotResult pot : r.pots()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("amount", pot.amount());
            m.put("winnerIds", pot.winnerIds());
            m.put("handLabel", pot.handLabel());
            pots.add(m);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("wonByFold", r.wonByFold());
        m.put("pots", pots);
        return m;
    }

    private static List<String> cards(List<Card> cards) {
        return cards.stream().map(Card::toString).toList();
    }
}
