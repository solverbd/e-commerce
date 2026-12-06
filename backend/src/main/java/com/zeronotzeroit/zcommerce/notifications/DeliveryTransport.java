package com.zeronotzeroit.zcommerce.notifications;

import static com.zeronotzeroit.zcommerce.utility.Inputs.val;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/** Operator-only destinations. No redirect, no provider body or credential in activity logs. */
@Component
class DeliveryTransport {

    private final Environment env;
    private final ObjectMapper json;
    private final HttpClient http;

    @Autowired
    DeliveryTransport(Environment env, ObjectMapper json) {
        this(
            env,
            json,
            HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build()
        );
    }

    DeliveryTransport(Environment env, ObjectMapper json, HttpClient http) {
        this.env = env;
        this.json = json;
        this.http = http;
    }

    private String setting(String key) {
        return env.getProperty(key, "").strip();
    }

    private boolean enabled(String key) {
        return Boolean.parseBoolean(setting(key));
    }

    private static boolean secureUrl(String url) {
        try {
            var uri = URI.create(url);
            return (
                "https".equals(uri.getScheme()) &&
                uri.getHost() != null &&
                uri.getUserInfo() == null &&
                uri.getFragment() == null
            );
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    boolean mailLive() {
        return (
            !enabled("app.demo") &&
            enabled("ENABLE_LIVE_MAIL") &&
            enabled("ENABLE_COMMERCE_MAIL") &&
            secureUrl(setting("app.public-url")) &&
            !setting("NEWSLETTER_API_KEY").isBlank() &&
            !setting("NEWSLETTER_FROM").isBlank()
        );
    }

    boolean hookLive() {
        return (
            !enabled("app.demo") &&
            enabled("app.live") &&
            secureUrl(setting("SUPPORT_WEBHOOK_URL")) &&
            setting("SUPPORT_WEBHOOK_SECRET").length() >= 32
        );
    }

    String operationsInbox() {
        var email = setting("COMMERCE_OPERATIONS_EMAIL").toLowerCase(Locale.ROOT);
        return email.length() <= 120 && email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+") ? email : "";
    }

    String state(String channel, String audience, String to) {
        if (channel.equals("Webhook")) return hookLive() ? "Pending" : "Preview";
        if (to.isEmpty()) return "Preview";
        var allowed = setting("NEWSLETTER_TEST_RECIPIENT");
        if (
            (!allowed.isEmpty() && !allowed.equalsIgnoreCase(to)) ||
            (audience.equals("Operations") && !to.equalsIgnoreCase(operationsInbox()))
        ) return "Skipped";
        return mailLive() ? "Pending" : "Preview";
    }

    String send(Map<String, Object> row) throws Exception {
        String to = val(row, "recipient"),
            channel = val(row, "channel"),
            id = val(row, "id");
        if (!state(channel, val(row, "audience"), to).equals("Pending")) return "Skipped";
        var req = HttpRequest.newBuilder()
            .timeout(Duration.ofSeconds(8))
            .header("Content-Type", "application/json")
            .header("Idempotency-Key", id);
        if (channel.equals("Email")) {
            var body = json.writeValueAsBytes(
                Map.of(
                    "from",
                    setting("NEWSLETTER_FROM"),
                    "to",
                    List.of(to),
                    "subject",
                    "Z Commerce · " + val(row, "subjectLine"),
                    "text",
                    val(row, "bodyText")
                )
            );
            var res = http.send(
                req
                    .uri(URI.create("https://api.resend.com/emails"))
                    .header("Authorization", "Bearer " + setting("NEWSLETTER_API_KEY"))
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                    .build(),
                HttpResponse.BodyHandlers.ofString()
            );
            if (res.statusCode() / 100 != 2) return rejected(res.statusCode());
            return !json.readTree(res.body()).path("id").asText("").isBlank() ? "Accepted" : "Needs review";
        }
        var body = json.writeValueAsBytes(
            Map.of(
                "id",
                id,
                "event",
                row.get("eventName"),
                "conversationId",
                row.get("resourceRef"),
                "messageId",
                val(row, "eventKey").substring("chat:".length()),
                "createdAt",
                row.get("createdAt")
            )
        );
        var mac = Mac.getInstance("HmacSHA256");
        mac.init(
            new SecretKeySpec(setting("SUPPORT_WEBHOOK_SECRET").getBytes(StandardCharsets.UTF_8), "HmacSHA256")
        );
        var res = http.send(
            req
                .uri(URI.create(setting("SUPPORT_WEBHOOK_URL")))
                .header("X-ZCommerce-Signature", "sha256=" + HexFormat.of().formatHex(mac.doFinal(body)))
                .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                .build(),
            HttpResponse.BodyHandlers.discarding()
        );
        return res.statusCode() / 100 == 2 ? "Accepted" : rejected(res.statusCode());
    }

    // A timed-out/ambiguous attempt is not evidence that the receiver did nothing.
    private static String rejected(int code) {
        return code / 100 == 4 && code != 408 && code != 409 ? "Failed" : "Needs review";
    }
}
