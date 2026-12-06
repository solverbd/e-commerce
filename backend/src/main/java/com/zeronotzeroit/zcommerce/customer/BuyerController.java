package com.zeronotzeroit.zcommerce.customer;

import com.zeronotzeroit.zcommerce.checkout.service.StorefrontService;
import com.zeronotzeroit.zcommerce.customer.BuyerSessions.Buyer;
import com.zeronotzeroit.zcommerce.support.service.SupportService;
import com.zeronotzeroit.zcommerce.utility.URLConstraint;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(URLConstraint.V1 + "/account")
class BuyerController {

    private final BuyerAccounts accounts;
    private final BuyerSessions sessions;
    private final StorefrontService store;
    private final SupportService support;

    BuyerController(
        BuyerAccounts accounts,
        BuyerSessions sessions,
        StorefrontService store,
        SupportService support
    ) {
        this.accounts = accounts;
        this.sessions = sessions;
        this.store = store;
        this.support = support;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    Object register(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        return accounts.register(b, r.getRemoteAddr());
    }

    @PostMapping("/login")
    Object login(@RequestBody Map<String, Object> b, HttpServletRequest r) {
        return accounts.login(b, r.getRemoteAddr());
    }

    @GetMapping("/me")
    Object me(@AuthenticationPrincipal Buyer buyer) {
        return accounts.profile(buyer.id());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(@AuthenticationPrincipal Buyer buyer) {
        sessions.close(buyer);
    }

    @GetMapping("/orders")
    Object orders(@AuthenticationPrincipal Buyer buyer, @RequestParam Map<String, String> q) {
        return accounts.history(buyer.id(), q);
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    Object place(
        @AuthenticationPrincipal Buyer buyer,
        @RequestBody Map<String, Object> b,
        HttpServletRequest r
    ) {
        return store.place(b, r.getRemoteAddr(), buyer.id());
    }

    @GetMapping("/orders/{id}")
    Object receipt(@AuthenticationPrincipal Buyer buyer, @PathVariable String id) {
        return accounts.receipt(buyer.id(), id);
    }

    @GetMapping("/chats")
    Object chats(@AuthenticationPrincipal Buyer buyer) {
        return support.buyerThreads(buyer.id());
    }

    @PostMapping("/chats")
    Object start(@AuthenticationPrincipal Buyer buyer, HttpServletRequest r) {
        return support.startFor(buyer.id(), r.getRemoteAddr());
    }

    @GetMapping("/chats/{id}")
    Object read(@AuthenticationPrincipal Buyer buyer, @PathVariable String id) {
        return support.readFor(buyer.id(), id);
    }

    @PostMapping("/chats/{id}")
    Object send(
        @AuthenticationPrincipal Buyer buyer,
        @PathVariable String id,
        @RequestBody Map<String, Object> b,
        HttpServletRequest r
    ) {
        return support.sendFor(buyer.id(), id, b, r.getRemoteAddr());
    }
}
