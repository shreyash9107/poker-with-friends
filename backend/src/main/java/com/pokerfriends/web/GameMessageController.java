package com.pokerfriends.web;

import com.pokerfriends.engine.ActionType;
import com.pokerfriends.engine.GameException;
import com.pokerfriends.engine.TableSettings;
import com.pokerfriends.room.RoomService;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.stereotype.Controller;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

@Controller
public class GameMessageController {

    private final RoomService rooms;

    public GameMessageController(RoomService rooms) {
        this.rooms = rooms;
    }

    @MessageMapping("/room/{code}/sync")
    public void sync(@DestinationVariable String code, @Payload ClientMessage msg, SimpMessageHeaderAccessor headers) {
        handle(msg, () -> rooms.sync(code, msg.token(), headers.getSessionId()));
    }

    @MessageMapping("/room/{code}/action")
    public void action(@DestinationVariable String code, @Payload ClientMessage msg) {
        handle(msg, () -> {
            ActionType type;
            try {
                type = ActionType.valueOf(String.valueOf(msg.action()));
            } catch (IllegalArgumentException e) {
                throw new GameException("Unknown action");
            }
            rooms.act(code, msg.token(), type, msg.amount() == null ? 0 : msg.amount());
        });
    }

    @MessageMapping("/room/{code}/chat")
    public void chat(@DestinationVariable String code, @Payload ClientMessage msg) {
        handle(msg, () -> rooms.chat(code, msg.token(), msg.text()));
    }

    @MessageMapping("/room/{code}/start")
    public void start(@DestinationVariable String code, @Payload ClientMessage msg) {
        handle(msg, () -> rooms.start(code, msg.token()));
    }

    @MessageMapping("/room/{code}/settings")
    public void settings(@DestinationVariable String code, @Payload ClientMessage msg) {
        handle(msg, () -> {
            if (msg.startingChips() == null || msg.smallBlind() == null || msg.bigBlind() == null) {
                throw new GameException("Starting chips and blinds are required");
            }
            rooms.updateSettings(code, msg.token(), new TableSettings(msg.startingChips(), msg.smallBlind(),
                    msg.bigBlind(), Boolean.TRUE.equals(msg.allowRebuy())));
        });
    }

    @MessageMapping("/room/{code}/kick")
    public void kick(@DestinationVariable String code, @Payload ClientMessage msg) {
        handle(msg, () -> rooms.kick(code, msg.token(), msg.targetId()));
    }

    @MessageMapping("/room/{code}/rebuy")
    public void rebuy(@DestinationVariable String code, @Payload ClientMessage msg) {
        handle(msg, () -> rooms.rebuy(code, msg.token()));
    }

    @MessageMapping("/room/{code}/leave")
    public void leave(@DestinationVariable String code, @Payload ClientMessage msg) {
        handle(msg, () -> rooms.leave(code, msg.token()));
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        rooms.disconnected(event.getSessionId());
    }

    private void handle(ClientMessage msg, Runnable work) {
        try {
            work.run();
        } catch (GameException e) {
            if (msg != null && msg.token() != null) {
                rooms.sendError(msg.token(), e.getMessage());
            }
        }
    }
}
