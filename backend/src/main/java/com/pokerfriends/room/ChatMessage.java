package com.pokerfriends.room;

public record ChatMessage(String playerId, String name, String text, long at, boolean system) {
}
