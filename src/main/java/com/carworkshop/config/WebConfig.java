package com.carworkshop.config;

import com.carworkshop.security.AccessPolicy;
import com.carworkshop.security.ApiSignInInterceptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Puts {@link ApiSignInInterceptor} in front of the REST API, so no {@code /api} call works anonymously. */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final ObjectProvider<AccessPolicy> accessPolicy;

    public WebConfig(ObjectProvider<AccessPolicy> accessPolicy) {
        this.accessPolicy = accessPolicy;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new ApiSignInInterceptor(accessPolicy)).addPathPatterns("/api/**");
    }
}
