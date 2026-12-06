package com.zeronotzeroit.zcommerce.config;

import static com.zeronotzeroit.zcommerce.utility.Inputs.*;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Only operator-selected, fixed provider origins. Never fall through from sandbox to production. */
@Component
public class ProviderRoutes {

    final String payment, courier;

    public ProviderRoutes(
        @Value("${SSLCOMMERZ_ENV:sandbox}") String payment,
        @Value("${COURIER_ENV:disabled}") String courier
    ) {
        this.payment = payment;
        this.courier = courier;
    }

    public String target(String code) {
        if (code.equals("sslcommerz")) return mode(payment);
        if (!COURIERS.contains(code)) return "webhook";
        // No verified non-dispatching Steadfast sandbox route. Do not experiment on the real booking endpoint.
        if (code.equals("steadfast") && !courier.equals("production")) return "disabled";
        return mode(courier);
    }

    private static String mode(String env) {
        return switch (env) {
            case "production" -> "live";
            case "sandbox" -> "sandbox";
            default -> "disabled";
        };
    }

    public String base(String code) {
        String mode = target(code);
        require(
            mode.equals("sandbox") || mode.equals("live"),
            "No approved route in this provider environment."
        );
        boolean sandbox = mode.equals("sandbox");
        return switch (code) {
            case "sslcommerz" -> sandbox
                ? "https://sandbox.sslcommerz.com"
                : "https://securepay.sslcommerz.com";
            case "steadfast" -> "https://portal.packzy.com/api/v1";
            case "redx" -> (sandbox ? "https://sandbox.redx.com.bd" : "https://openapi.redx.com.bd") +
                "/v1.0.0-beta";
            case "pathao" -> (sandbox
                ? "https://courier-api-sandbox.pathao.com"
                : "https://api-hermes.pathao.com") + "/aladdin/api/v1";
            default -> throw bad("Unknown provider.");
        };
    }

    public void checkPayment(String stored) {
        require(
            (stored.equals("sandbox") || stored.equals("live")) && stored.equals(target("sslcommerz")),
            "Payment environment mismatch. Reconcile this reservation before retrying."
        );
    }

    public void checkShipment(String code, String paymentMode) {
        require(!"demo".equals(paymentMode), "Demo-paid orders cannot create external shipments.");
        require(
            paymentMode.equals("cod") || target(code).equals(paymentMode),
            "Payment and courier environments must match."
        );
    }
}
