package com.zeronotzeroit.zcommerce.utility;

import java.time.Clock;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Per-action fixed windows for this single-instance store. The address comes from the HTTP peer. */
@Component
public class RequestLimiter {
    private record Window(long since, int count) {}
    private static final long MINUTE = 60_000;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    public RequestLimiter(Clock clock) { this.clock = clock; }

    public void limit(String address, String action, int maximum) {
        long now = clock.millis();
        Window window = windows.compute(action + ":" + address, (key, w) -> w == null || now - w.since >= MINUTE
            ? new Window(now, 1) : new Window(w.since, w.count + 1));
        if (window.count > maximum) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
            "Too many requests. Please try again in a minute.");
    }

    @Scheduled(fixedDelay = MINUTE)
    void expire() {
        long now = clock.millis();
        windows.values().removeIf(w -> now - w.since >= MINUTE);
    }
}
