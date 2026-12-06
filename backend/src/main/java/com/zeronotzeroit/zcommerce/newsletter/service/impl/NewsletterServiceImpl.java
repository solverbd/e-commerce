package com.zeronotzeroit.zcommerce.newsletter.service.impl;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;
import static com.zeronotzeroit.zcommerce.utility.MarketRules.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zeronotzeroit.zcommerce.authentication.Credentials;
import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import com.zeronotzeroit.zcommerce.newsletter.service.NewsletterService;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import com.zeronotzeroit.zcommerce.utility.RequestLimiter;
import java.net.*;
import java.net.http.*;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class NewsletterServiceImpl implements NewsletterService {

    final MarketRepository db;
    private final RequestLimiter limiter;
    private final boolean demo;
    final TransactionTemplate tx;
    final ObjectMapper json;
    final String key, from, url, testRecipient;
    final boolean live;
    final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    public NewsletterServiceImpl(
        MarketRepository d,
        RequestLimiter limiter,
        @Value("${app.demo}") boolean demo,
        TransactionTemplate t,
        ObjectMapper j,
        @Value("${NEWSLETTER_API_KEY:}") String key,
        @Value("${NEWSLETTER_FROM:}") String from,
        @Value("${app.public-url}") String url,
        @Value("${NEWSLETTER_TEST_RECIPIENT:}") String testRecipient,
        @Value("${ENABLE_LIVE_MAIL:false}") boolean enable
    ) {
        db = d;
        this.limiter = limiter;
        this.demo = demo;
        tx = t;
        json = j;
        this.key = key;
        this.from = from;
        this.testRecipient = testRecipient.strip();
        this.url = url.replaceFirst("/+$", "");
        live = enable && !demo && !key.isBlank() && !from.isBlank() && url.startsWith("https://");
    }

    public boolean permitted(String email) {
        return testRecipient.isEmpty() || testRecipient.equalsIgnoreCase(email);
    }

    public boolean accepted(int status, String body) throws java.io.IOException {
        return status / 100 == 2 && !json.readTree(body).path("id").asText("").isBlank();
    }

    @Override
    @Transactional
    public Object subscribe(Map<String, Object> b, String clientAddress) {
        limiter.limit(clientAddress, "subscribe", 10);
        require(demo || live, "Newsletter signup is not configured yet.");
        require(yes(b, "consent"), "Please consent to the market newsletter.");
        String email = email(b),
            id = id(),
            confirm = Credentials.token();
        require(permitted(email), "Newsletter signup is not available for this address.");
        var es = db.rows("SELECT * FROM subscribers WHERE email=? FOR UPDATE", email);
        var out = new HashMap<String, Object>();
        out.put("message", "Check your inbox to confirm your subscription.");
        if (!es.isEmpty()) {
            var e = es.get(0);
            if ("Active".equals(e.get("stateName"))) return out;
            id = val(e, "id");
            if ("Pending".equals(e.get("stateName"))) confirm = val(e, "confirmKey");
            else db.write(
                "UPDATE subscribers SET state_name='Pending',confirm_key=?,stop_key=? WHERE id=?",
                confirm,
                Credentials.token(),
                id
            );
        } else db.write(
            "INSERT INTO subscribers(id,email,state_name,confirm_key,stop_key) VALUES(?,?,'Pending',?,?)",
            id,
            email,
            confirm,
            Credentials.token()
        );
        db.write(
            "INSERT INTO mail_outbox(id,subscriber_id,purpose,state_name) VALUES(?,?,?,'Pending') ON DUPLICATE KEY UPDATE id=id",
            id(),
            id,
            "confirm:" + confirm
        );
        if (demo) {
            out.put("previewConfirm", confirm);
            out.put("message", "Demo email preview: confirm below. No email was sent.");
        }
        return out;
    }

    @Override
    public Object confirm(Map<String, Object> b) {
        var s = db.one(
            "SELECT id,state_name FROM subscribers WHERE confirm_key=?",
            field(b, "token", 30, 64)
        );
        require(!"Unsubscribed".equals(s.get("stateName")), "This link is no longer active.");
        db.write(
            "UPDATE subscribers SET state_name='Active' WHERE id=? AND state_name='Pending'",
            s.get("id")
        );
        return Map.of("message", "You’re on the list. Welcome to the market letters!");
    }

    @Override
    public Object stop(Map<String, Object> b) {
        db.write(
            "UPDATE subscribers SET state_name='Unsubscribed' WHERE stop_key=?",
            field(b, "token", 30, 64)
        );
        return Map.of(
            "message",
            "Subscription preferences updated. No further campaign emails will be sent."
        );
    }

    @Override
    public Object list(StaffPrincipal actor) {
        actor.requireManager();
        return Map.of(
            "subscribers",
            db.rows(
                "SELECT id,email,state_name,created_at FROM subscribers ORDER BY created_at DESC LIMIT 250"
            ),
            "campaigns",
            db.rows("SELECT * FROM campaigns ORDER BY created_at DESC LIMIT 150"),
            "deliveries",
            db.rows(
                "SELECT o.id,CASE WHEN o.purpose LIKE 'confirm:%' THEN 'Confirmation' ELSE o.purpose END AS campaign,s.email,o.state_name,o.created_at FROM mail_outbox o JOIN subscribers s ON s.id=o.subscriber_id ORDER BY o.created_at DESC LIMIT 100"
            ),
            "mode",
            demo ? "Demo" : live ? "Live" : "Not configured"
        );
    }

    @Override
    @Transactional
    public Object campaign(Map<String, Object> b, StaffPrincipal actor) {
        actor.requireManager();
        String id = val(b, "id"),
            sub = field(b, "subject", 3, 120),
            text = field(b, "body", 5, 4000),
            state = val(b, "state");
        require(List.of("Draft", "Scheduled").contains(state), "Invalid campaign state.");
        Timestamp due = null;
        if (state.equals("Scheduled")) {
            require(demo || live, "Configure the email provider first.");
            try {
                due = Timestamp.from(
                    val(b, "sendAt").isBlank()
                        ? Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS)
                        : Instant.parse(val(b, "sendAt"))
                );
            } catch (Exception e) {
                throw bad("Invalid send time.");
            }
        }
        if (id.isBlank()) {
            id = id();
            db.write(
                "INSERT INTO campaigns(id,subject_line,body_text,state_name,scheduled_for) VALUES(?,?,?,?,?)",
                id,
                sub,
                text,
                state,
                due
            );
        } else {
            var c = db.one("SELECT state_name FROM campaigns WHERE id=? FOR UPDATE", id);
            require(
                List.of("Draft", "Scheduled").contains(c.get("stateName")),
                "Published campaigns cannot be edited."
            );
            db.write(
                "UPDATE campaigns SET subject_line=?,body_text=?,state_name=?,scheduled_for=? WHERE id=?",
                sub,
                text,
                state,
                due,
                id
            );
        }
        return Map.of("id", id);
    }

    @Override
    public Object optOut(String id, StaffPrincipal actor) {
        actor.requireManager();
        db.write("UPDATE subscribers SET state_name='Unsubscribed' WHERE id=?", id);
        return Map.of("ok", true);
    }

    @Override
    public Object retry(String id, StaffPrincipal actor) {
        actor.requireManager();
        require(
            db.write("UPDATE mail_outbox SET state_name='Pending' WHERE id=? AND state_name='Failed'", id) ==
                1,
            "Only failed deliveries can be retried."
        );
        return Map.of("ok", true);
    }

    @Scheduled(fixedDelay = 15000, initialDelay = 15000)
    public void deliver() {
        if (!demo && !live) return;
        // An interrupted provider call may already have delivered: surface it for reconciliation, do not resend automatically.
        db.write(
            "UPDATE mail_outbox SET state_name='Failed' WHERE state_name='Sending' AND created_at<?",
            Timestamp.from(Instant.now().minusSeconds(900))
        );
        for (var c : db.rows(
            "SELECT id FROM campaigns WHERE state_name='Scheduled' AND scheduled_for<=CURRENT_TIMESTAMP LIMIT 5"
        ))
            tx.executeWithoutResult(s -> {
                String id = val(c, "id");
                if (
                    db.write(
                        "UPDATE campaigns SET state_name='Queued' WHERE state_name='Scheduled' AND id=?",
                        id
                    ) == 1
                ) for (var u : db.rows("SELECT id FROM subscribers WHERE state_name='Active'"))
                    db.write(
                        "INSERT INTO mail_outbox(id,subscriber_id,purpose,state_name) VALUES(?,?,?,'Pending')",
                        id(),
                        u.get("id"),
                        id
                    );
            });
        for (var job : db.rows(
            "SELECT id,subscriber_id,purpose FROM mail_outbox WHERE state_name='Pending' ORDER BY created_at LIMIT 20"
        )) {
            String id = val(job, "id"),
                purpose = val(job, "purpose");
            if (
                db.write(
                    "UPDATE mail_outbox SET state_name='Sending' WHERE id=? AND state_name='Pending'",
                    id
                ) != 1
            ) continue;
            String result = "Skipped";
            try {
                var u = db.one("SELECT * FROM subscribers WHERE id=?", job.get("subscriberId"));
                boolean confirm = purpose.startsWith("confirm:");
                if (
                    permitted(val(u, "email")) &&
                    (confirm
                        ? "Pending".equals(u.get("stateName")) &&
                          purpose.equals("confirm:" + u.get("confirmKey"))
                        : "Active".equals(u.get("stateName")))
                ) {
                    if (demo) result = "Simulated";
                    else {
                        String subject, text;
                        if (confirm) {
                            subject = "Confirm your market letters";
                            text =
                                "Confirm your subscription: " +
                                url +
                                "/#newsletter/confirm/" +
                                u.get("confirmKey");
                        } else {
                            var c = db.one("SELECT * FROM campaigns WHERE id=?", purpose);
                            subject = val(c, "subjectLine");
                            text = val(c, "bodyText");
                        }
                        text += "\n\nUnsubscribe: " + url + "/#newsletter/unsubscribe/" + u.get("stopKey");
                        var req = HttpRequest.newBuilder(URI.create("https://api.resend.com/emails"))
                            .timeout(Duration.ofSeconds(8))
                            .header("Authorization", "Bearer " + key)
                            .header("Idempotency-Key", id)
                            .header("Content-Type", "application/json")
                            .POST(
                                HttpRequest.BodyPublishers.ofString(
                                    json.writeValueAsString(
                                        Map.of(
                                            "from",
                                            from,
                                            "to",
                                            List.of(u.get("email")),
                                            "subject",
                                            subject,
                                            "text",
                                            text
                                        )
                                    )
                                )
                            )
                            .build();
                        var response = http.send(req, HttpResponse.BodyHandlers.ofString());
                        result = accepted(response.statusCode(), response.body()) ? "Accepted" : "Failed";
                    }
                }
            } catch (Exception e) {
                result = "Failed";
            }
            db.write("UPDATE mail_outbox SET state_name=? WHERE id=?", result, id);
        }
        db.write(
            "UPDATE campaigns SET state_name='Finished' WHERE state_name='Queued' AND NOT EXISTS (SELECT 1 FROM mail_outbox m WHERE m.purpose=campaigns.id AND m.state_name IN ('Pending','Sending'))"
        );
    }
}
