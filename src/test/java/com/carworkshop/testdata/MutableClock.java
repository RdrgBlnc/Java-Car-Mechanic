package com.carworkshop.testdata;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/**
 * A clock that tests can move forward, e.g. to make a 15-minute lock expire:
 * <pre>
 *   MutableClock clock = MutableClock.atNow();   // TestData.NOW
 *   clock.advance(Duration.ofMinutes(16));
 * </pre>
 */
public class MutableClock extends Clock {

    private Instant instant;
    private final ZoneId zone;

    public MutableClock(Instant instant, ZoneId zone) {
        this.instant = instant;
        this.zone = zone;
    }

    /** Starts at TestData.NOW (1 Dec 2026, 09:00). */
    public static MutableClock atNow() {
        return new MutableClock(TestData.NOW.atZone(TestData.ZONE).toInstant(), TestData.ZONE);
    }

    public void advance(Duration duration) {
        instant = instant.plus(duration);
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId newZone) {
        return new MutableClock(instant, newZone);
    }

    @Override
    public Instant instant() {
        return instant;
    }
}
