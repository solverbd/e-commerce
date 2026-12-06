package com.zeronotzeroit.zcommerce.customer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class BuyerSessionsTest {

    @Test
    void tokensAreBoundToOneAccountAndDoNotSurviveLogoutExpiryOrRestart() {
        var clock = mock(Clock.class);
        when(clock.instant()).thenReturn(Instant.EPOCH);
        var sessions = new BuyerSessions(clock);
        String a = (String) sessions.open("alice").get("token"),
            b = (String) sessions.open("bob").get("token");
        assertNotEquals(a, b);
        assertEquals("alice", sessions.authenticate(a).id());
        sessions.close(sessions.authenticate(a));
        assertThrows(ResponseStatusException.class, () -> sessions.authenticate(a));
        assertEquals("bob", sessions.authenticate(b).id());
        assertThrows(ResponseStatusException.class, () -> new BuyerSessions(clock).authenticate(b));
        when(clock.instant()).thenReturn(Instant.EPOCH.plus(Duration.ofHours(8)));
        assertThrows(ResponseStatusException.class, () -> sessions.authenticate(b));
    }
}
