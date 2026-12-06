package com.zeronotzeroit.zcommerce.testing;

import java.time.*;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Advance JWT/session expiry and rate-limit windows without sleeping or touching private maps. */
@TestConfiguration(proxyBeanMethods = false)
public class FixtureTime {
    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.now());

    public void advance(Duration duration) { now.updateAndGet(t -> t.plus(duration)); }

    @Bean @Primary
    Clock fixtureClock() {
        return new ControlledClock(now, ZoneOffset.UTC);
    }

    private static class ControlledClock extends Clock {
        private final AtomicReference<Instant> now;
        private final ZoneId zone;
        ControlledClock(AtomicReference<Instant> now, ZoneId zone) { this.now = now; this.zone = zone; }
        @Override public ZoneId getZone() { return zone; }
        @Override public Clock withZone(ZoneId z) { return new ControlledClock(now, z); }
        @Override public Instant instant() { return now.get(); }
    }
}
