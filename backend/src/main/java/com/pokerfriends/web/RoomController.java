package com.pokerfriends.web;

import com.pokerfriends.engine.GameException;
import com.pokerfriends.room.JoinResult;
import com.pokerfriends.room.RoomService;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    public record NameRequest(String name) {
    }

    private final RoomService rooms;

    public RoomController(RoomService rooms) {
        this.rooms = rooms;
    }

    @PostMapping
    public JoinResult create(@RequestBody NameRequest req) {
        return rooms.create(req.name());
    }

    @PostMapping("/{code}/join")
    public JoinResult join(@PathVariable String code, @RequestBody NameRequest req) {
        return rooms.join(code, req.name());
    }

    @GetMapping("/{code}")
    public Map<String, Object> summary(@PathVariable String code) {
        return rooms.summary(code);
    }

    @ExceptionHandler(GameException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> onGameError(GameException e) {
        return Map.of("error", e.getMessage());
    }
}
