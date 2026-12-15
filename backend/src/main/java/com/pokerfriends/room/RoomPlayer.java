package com.pokerfriends.room;

/** Connection-level info for a seated player. The token is a secret known only to that player's browser. */
class RoomPlayer {

    final String id;
    final String token;
    final String name;
    String sessionId;
    boolean connected;
    long disconnectedAt;

    RoomPlayer(String id, String token, String name) {
        this.id = id;
        this.token = token;
        this.name = name;
    }
}
