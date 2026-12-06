package com.zeronotzeroit.zcommerce.config;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.security.core.context.SecurityContextHolder;

@Configuration(proxyBeanMethods = false)
@EnableJpaAuditing(auditorAwareRef = "staffAuditor", dateTimeProviderRef = "auditTime", modifyOnCreate = true)
public class AuditConfiguration {
    @Bean
    AuditorAware<Integer> staffAuditor() {
        return () -> {
            var auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof StaffPrincipal staff) {
                return Optional.of(staff.actorId());
            }
            return Optional.empty();
        };
    }

    @Bean
    DateTimeProvider auditTime() {
        return () -> Optional.of(LocalDateTime.now(ZoneOffset.UTC));
    }
}
