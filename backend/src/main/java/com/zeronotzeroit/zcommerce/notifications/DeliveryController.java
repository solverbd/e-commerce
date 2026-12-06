package com.zeronotzeroit.zcommerce.notifications;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import com.zeronotzeroit.zcommerce.utility.URLConstraint;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(URLConstraint.V1 + "/staff/events/deliveries")
class DeliveryController {

    private final CommerceEvents events;

    DeliveryController(CommerceEvents events) {
        this.events = events;
    }

    @PostMapping("/{id}/retry")
    Object retry(@PathVariable String id, @AuthenticationPrincipal StaffPrincipal actor) {
        actor.require("integrations");
        events.retry(id);
        return Map.of("queued", true);
    }
}
