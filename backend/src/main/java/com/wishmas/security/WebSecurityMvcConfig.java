package com.wishmas.security;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
class WebSecurityMvcConfig implements WebMvcConfigurer {

    private final VerifiedEmailInterceptor verifiedEmailInterceptor;
    private final ActiveAccountInterceptor activeAccountInterceptor;

    WebSecurityMvcConfig(VerifiedEmailInterceptor verifiedEmailInterceptor, ActiveAccountInterceptor activeAccountInterceptor) {
        this.verifiedEmailInterceptor = verifiedEmailInterceptor;
        this.activeAccountInterceptor = activeAccountInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(activeAccountInterceptor);
        registry.addInterceptor(verifiedEmailInterceptor);
    }
}
