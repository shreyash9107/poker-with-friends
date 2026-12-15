package com.pokerfriends.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class HandEvaluatorTest {

    private static HandValue eval(String cards) {
        List<Card> list = Arrays.stream(cards.split(" ")).map(Card::parse).toList();
        return HandEvaluator.best(list);
    }

    @Test
    void detectsEveryCategory() {
        assertEquals(HandCategory.ROYAL_FLUSH, eval("As Ks Qs Js Ts 2d 3c").category());
        assertEquals(HandCategory.STRAIGHT_FLUSH, eval("9h 8h 7h 6h 5h Ad Kc").category());
        assertEquals(HandCategory.FOUR_OF_A_KIND, eval("9h 9d 9s 9c 5h Ad Kc").category());
        assertEquals(HandCategory.FULL_HOUSE, eval("9h 9d 9s 5c 5h Ad Kc").category());
        assertEquals(HandCategory.FLUSH, eval("2h 9h Jh 5h Kh Ad Kc").category());
        assertEquals(HandCategory.STRAIGHT, eval("9h Td Js Qc Kh 2d 2c").category());
        assertEquals(HandCategory.THREE_OF_A_KIND, eval("9h 9d 9s 5c 4h Ad Kc").category());
        assertEquals(HandCategory.TWO_PAIR, eval("9h 9d 5s 5c 4h Ad Kc").category());
        assertEquals(HandCategory.ONE_PAIR, eval("9h 9d 7s 5c 4h Ad Kc").category());
        assertEquals(HandCategory.HIGH_CARD, eval("9h Td 7s 5c 4h Ad Kc").category());
    }

    @Test
    void wheelIsLowestStraight() {
        HandValue wheel = eval("Ah 2d 3s 4c 5h 9d Kc");
        HandValue sixHigh = eval("6h 2d 3s 4c 5h 9d Kc");
        assertEquals(HandCategory.STRAIGHT, wheel.category());
        assertTrue(sixHigh.score() > wheel.score());
    }

    @Test
    void kickersBreakTies() {
        assertTrue(eval("Ah Ad Ks 7c 4h 3d 2c").score() > eval("Ah Ad Qs 7c 4h 3d 2c").score());
        assertTrue(eval("Kh Kd 5s 5c Ah 3d 2c").score() > eval("Kh Kd 5s 5c Qh 3d 2c").score());
        assertEquals(eval("Ah Kd 9s 7c 4h 3d 2c").score(), eval("As Kc 9h 7d 4s 3h 2s").score());
    }

    @Test
    void sixCardStraightUsesHighest() {
        assertEquals(eval("5d 6s 7c 8h 9d Kh Kc").score(), eval("4h 5d 6s 7c 8h 9d 2c").score());
    }
}
