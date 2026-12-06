package com.zeronotzeroit.zcommerce.config;

import static com.zeronotzeroit.zcommerce.utility.URLConstraint.*;
import static org.springframework.http.HttpMethod.*;

import com.zeronotzeroit.zcommerce.authentication.StaffSessions;
import com.zeronotzeroit.zcommerce.customer.BuyerSessions;
import com.zeronotzeroit.zcommerce.filter.JwtAuthenticationFilter;
import com.zeronotzeroit.zcommerce.filter.SecurityErrors;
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
    SecurityFilterChain apiSecurity(HttpSecurity http, StaffSessions sessions, BuyerSessions buyers, SecurityErrors errors) throws Exception {
        var guest = new OrRequestMatcher(
            both(GET, "/store", "/products", "/vendor-directory", "/fruits/{id}/reviews", "/products/{id}/reviews", "/support/{id}"),
            both(POST, "/visits", "/orders", "/orders/track", "/orders/{id}/cancel-payment", "/coupons/preview", "/fruits/{id}/reviews", "/products/{id}/reviews",
                "/support", "/support/{id}", "/newsletter/subscribe", "/newsletter/confirm", "/newsletter/unsubscribe",
                "/payments/{id}/start", "/payments/{id}/demo-confirm", "/payments/ipn", "/payments/return/{outcome}"),
            PATH.matcher(POST, V1 + "/account/register"), PATH.matcher(POST, V1 + "/account/login"),
            PATH.matcher(POST, Auth.ROOT + "/staff-login"), PATH.matcher(POST, Auth.ROOT + "/vendor-login"),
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
                .requestMatchers(PATH.matcher(V1 + "/account/**")).hasRole("BUYER")
                .requestMatchers(PATH.matcher(V1 + "/access/roles/**")).hasRole("SUPER_ADMIN")
                .requestMatchers(PATH.matcher(POST, Auth.ROOT + Auth.LOGOUT), PATH.matcher(POST, API + "/staff/logout")).authenticated()
                .requestMatchers(PATH.matcher(GET, Auth.ROOT + "/me")).authenticated()
                .requestMatchers(both(GET, "/staff/workspace")).hasAnyRole("SUPER_ADMIN", "SUPER_MANAGEMENT", "MANAGER", "VENDOR", "ADMIN", "ACCOUNTANT", "DIGITAL_MARKETER", "PRODUCT_MANAGER", "CUSTOMER_SERVICE", "SALESPERSON")
                .requestMatchers(PATH.matcher(V1 + "/access/users/**")).hasAuthority("feature:access")
                .requestMatchers(both(null, "/desk/**")).hasAuthority("feature:desk")
                .requestMatchers(PATH.matcher(Product.ROOT + "/**"), both(null,"/staff/products", "/staff/inventory-audits")).hasAuthority("feature:inventory")
                .requestMatchers(both(null,"/staff/orders/**")).hasAuthority("feature:orders")
                .requestMatchers(both(null,"/staff/customers/**", "/staff/coupons/**")).hasAuthority("feature:customers")
                .requestMatchers(both(null,"/staff/vendors")).hasAuthority("feature:vendors")
                .requestMatchers(both(GET,"/staff/shop-options")).hasAnyAuthority("feature:settings","feature:inventory")
                .requestMatchers(both(GET,"/staff/product-options")).hasAnyAuthority("feature:poster","feature:documents")
                .requestMatchers(both(null,"/staff/settings")).hasAuthority("feature:settings")
                .requestMatchers(both(null,"/staff/integrations/**", "/staff/events/**")).hasAuthority("feature:integrations")
                .requestMatchers(both(null,REPORTS + "/**")).hasAuthority("feature:reports")
                .requestMatchers(both(null,STUDIO+"/books",STUDIO+"/settle",STUDIO+"/journal/**",STUDIO+"/close-period")).hasAuthority("feature:books")
                .requestMatchers(both(null,STUDIO+"/documents/**",STUDIO+"/templates")).hasAuthority("feature:documents")
                .requestMatchers(both(null,STUDIO+"/team",STUDIO+"/attendance",STUDIO+"/payroll")).hasAuthority("feature:team")
                .requestMatchers(both(null,STUDIO+"/news/**")).hasAuthority("feature:news")
                .requestMatchers(both(null,STUDIO+"/reviews/**")).hasAuthority("feature:reviews")
                .requestMatchers(both(null,BACKUPS+"/**")).hasAuthority("feature:backups")
                .anyRequest().denyAll())
            .addFilterBefore(new JwtAuthenticationFilter(sessions, buyers, PATH.matcher(V1 + "/account/**"), guest, errors), UsernamePasswordAuthenticationFilter.class)
            .build();
    }
}
