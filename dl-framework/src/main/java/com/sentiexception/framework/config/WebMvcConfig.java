package com.sentiexception.framework.config;

import com.sentiexception.framework.auth.AccessTokenAuthenticator;
import com.sentiexception.framework.interceptor.AuthInterceptor;
import com.sentiexception.framework.interceptor.LogInterceptor;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

@Configuration(proxyBeanMethods = false)
class WebMvcConfig implements WebMvcConfigurer {
    private final AuthInterceptor authInterceptor;

    WebMvcConfig(AccessTokenAuthenticator authenticator) {
        this.authInterceptor = new AuthInterceptor(authenticator);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new LogInterceptor()).order(0);
        registry.addInterceptor(authInterceptor).order(1);
    }

    @Bean
    SmartInitializingSingleton authenticationAnnotationValidator(
            @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings) {
        return () -> mappings.getHandlerMethods().values().forEach(AuthInterceptor::validate);
    }
}
