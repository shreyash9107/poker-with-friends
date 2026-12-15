package com.pokerfriends.web;

public record ClientMessage(
        String token,
        String action,
        Integer amount,
        String text,
        String targetId,
        Integer startingChips,
        Integer smallBlind,
        Integer bigBlind,
        Boolean allowRebuy) {
}
