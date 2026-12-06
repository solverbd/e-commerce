package com.zeronotzeroit.zcommerce.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Serve the independent staff build; never fall back to the marketplace HTML for staff URLs. */
@Configuration(proxyBeanMethods = false)
public class AdminFrontend implements WebMvcConfigurer {
    private final String assets;

    public AdminFrontend(@Value("${app.admin-ui:classpath:/static/admin/}") String assets) {
        this.assets = assets;
    }

    @Override
    public void addViewControllers(ViewControllerRegistry views) {
        views.addRedirectViewController("/admin", "/admin/");
        views.addViewController("/admin/").setViewName("forward:/admin/index.html");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry resources) {
        resources.addResourceHandler("/admin/**").addResourceLocations(assets);
    }
}
