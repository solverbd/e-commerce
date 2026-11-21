package com.fruitpop.market.config;

import static com.fruitpop.market.utility.URLConstraint.*;
import static org.springframework.http.HttpMethod.*;

import com.fruitpop.market.authentication.StaffSessions;
import com.fruitpop.market.filter.JwtAuthenticationFilter;
import com.fruitpop.market.filter.SecurityErrors;
import java.util.*;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.*;

@Configuration(proxyBeanMethods = false)
public class SecurityConfig {
    private static final PathPatternRequestMatcher.Builder PATH = PathPatternRequestMatcher.withDefaults();

    private static RequestMatcher both(HttpMethod method, String... suffixes) {
        List<RequestMatcher> routes = new ArrayList<>();
        for (String base : List.of(API, V1)) for (String suffix : suffixes) {
            routes.add(PATH.matcher(method, base + suffix));
            if (GET.equals(method)) routes.add(PATH.matcher(HEAD, base + suffix));
        }
        return new OrRequestMatcher(routes);
    }

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, StaffSessions sessions, SecurityErrors errors) throws Exception {
        var guest = new OrRequestMatcher(
            both(GET, "/store", "/products", "/vendor-directory", "/fruits/{id}/reviews", "/support/{id}"),
            both(POST, "/visits", "/orders", "/orders/track", "/orders/{id}/cancel-payment", "/coupons/preview", "/fruits/{id}/reviews",
                "/support", "/support/{id}", "/newsletter/subscribe", "/newsletter/confirm", "/newsletter/unsubscribe",
                "/payments/{id}/start", "/payments/{id}/demo-confirm", "/payments/ipn", "/payments/return/{outcome}"),
            PATH.matcher(POST, API + "/staff/login"), PATH.matcher(POST, API + "/desk/login"),
            PATH.matcher(POST, Auth.ROOT + Auth.LOGIN), PATH.matcher(POST, Auth.ROOT + Auth.DESK_LOGIN));
        // STATELESS is for the servlet SecurityContext only. StaffSessions is still required on EVERY private request.
        return http.securityMatcher(PATH.matcher(API + "/**"))
            .csrf(AbstractHttpConfigurer::disable).httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable).logout(AbstractHttpConfigurer::disable).requestCache(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(e -> e.authenticationEntryPoint(errors).accessDeniedHandler(errors))
            .authorizeHttpRequests(a -> a
                .requestMatchers(guest).permitAll()
                .requestMatchers(PATH.matcher(POST, Auth.ROOT + Auth.LOGOUT), PATH.matcher(POST, API + "/staff/logout")).authenticated()
                .requestMatchers(both(null, "/desk/**")).hasAnyRole("MANAGER", "REPRESENTATIVE")
                .requestMatchers(PATH.matcher(Product.ROOT + "/**"), both(null, REPORTS + "/**"),
                    both(GET, "/staff/workspace", "/staff/orders", "/staff/products", "/staff/vendors"),
                    PATH.matcher(POST, API + "/staff/products"), both(POST, "/staff/vendors", "/staff/orders/{id}/pack")).hasAnyRole("MANAGER", "VENDOR")
                .requestMatchers(both(null, STAFF + "/**")).hasRole("MANAGER")
                .anyRequest().denyAll())
            .addFilterBefore(new JwtAuthenticationFilter(sessions, guest, errors), UsernamePasswordAuthenticationFilter.class)
            .build();
    }
}
