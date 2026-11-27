package com.airrs.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.airrs.repository.UserRepository;

/**
 * Registers role checks for staff pages while leaving anonymous reporter routes public.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final RoleAccessInterceptor roleAccessInterceptor;

    public WebConfig(UserRepository userRepository) {
        this.roleAccessInterceptor = new RoleAccessInterceptor(userRepository);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(roleAccessInterceptor)
                .addPathPatterns("/authority/**", "/admin/**");
    }
}
