package dev.technica.fps.client;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LastWeaponTest {
    private final LastWeapon last = new LastWeapon();
    private Set<Integer> guns = Set.of(0, 1), filled = Set.of(0, 1);
    private int hand;

    private void hold(int slot) {
        hand = slot;
        last.held(slot, guns::contains);
    }

    private int press() {
        hold(last.next(hand, guns::contains, filled::contains));
        return hand;
    }

    @Test void swapsBetweenTheTwoGuns() {
        hold(0);
        assertEquals(1, press());
        assertEquals(0, press());
        assertEquals(1, press());
    }

    @Test void anEmptySlotIsNoWeapon() {
        hold(3);
        hold(0);
        assertEquals(1, press());
    }

    @Test void anItemIsNoWeapon() {
        filled = Set.of(0, 1, 3);
        hold(0);
        hold(3);
        hold(0);
        assertEquals(1, press());
        hold(3);
        assertEquals(1, press(), "back to the gun from before the item");
        assertEquals(0, press());
    }

    @Test void goesBackToTheLastOfThreeGuns() {
        guns = filled = Set.of(0, 1, 5);
        hold(0);
        hold(5);
        assertEquals(0, press());
        assertEquals(5, press());
    }

    @Test void aGunThatIsGoneIsForgotten() {
        guns = filled = Set.of(0, 1, 5);
        hold(5);
        hold(0);
        guns = filled = Set.of(0, 1);
        assertEquals(1, press());
    }

    @Test void withoutAnotherGunItIsTheLastItem() {
        guns = Set.of(0);
        filled = Set.of(0, 2, 4);
        hold(4);
        hold(0);
        assertEquals(4, press());
        assertEquals(0, press());
    }

    @Test void staysWhenThereIsNothingElse() {
        guns = filled = Set.of(0);
        hold(3);
        hold(0);
        assertEquals(0, press());
    }
}
