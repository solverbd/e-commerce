package com.zeronotzeroit.zcommerce.config;

import com.zeronotzeroit.zcommerce.authentication.Credentials;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Off unless the operator supplies both values. Never inherit the old manager or demo password. */
@Component
public class BootstrapAdmin {

    private final String password;
    private final String email;

    public BootstrapAdmin(
        @Value("${SUPER_ADMIN_EMAIL:}") String email,
        @Value("${SUPER_ADMIN_PASSWORD:}") String password,
        @Value("${app.admin-password}") String manager
    ) {
        this.email = email.strip().toLowerCase(Locale.ROOT);
        this.password = password;
        if (!this.email.isEmpty() || !password.isEmpty()) {
            if (
                !this.email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+") ||
                this.email.length() > 120 ||
                password.isBlank() ||
                password.length() < 12 ||
                password.length() > 180 ||
                Credentials.same(password, manager)
            ) throw new IllegalStateException(
                "Set SUPER_ADMIN_EMAIL and a distinct 12–180 character SUPER_ADMIN_PASSWORD, or leave both empty."
            );
        }
    }

    public String email() {
        return email;
    }

    public boolean matches(String supplied) {
        return !password.isEmpty() && Credentials.same(supplied, password);
    }
}
