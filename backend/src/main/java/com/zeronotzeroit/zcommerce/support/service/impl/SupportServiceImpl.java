package com.zeronotzeroit.zcommerce.support.service.impl;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;
import static com.zeronotzeroit.zcommerce.utility.MarketRules.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zeronotzeroit.zcommerce.authentication.Credentials;
import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import com.zeronotzeroit.zcommerce.repository.MarketRepository;
import com.zeronotzeroit.zcommerce.studio.service.impl.Studio;
import com.zeronotzeroit.zcommerce.support.service.SupportService;
import com.zeronotzeroit.zcommerce.utility.IntentModel;
import com.zeronotzeroit.zcommerce.utility.RequestLimiter;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class SupportServiceImpl implements SupportService {

    final MarketRepository db;
    final Studio studio;
    private final RequestLimiter limiter;
    private final boolean demo;
    final ObjectMapper json;
    final String endpoint, key, model;
    final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    SupportServiceImpl(
        MarketRepository d,
        Studio s,
        RequestLimiter limiter,
        @Value("${app.demo}") boolean demo,
        ObjectMapper j,
        @Value("${AI_CHAT_URL:}") String endpoint,
        @Value("${AI_CHAT_KEY:}") String key,
        @Value("${AI_CHAT_MODEL:}") String model
    ) {
        db = d;
        studio = s;
        this.limiter = limiter;
        this.demo = demo;
        json = j;
        this.endpoint = endpoint;
        this.key = key;
        this.model = model;
    }

    boolean aiReady() {
        return !demo && endpoint.startsWith("https://") && !key.isBlank() && !model.isBlank();
    }

    static String digest(String v) {
        try {
            return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(v.getBytes(StandardCharsets.UTF_8))
            );
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    Map<String, Object> thread(String id) {
        return messages(db.one("SELECT id,state_name,agent_id,created_at FROM conversations WHERE id=?", id));
    }

    private Map<String, Object> messages(Map<String, Object> t) {
        t.put(
            "messages",
            db.rows(
                "SELECT id,speaker,body_text,created_at FROM chat_messages WHERE conversation_id=? ORDER BY id",
                t.get("id")
            )
        );
        t.put("aiReady", aiReady());
        return t;
    }

    void message(String id, String who, String text) {
        db.write("INSERT INTO chat_messages(conversation_id,speaker,body_text) VALUES(?,?,?)", id, who, text);
    }

    void customer(String id, String threadToken) {
        var t = db.one("SELECT token_hash FROM conversations WHERE id=?", id);
        if (!Credentials.same(val(t, "tokenHash"), digest(threadToken))) throw new ResponseStatusException(
            HttpStatus.NOT_FOUND,
            "Conversation not found."
        );
    }

    @Override
    @Transactional
    public Object start(String clientAddress) {
        limiter.limit(clientAddress, "openChat", 12);
        String t = Credentials.token(),
            id = id();
        db.write("INSERT INTO conversations(id,token_hash,state_name) VALUES(?,?,'Guide')", id, digest(t));
        message(
            id,
            "Market guide",
            "Welcome to the help counter! I can help with delivery, order tracking, and finding a product in the catalog."
        );
        var out = thread(id);
        out.put("token", t);
        return out;
    }

    @Override
    public Object read(String id, String threadToken) {
        customer(id, threadToken);
        return thread(id);
    }

    @Override
    @Transactional
    public Object send(
        String id,
        Map<String, Object> b,
        String clientAddress,
        String threadToken
    ) {
        limiter.limit(clientAddress, "chat", 30);
        customer(id, threadToken);
        var t = db.one("SELECT state_name FROM conversations WHERE id=? FOR UPDATE", id);
        String state = val(t, "stateName");
        require(!state.equals("Closed"), "Start a new conversation.");
        require(
            db.count("SELECT COUNT(*) FROM chat_messages WHERE conversation_id=?", id) < 240,
            "Conversation limit reached. Start a new chat."
        );
        if (yes(b, "handoff")) {
            if (state.equals("Guide")) {
                db.write("UPDATE conversations SET state_name='Waiting' WHERE id=?", id);
                message(
                    id,
                    "Market guide",
                    "Your request is in the representative queue. Replies will appear here."
                );
            }
            return thread(id);
        }
        String q = field(b, "text", 1, 1200);
        message(id, "You", q);
        if (!state.equals("Guide")) return thread(id);
        var c = studio.publicSettings();
        String reply = null;
        if (yes(b, "useAi") && aiReady()) {
            try {
                var info = studio
                    .catalog(c)
                    .stream()
                    .map(p ->
                        Map.of(
                            "product",
                            p.get("name"),
                            "priceBDT",
                            p.get("price"),
                            "unit",
                            p.get("unit"),
                            "available",
                            p.get("stock")
                        )
                    )
                    .toList();
                String sys =
                    "You are Z Commerce's shopping assistant. Answer briefly in the customer's language. Only answer about this store. You cannot change orders or see private data. For specific orders suggest Track order or a representative. Public catalog: " +
                    json.writeValueAsString(info) +
                    ". Delivery: " +
                    faq("delivery", c);
                var body = json.writeValueAsString(
                    Map.of(
                        "model",
                        model,
                        "max_tokens",
                        300,
                        "messages",
                        List.of(
                            Map.of("role", "system", "content", sys),
                            Map.of("role", "user", "content", q)
                        )
                    )
                );
                var req = HttpRequest.newBuilder(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(9))
                    .header("Authorization", "Bearer " + key)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
                var res = http.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() / 100 == 2) {
                    var a = json.readTree(res.body()).at("/choices/0/message/content").asText("").strip();
                    if (!a.isEmpty()) reply = a.substring(0, Math.min(a.length(), 2400));
                }
            } catch (Exception ignored) {
                /* Safe local fallback; never claim an AI reply on failure. */
            }
        }
        message(
            id,
            reply == null ? "Market guide" : "AI assistant",
            reply == null ? (yes(b, "useAi") ? "AI is unavailable right now. " : "") + faq(q, c) : reply
        );
        return thread(id);
    }

    final IntentModel intents = new IntentModel();

    String faq(String q, Map<String, Object> c) {
        String v = intents.predict(q);
        if (v.equals("delivery")) return (
            "We deliver within Dhaka. The first " +
            c.get("baseGrams") +
            " g costs ৳" +
            c.get("deliveryFee") +
            ", plus ৳" +
            c.get("stepFee") +
            " per additional started " +
            c.get("stepGrams") +
            " g. Delivery is free from ৳" +
            c.get("freeShipping") +
            "."
        );
        if (
            v.equals("track")
        ) return "Open Track order with your order number and delivery phone, or select a receipt saved on this device. Please don't post payment credentials here.";
        if (
            v.equals("payment")
        ) return "Cash on delivery is available. Any enabled online payment option is shown at checkout.";
        if (v.equals("picks")) {
            var ps = studio
                .catalog(c)
                .stream()
                .filter(p -> ((Number) p.get("stock")).intValue() > 0)
                .limit(3)
                .map(p -> p.get("name") + " — ৳" + p.get("price") + " / " + p.get("unit"))
                .toList();
            return ps.isEmpty()
                ? "Fresh stock is on the way."
                : "From the current market: " + String.join("; ", ps) + ".";
        }
        return "Try Delivery, Track an order, Payment, or Fresh picks. For anything more specific, request a representative.";
    }


    @Override
    public Object queue(StaffPrincipal actor) {
        String agent = actor.desk();
        return db.rows(
            "SELECT id,state_name,agent_id,created_at FROM conversations WHERE state_name IN ('Waiting','Assigned','Closed') AND (agent_id IS NULL OR agent_id=? OR ?) ORDER BY created_at DESC LIMIT 200",
            agent,
            actor.admin()
        );
    }

    private void allowed(StaffPrincipal actor, Map<String, Object> thread) {
        String agent = actor.desk();
        if ("Guide".equals(thread.get("stateName")) ||
            (!actor.admin() && thread.get("agentId") != null && !agent.equals(thread.get("agentId")))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Conversation is outside your desk assignment.");
        }
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Object view(String id, StaffPrincipal actor) {
        actor.desk();
        var t = db.one("SELECT id,state_name,agent_id,created_at FROM conversations WHERE id=?", id);
        allowed(actor, t);
        return messages(t);
    }

    @Override
    @Transactional
    public Object answer(String id, Map<String, Object> b, StaffPrincipal actor) {
        String a = actor.desk();
        var t = db.one("SELECT * FROM conversations WHERE id=? FOR UPDATE", id);
        allowed(actor, t);
        require(!"Closed".equals(t.get("stateName")), "Conversation is closed.");
        if (yes(b, "close")) {
            db.write("UPDATE conversations SET state_name='Closed',agent_id=? WHERE id=?", a, id);
            message(
                id,
                "Market guide",
                "This conversation has been closed. You can start a new one anytime."
            );
        } else {
            db.write("UPDATE conversations SET state_name='Assigned',agent_id=? WHERE id=?", a, id);
            message(id, "Representative", field(b, "text", 1, 1800));
        }
        return thread(id);
    }
}
