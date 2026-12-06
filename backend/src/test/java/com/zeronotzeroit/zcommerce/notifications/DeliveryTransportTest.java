package com.zeronotzeroit.zcommerce.notifications;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.Flow;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.env.MockEnvironment;

/** No sockets or real credentials. Exercise the same request builder and provider response handling as the worker. */
class DeliveryTransportTest {

    private final HttpClient http = mock(HttpClient.class);
    private final ObjectMapper json = new ObjectMapper();
    private final MockEnvironment env = new MockEnvironment();
    private final DeliveryTransport transport = new DeliveryTransport(env, json, http);
    private final Map<String, Object> mail = Map.of(
        "id",
        "stable-id",
        "channel",
        "Email",
        "audience",
        "Buyer",
        "recipient",
        "buyer@example.test",
        "subjectLine",
        "Order confirmed",
        "bodyText",
        "Reference: test-order"
    );

    private void enableMail() {
        env
            .withProperty("app.public-url", "https://shop.example.test")
            .withProperty("ENABLE_LIVE_MAIL", "true")
            .withProperty("ENABLE_COMMERCE_MAIL", "true")
            .withProperty("NEWSLETTER_API_KEY", "fixture-key")
            .withProperty("NEWSLETTER_FROM", "store@example.test");
    }

    private static byte[] payload(HttpRequest request) throws Exception {
        var sink = HttpResponse.BodySubscribers.ofByteArray();
        request
            .bodyPublisher()
            .orElseThrow()
            .subscribe(
                new Flow.Subscriber<ByteBuffer>() {
                    public void onSubscribe(Flow.Subscription subscription) {
                        sink.onSubscribe(subscription);
                    }

                    public void onNext(ByteBuffer next) {
                        sink.onNext(List.of(next));
                    }

                    public void onError(Throwable ex) {
                        sink.onError(ex);
                    }

                    public void onComplete() {
                        sink.onComplete();
                    }
                }
            );
        return sink.getBody().toCompletableFuture().get();
    }

    @Test
    void noOutboundInDemoOrWithoutBothMailSwitchesOrOutsideTheAllowedInbox() throws Exception {
        assertEquals("Preview", transport.state("Email", "Buyer", "buyer@example.test"));
        enableMail();
        env.setProperty("app.demo", "true");
        assertEquals("Skipped", transport.send(mail));
        env.setProperty("app.demo", "false");
        env.setProperty("ENABLE_COMMERCE_MAIL", "false");
        assertEquals("Skipped", transport.send(mail));
        env.setProperty("ENABLE_COMMERCE_MAIL", "true");
        env.setProperty("NEWSLETTER_TEST_RECIPIENT", "other@example.test");
        assertEquals("Skipped", transport.send(mail));
        verifyNoInteractions(http);
    }

    private static HttpResponse<String> reply(int status, String body) {
        @SuppressWarnings("unchecked")
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(status);
        when(response.body()).thenReturn(body);
        return response;
    }

    @Test
    void mailRequiresProviderAcknowledgementAndPreservesTheDeliveryKey() throws Exception {
        enableMail();
        // Each send gets one immutable response. Reading a status twice is not another provider call.
        doReturn(reply(200, "{\"id\":\"provider-id\"}"), reply(200, "{}"), reply(429, "{}"), reply(503, "{}"))
            .when(http).send(any(), any());
        assertEquals("Accepted", transport.send(mail));
        var req = ArgumentCaptor.forClass(HttpRequest.class);
        verify(http).send(req.capture(), any());
        assertEquals("stable-id", req.getValue().headers().firstValue("Idempotency-Key").orElseThrow());
        assertEquals("api.resend.com", req.getValue().uri().getHost());
        assertEquals("buyer@example.test", json.readTree(payload(req.getValue())).at("/to/0").asText());
        assertEquals("Needs review", transport.send(mail));
        assertEquals("Failed", transport.send(mail));
        assertEquals("Needs review", transport.send(mail));
    }

    @Test
    void webhookSignsExactlyTheBytesSentAndContainsNoPrivateTranscript() throws Exception {
        var row = new HashMap<String, Object>(
            Map.of(
                "id",
                "delivery-id",
                "channel",
                "Webhook",
                "audience",
                "Desk",
                "eventName",
                "chat.reply",
                "eventKey",
                "chat:45",
                "resourceRef",
                "thread-id",
                "createdAt",
                "2026-01-01T00:00:00Z",
                "privateText",
                "secret message"
            )
        );
        String secret = UUID.randomUUID().toString();
        env
            .withProperty("SUPPORT_WEBHOOK_URL", "https://receiver.example.test/events")
            .withProperty("SUPPORT_WEBHOOK_SECRET", secret);
        assertEquals("Skipped", transport.send(row));
        verifyNoInteractions(http);
        env.setProperty("app.live", "true");
        var response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(204);
        doReturn(response).when(http).send(any(), any());
        assertEquals("Accepted", transport.send(row));
        var req = ArgumentCaptor.forClass(HttpRequest.class);
        verify(http).send(req.capture(), any());
        var body = payload(req.getValue());
        var data = json.readTree(body);
        assertEquals("45", data.path("messageId").asText());
        assertEquals("thread-id", data.path("conversationId").asText());
        assertEquals(5, data.size());
        var hmac = Mac.getInstance("HmacSHA256");
        hmac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        assertEquals(
            "sha256=" + HexFormat.of().formatHex(hmac.doFinal(body)),
            req.getValue().headers().firstValue("X-ZCommerce-Signature").orElseThrow()
        );
    }
}
