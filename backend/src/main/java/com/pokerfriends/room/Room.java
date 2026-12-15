package com.pokerfriends.room;

import com.pokerfriends.engine.PokerTable;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;

class Room {

    static final int CHAT_HISTORY = 50;

    final String code;
    final PokerTable table = new PokerTable();
    final Map<String, RoomPlayer> playersById = new LinkedHashMap<>();
    final Deque<ChatMessage> chat = new ArrayDeque<>();
    String hostId;
    boolean started;
    long turnDeadline;
    long nextHandAt;
    long lastActivity = System.currentTimeMillis();
    ScheduledFuture<?> turnTimer;
    long turnTimerSeq = -1;
    ScheduledFuture<?> nextHandTimer;

    Room(String code) {
        this.code = code;
    }

    RoomPlayer byToken(String token) {
        return playersById.values().stream().filter(p -> p.token.equals(token)).findFirst().orElse(null);
    }

    void addChat(ChatMessage m) {
        chat.addLast(m);
        while (chat.size() > CHAT_HISTORY) {
            chat.removeFirst();
        }
    }
}
