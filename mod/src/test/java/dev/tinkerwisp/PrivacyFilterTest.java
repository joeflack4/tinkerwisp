package dev.tinkerwisp;

import dev.tinkerwisp.common.privacy.PrivacyFilter;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class PrivacyFilterTest {
    @ParameterizedTest
    @ValueSource(strings = {
            "my email is sam.lee@example.com", "write to me at sam at example dot com", "call 555-123-4567",
            "my number is (212) 555 0199", "+44 7700 900123", "build it at 42 maple street",
            "123 Oak Tree Lane", "my name is Sam Jones", "I live in Boston", "i'm living near the park",
            "my password is hunter2", "My school is Hill Primary", "I go to Lincoln school", "i am 9",
            "I'm 10 years old", "im nine", "I\u2019m 12", "she is 8 years old", "my address is secret"})
    void stopsPrivateDetails(String text) {
        assertTrue(PrivacyFilter.isPrivate(text), text);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "build a small stone house", "give me 64 torches", "build 2 big paths", "i want 1 wide road",
            "put 64 torches in this place", "my name is Sam", "my name is Sam and I want a house",
            "i am building a castle", "i am 5 blocks away", "make it night", "set the time to day",
            "a house for my 3 dogs", "i like the old tower", "undo"})
    void letsPlainRequestsThrough(String text) {
        assertFalse(PrivacyFilter.isPrivate(text), text);
    }
}
