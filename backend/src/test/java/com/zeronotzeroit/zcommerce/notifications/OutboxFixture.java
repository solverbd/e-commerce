package com.zeronotzeroit.zcommerce.notifications;

import static org.mockito.Mockito.*;

import com.zeronotzeroit.zcommerce.repository.MarketRepository;

/** Eligible test recipient, no scheduler and no network; use only with the guarded fixture. */
public final class OutboxFixture {

    private OutboxFixture() {}

    public static CommerceEvents noNetwork(MarketRepository db) {
        var transport = mock(DeliveryTransport.class);
        when(transport.operationsInbox()).thenReturn("ops@example.test");
        when(transport.state("Email", "Operations", "ops@example.test")).thenReturn("Pending");
        return new CommerceEvents(db, transport);
    }
}
