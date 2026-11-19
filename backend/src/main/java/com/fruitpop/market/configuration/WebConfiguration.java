package com.fruitpop.market.configuration;

import com.fruitpop.market.authentication.SessionInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class WebConfiguration implements WebMvcConfigurer {
    private final SessionInterceptor sessions;
    public WebConfiguration(SessionInterceptor sessions) { this.sessions = sessions; }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(sessions).addPathPatterns("/api/staff/**", "/api/desk", "/api/desk/**")
            .excludePathPatterns("/api/staff/login", "/api/desk/login");
    }
}
