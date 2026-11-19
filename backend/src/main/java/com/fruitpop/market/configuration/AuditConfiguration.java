package com.fruitpop.market.configuration;

import com.fruitpop.market.authentication.StaffPrincipal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Configuration(proxyBeanMethods = false)
@EnableJpaAuditing(auditorAwareRef = "staffAuditor", dateTimeProviderRef = "auditTime", modifyOnCreate = true)
public class AuditConfiguration {
    @Bean
    AuditorAware<Integer> staffAuditor() {
        return () -> {
            if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs &&
                attrs.getRequest().getAttribute(StaffPrincipal.ATTRIBUTE) instanceof StaffPrincipal staff) {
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
