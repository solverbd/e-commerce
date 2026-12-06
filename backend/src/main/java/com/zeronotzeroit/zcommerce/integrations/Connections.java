package com.zeronotzeroit.zcommerce.integrations;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zeronotzeroit.zcommerce.config.ProviderRoutes;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Secrets and destinations come only from deployment configuration, never from a browser. */
@Service
public class Connections {

    final ObjectMapper json;
    final boolean allowed;
    final String publicUrl;
    final ProviderRoutes routes;
    final HttpClient client = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .followRedirects(HttpClient.Redirect.NEVER)
        .build();
    public static final Map<String, List<String>> KEYS = Map.of(
        "steadfast",
        List.of("STEADFAST_API_KEY", "STEADFAST_SECRET"),
        "redx",
        List.of("REDX_TOKEN", "COURIER_AREAS"),
        "pathao",
        List.of(
            "PATHAO_CLIENT_ID",
            "PATHAO_CLIENT_SECRET",
            "PATHAO_USERNAME",
            "PATHAO_PASSWORD",
            "PATHAO_STORE_ID",
            "COURIER_AREAS"
        ),
        "sslcommerz",
        List.of("SSLCOMMERZ_STORE_ID", "SSLCOMMERZ_PASSWORD", "PUBLIC_URL"),
        "analytics",
        List.of("ANALYTICS_URL", "ANALYTICS_SECRET"),
        "crm",
        List.of("CRM_URL", "CRM_SECRET")
    );

    Connections(
        ObjectMapper json,
        ProviderRoutes routes,
        @Value("${app.live}") boolean live,
        @Value("${app.demo}") boolean demo,
        @Value("${app.public-url}") String url
    ) {
        this.json = json;
        this.routes = routes;
        allowed = live && !demo;
        publicUrl = url.replaceFirst("/+$", "");
    }

    public ProviderRoutes routes() { return routes; }

    static String env(String k) {
        return Objects.toString(System.getenv(k), "").strip();
    }

    public boolean configured(String code) {
        return (
            allowed &&
            KEYS.containsKey(code) &&
            !routes.target(code).equals("disabled") &&
            KEYS.getOrDefault(code, List.of())
                .stream()
                .allMatch(k -> !env(k).isBlank())
        );
    }

    public void ready(String code) {
        require(
            configured(code),
            "Set the server credentials, select an approved provider environment and enable live integrations first."
        );
    }

    Map<String, Object> send(
        String method,
        String url,
        Map<String, String> headers,
        String body
    ) throws Exception {
        var uri = URI.create(url);
        if (!"https".equals(uri.getScheme()) || uri.getUserInfo() != null) throw new IllegalArgumentException(
            "HTTPS endpoint required"
        );
        var b = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(12));
        headers.forEach(b::header);
        b.method(
            method,
            body.isEmpty() ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body)
        );
        var response = client.send(b.build(), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) throw new IllegalStateException(
            "Provider returned HTTP " + response.statusCode()
        );
        return response.body().isBlank()
            ? new HashMap<>()
            : json.readValue(response.body(), new TypeReference<Map<String, Object>>() {});
    }

    static String form(Map<String, ?> b) {
        return b
            .entrySet()
            .stream()
            .map(
                e ->
                    URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) +
                    "=" +
                    URLEncoder.encode(String.valueOf(e.getValue()), StandardCharsets.UTF_8)
            )
            .collect(Collectors.joining("&"));
    }

    public String startPayment(Map<String, Object> o) throws Exception {
        ready("sslcommerz");
        routes.checkPayment(val(o, "paymentMode"));
        require(publicUrl.startsWith("https://"), "Set an HTTPS public callback URL first.");
        var b = new HashMap<String, Object>();
        b.putAll(
            Map.of(
                "store_id",
                env("SSLCOMMERZ_STORE_ID"),
                "store_passwd",
                env("SSLCOMMERZ_PASSWORD"),
                "total_amount",
                o.get("total"),
                "currency",
                "BDT",
                "tran_id",
                o.get("id"),
                "product_name",
                "Marketplace order",
                "product_category",
                "Retail",
                "product_profile",
                "general",
                "shipping_method",
                "Courier"
            )
        );
        b.putAll(
            Map.of(
                "cus_name",
                o.get("customerName"),
                "cus_phone",
                o.get("phone"),
                "cus_add1",
                o.get("address"),
                "cus_city",
                "Dhaka",
                "cus_country",
                "Bangladesh",
                "cus_email",
                o.get("customerEmail"),
                "ship_name",
                o.get("customerName"),
                "ship_add1",
                o.get("address"),
                "ship_city",
                "Dhaka",
                "ship_country",
                "Bangladesh"
            )
        );
        b.put("num_of_item", 1);
        for (String v : List.of("success", "fail", "cancel"))
            b.put(v + "_url", publicUrl + "/api/payments/return/" + v);
        b.put("ipn_url", publicUrl + "/api/payments/ipn");
        var result = send(
            "POST",
            routes.base("sslcommerz") + "/gwprocess/v4/api.php",
            Map.of("Content-Type", "application/x-www-form-urlencoded"),
            form(b)
        );
        String url = val(result, "GatewayPageURL");
        require(
            "SUCCESS".equals(result.get("status")) && url.startsWith(routes.base("sslcommerz") + "/"),
            "The gateway did not create a checkout session."
        );
        return url;
    }

    public boolean verified(Map<String, Object> o, String validation) throws Exception {
        ready("sslcommerz");
        routes.checkPayment(val(o, "paymentMode"));
        String query = form(
            Map.of(
                "val_id",
                validation,
                "store_id",
                env("SSLCOMMERZ_STORE_ID"),
                "store_passwd",
                env("SSLCOMMERZ_PASSWORD"),
                "format",
                "json",
                "v",
                "1"
            )
        );
        var v = send(
            "GET",
            routes.base("sslcommerz") + "/validator/api/validationserverAPI.php?" + query,
            Map.of(),
            ""
        );
        return matchesPayment(o, v);
    }

    public static boolean matchesPayment(Map<String, Object> o, Map<String, Object> v) {
        return (
            List.of("VALID", "VALIDATED").contains(val(v, "status")) &&
            o.get("id").equals(v.get("tran_id")) &&
            "BDT".equals(v.get("currency")) &&
            new java.math.BigDecimal(val(v, "amount")).compareTo(new java.math.BigDecimal(val(o, "total"))) ==
                0 &&
            "0".equals(val(v, "risk_level"))
        );
    }

    @SuppressWarnings("unchecked")
    public String book(String code, Map<String, Object> o, List<Map<String, Object>> lines) throws Exception {
        ready(code);
        String address = val(o, "address") + ", " + val(o, "area") + ", Dhaka";
        int cash = "COD".equals(o.get("paymentMethod")) ? (int) o.get("total") : 0;
        var h = new HashMap<String, String>();
        h.put("Content-Type", "application/json");
        String reference;
        int grams = 0,
            qty = 0;
        for (var l : lines) {
            int q = (int) l.get("quantity");
            qty += q;
            grams += q * (int) l.get("weightGrams");
        }
        if (code.equals("steadfast")) {
            h.put("Api-Key", env("STEADFAST_API_KEY"));
            h.put("Secret-Key", env("STEADFAST_SECRET"));
            var result = send(
                "POST",
                routes.base(code) + "/create_order",
                h,
                json.writeValueAsString(
                    Map.of(
                        "invoice",
                        o.get("id"),
                        "recipient_name",
                        o.get("customerName"),
                        "recipient_phone",
                        o.get("phone"),
                        "recipient_address",
                        address,
                        "cod_amount",
                        cash,
                        "note",
                        o.get("note")
                    )
                )
            );
            reference = val(
                (Map<String, Object>) result.getOrDefault("consignment", Map.of()),
                "tracking_code"
            );
        } else {
            var regions = json.readTree(env("COURIER_AREAS"));
            var area = regions.path(val(o, "area"));
            require(!area.isMissingNode(), "No courier mapping for this delivery area.");
            if (code.equals("redx")) {
                require(area.path("redx").asInt() > 0, "Missing RedX area ID.");
                h.put("API-ACCESS-TOKEN", "Bearer " + env("REDX_TOKEN"));
                var b = new HashMap<String, Object>();
                b.putAll(
                    Map.of(
                        "customer_name",
                        o.get("customerName"),
                        "customer_phone",
                        o.get("phone"),
                        "delivery_area",
                        o.get("area"),
                        "delivery_area_id",
                        area.get("redx").asInt(),
                        "customer_address",
                        address,
                        "merchant_invoice_id",
                        o.get("id"),
                        "cash_collection_amount",
                        cash,
                        "parcel_weight",
                        grams,
                        "value",
                        o.get("subtotal"),
                        "instruction",
                        o.get("note")
                    )
                );
                reference = val(
                    send("POST", routes.base(code) + "/parcel", h, json.writeValueAsString(b)),
                    "tracking_id"
                );
            } else {
                require(
                    area.path("city").asInt() > 0 && area.path("zone").asInt() > 0,
                    "Missing Pathao city / zone mapping."
                );
                String base = routes.base(code);
                var auth = send(
                    "POST",
                    base + "/issue-token",
                    h,
                    json.writeValueAsString(
                        Map.of(
                            "client_id",
                            env("PATHAO_CLIENT_ID"),
                            "client_secret",
                            env("PATHAO_CLIENT_SECRET"),
                            "grant_type",
                            "password",
                            "username",
                            env("PATHAO_USERNAME"),
                            "password",
                            env("PATHAO_PASSWORD")
                        )
                    )
                );
                h.put("Authorization", "Bearer " + auth.get("access_token"));
                var b = new HashMap<String, Object>();
                b.putAll(
                    Map.of(
                        "store_id",
                        Integer.parseInt(env("PATHAO_STORE_ID")),
                        "merchant_order_id",
                        o.get("id"),
                        "recipient_name",
                        o.get("customerName"),
                        "recipient_phone",
                        o.get("phone"),
                        "recipient_address",
                        address,
                        "recipient_city",
                        area.get("city").asInt(),
                        "recipient_zone",
                        area.get("zone").asInt(),
                        "delivery_type",
                        48,
                        "item_type",
                        2,
                        "item_weight",
                        grams / 1000.0
                    )
                );
                if (area.path("area").asInt() > 0) b.put("recipient_area", area.get("area").asInt());
                b.put("item_quantity", qty);
                b.put("amount_to_collect", cash);
                b.put("item_description", "Marketplace order");
                b.put("special_instruction", o.get("note"));
                var result = send("POST", base + "/orders", h, json.writeValueAsString(b));
                reference = val(
                    (Map<String, Object>) result.getOrDefault("data", Map.of()),
                    "consignment_id"
                );
            }
        }
        require(!reference.isBlank() && reference.length() <= 90, "No tracking reference returned.");
        return reference;
    }

    public void webhook(String code, Map<String, Object> payload) throws Exception {
        ready(code);
        String body = json.writeValueAsString(payload),
            prefix = code.toUpperCase(Locale.ROOT);
        var mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(env(prefix + "_SECRET").getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String signature = "sha256=" + HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
        var uri = URI.create(env(prefix + "_URL"));
        require("https".equals(uri.getScheme()) && uri.getUserInfo() == null, "HTTPS webhook required.");
        var req = HttpRequest.newBuilder(uri)
            .timeout(Duration.ofSeconds(10))
            .header("Content-Type", "application/json")
            .header("X-ZCommerce-Signature", signature)
            .header("X-FruitPop-Signature", signature) // compatibility for existing receivers
            .header("Idempotency-Key", val(payload, "id"))
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build();
        var res = client.send(req, HttpResponse.BodyHandlers.discarding());
        if (res.statusCode() / 100 != 2) throw new IllegalStateException("Webhook rejected");
    }
}
