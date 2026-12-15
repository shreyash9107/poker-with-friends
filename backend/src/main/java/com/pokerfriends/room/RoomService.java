package com.pokerfriends.room;

import com.pokerfriends.engine.ActionType;
import com.pokerfriends.engine.GameException;
import com.pokerfriends.engine.Player;
import com.pokerfriends.engine.TableSettings;
import jakarta.annotation.PreDestroy;
import java.security.SecureRandom;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class RoomService {

    static final long TURN_MILLIS = 30_000;
    static final long RECONNECT_MILLIS = 60_000;
    static final long NEXT_HAND_MILLIS = 6_000;
    static final long ROOM_IDLE_MILLIS = 30 * 60_000;
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final Map<String, Room> rooms = new ConcurrentHashMap<>();
    private final Map<String, String> sessionToRoom = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);
    private final SecureRandom random = new SecureRandom();
    private final SimpMessagingTemplate messaging;

    public RoomService(SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    // ---- lobby ----

    public JoinResult create(String name) {
        String code;
        do {
            code = randomCode();
        } while (rooms.containsKey(code));
        Room room = new Room(code);
        rooms.put(code, room);
        JoinResult r = join(code, name);
        room.hostId = r.playerId();
        return r;
    }

    public JoinResult join(String code, String rawName) {
        String name = cleanName(rawName);
        Room room = room(code);
        synchronized (room) {
            String id = UUID.randomUUID().toString().substring(0, 8);
            String token = UUID.randomUUID().toString();
            room.table.addPlayer(id, name);
            room.playersById.put(id, new RoomPlayer(id, token, name));
            system(room, name + " joined");
            afterChange(room);
            return new JoinResult(room.code, id, token);
        }
    }

    public Map<String, Object> summary(String code) {
        Room room = room(code);
        synchronized (room) {
            return Map.of("code", room.code, "players", room.playersById.size(), "started", room.started);
        }
    }

    // ---- connection ----

    public void sync(String code, String token, String sessionId) {
        Room room = room(code);
        synchronized (room) {
            RoomPlayer rp = player(room, token);
            rp.sessionId = sessionId;
            sessionToRoom.put(sessionId, room.code);
            if (!rp.connected) {
                rp.connected = true;
                room.table.find(rp.id).ifPresent(p -> {
                    if (p.isSittingOut()) {
                        p.setSittingOut(false);
                        system(room, rp.name + " is back");
                    }
                });
            }
            afterChange(room);
        }
    }

    public void disconnected(String sessionId) {
        String code = sessionToRoom.remove(sessionId);
        Room room = code == null ? null : rooms.get(code);
        if (room == null) {
            return;
        }
        synchronized (room) {
            RoomPlayer rp = room.playersById.values().stream()
                    .filter(p -> sessionId.equals(p.sessionId)).findFirst().orElse(null);
            if (rp == null) {
                return;
            }
            rp.connected = false;
            rp.disconnectedAt = System.currentTimeMillis();
            long mark = rp.disconnectedAt;
            scheduler.schedule(() -> reconnectExpired(room, rp, mark), RECONNECT_MILLIS, TimeUnit.MILLISECONDS);
            afterChange(room);
        }
    }

    private void reconnectExpired(Room room, RoomPlayer rp, long mark) {
        synchronized (room) {
            if (rp.connected || rp.disconnectedAt != mark || !room.playersById.containsKey(rp.id)) {
                return;
            }
            room.table.find(rp.id).ifPresent(p -> {
                room.table.forceFold(rp.id);
                p.setSittingOut(true);
            });
            system(room, rp.name + " disconnected and is sitting out");
            afterChange(room);
        }
    }

    // ---- host controls ----

    public void updateSettings(String code, String token, TableSettings settings) {
        Room room = room(code);
        synchronized (room) {
            requireHost(room, token);
            if (room.started) {
                throw new GameException("Settings can only be changed before the game starts");
            }
            room.table.updateSettings(settings);
            afterChange(room);
        }
    }

    public void start(String code, String token) {
        Room room = room(code);
        synchronized (room) {
            requireHost(room, token);
            if (room.started) {
                throw new GameException("The game has already started");
            }
            if (!room.table.canStartHand()) {
                throw new GameException("Need at least 2 players to start");
            }
            room.started = true;
            system(room, "Game started");
            room.table.startHand();
            afterChange(room);
        }
    }

    public void kick(String code, String token, String targetId) {
        Room room = room(code);
        synchronized (room) {
            requireHost(room, token);
            if (room.hostId.equals(targetId)) {
                throw new GameException("You can't kick yourself");
            }
            RoomPlayer target = room.playersById.get(targetId);
            if (target == null) {
                throw new GameException("Player not found");
            }
            removeFromRoom(room, target);
            system(room, target.name + " was removed by the host");
            messaging.convertAndSend(topic(target), (Object) Map.of("type", "kicked"));
            afterChange(room);
        }
    }

    // ---- player actions ----

    public void leave(String code, String token) {
        Room room = room(code);
        synchronized (room) {
            RoomPlayer rp = player(room, token);
            removeFromRoom(room, rp);
            system(room, rp.name + " left");
            afterChange(room);
        }
    }

    public void act(String code, String token, ActionType type, int amount) {
        Room room = room(code);
        synchronized (room) {
            RoomPlayer rp = player(room, token);
            room.table.act(rp.id, type, amount);
            afterChange(room);
        }
    }

    public void rebuy(String code, String token) {
        Room room = room(code);
        synchronized (room) {
            RoomPlayer rp = player(room, token);
            room.table.rebuy(rp.id);
            system(room, rp.name + " rebought for " + room.table.getSettings().startingChips());
            afterChange(room);
        }
    }

    public void chat(String code, String token, String text) {
        Room room = room(code);
        synchronized (room) {
            RoomPlayer rp = player(room, token);
            String clean = text == null ? "" : text.strip();
            if (clean.isEmpty()) {
                return;
            }
            if (clean.length() > 200) {
                clean = clean.substring(0, 200);
            }
            room.addChat(new ChatMessage(rp.id, rp.name, clean, System.currentTimeMillis(), false));
            afterChange(room);
        }
    }

    public void sendError(String token, String message) {
        messaging.convertAndSend("/topic/player/" + token, (Object) Map.of("type", "error", "message", message));
    }

    // ---- internals ----

    private void removeFromRoom(Room room, RoomPlayer rp) {
        room.table.removePlayer(rp.id);
        room.playersById.remove(rp.id);
        if (rp.sessionId != null) {
            sessionToRoom.remove(rp.sessionId);
        }
        if (rp.id.equals(room.hostId)) {
            room.hostId = room.playersById.keySet().stream().findFirst().orElse(null);
            if (room.hostId != null) {
                system(room, room.playersById.get(room.hostId).name + " is now the host");
            }
        }
        if (room.playersById.isEmpty()) {
            rooms.remove(room.code);
        }
    }

    /** Re-arms timers for the new table state and pushes it to everyone. Caller holds the room lock. */
    private void afterChange(Room room) {
        room.lastActivity = System.currentTimeMillis();
        Player current = room.table.getCurrentPlayer();
        long seq = room.table.getTurnSeq();
        if (current != null && (room.turnTimer == null || room.turnTimerSeq != seq)) {
            cancel(room.turnTimer);
            room.turnTimerSeq = seq;
            room.turnDeadline = System.currentTimeMillis() + TURN_MILLIS;
            room.turnTimer = scheduler.schedule(() -> turnExpired(room, seq), TURN_MILLIS, TimeUnit.MILLISECONDS);
        } else if (current == null) {
            cancel(room.turnTimer);
            room.turnTimer = null;
            room.turnDeadline = 0;
        }

        if (room.started && !room.table.isHandRunning() && room.nextHandTimer == null && room.table.canStartHand()) {
            room.nextHandAt = System.currentTimeMillis() + NEXT_HAND_MILLIS;
            room.nextHandTimer = scheduler.schedule(() -> nextHand(room), NEXT_HAND_MILLIS, TimeUnit.MILLISECONDS);
        }
        broadcast(room);
    }

    private void turnExpired(Room room, long seq) {
        synchronized (room) {
            if (room.table.getTurnSeq() != seq || room.table.getCurrentPlayer() == null) {
                return;
            }
            room.table.timeoutCurrent();
            afterChange(room);
        }
    }

    private void nextHand(Room room) {
        synchronized (room) {
            room.nextHandTimer = null;
            room.nextHandAt = 0;
            if (!room.table.isHandRunning() && room.table.canStartHand()) {
                room.table.startHand();
            }
            afterChange(room);
        }
    }

    private void broadcast(Room room) {
        for (RoomPlayer rp : room.playersById.values()) {
            messaging.convertAndSend(topic(rp), (Object) Map.of("type", "state", "state", StateView.build(room, rp)));
        }
    }

    private void system(Room room, String text) {
        room.addChat(new ChatMessage(null, null, text, System.currentTimeMillis(), true));
    }

    @Scheduled(fixedDelay = 5 * 60_000)
    void cleanupIdleRooms() {
        long cutoff = System.currentTimeMillis() - ROOM_IDLE_MILLIS;
        rooms.values().removeIf(room -> {
            synchronized (room) {
                boolean idle = room.lastActivity < cutoff
                        && room.playersById.values().stream().noneMatch(p -> p.connected);
                if (idle) {
                    cancel(room.turnTimer);
                    cancel(room.nextHandTimer);
                }
                return idle;
            }
        });
    }

    @PreDestroy
    void shutdown() {
        scheduler.shutdownNow();
    }

    private static void cancel(java.util.concurrent.ScheduledFuture<?> f) {
        if (f != null) {
            f.cancel(false);
        }
    }

    private static String topic(RoomPlayer rp) {
        return "/topic/player/" + rp.token;
    }

    private Room room(String code) {
        Room room = code == null ? null : rooms.get(code.trim().toUpperCase());
        if (room == null) {
            throw new GameException("Room not found. Check the code and try again.");
        }
        return room;
    }

    private static RoomPlayer player(Room room, String token) {
        RoomPlayer rp = token == null ? null : room.byToken(token);
        if (rp == null) {
            throw new GameException("You are not in this room");
        }
        return rp;
    }

    private static void requireHost(Room room, String token) {
        if (!player(room, token).id.equals(room.hostId)) {
            throw new GameException("Only the host can do that");
        }
    }

    private static String cleanName(String raw) {
        String name = raw == null ? "" : raw.strip().replaceAll("\\s+", " ");
        if (name.isEmpty() || name.length() > 20) {
            throw new GameException("Nickname must be 1 to 20 characters");
        }
        return name;
    }

    private String randomCode() {
        StringBuilder sb = new StringBuilder(6);
        for (int i = 0; i < 6; i++) {
            sb.append(CODE_CHARS.charAt(random.nextInt(CODE_CHARS.length())));
        }
        return sb.toString();
    }
}
