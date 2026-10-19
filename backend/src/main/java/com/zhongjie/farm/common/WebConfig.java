package com.zhongjie.farm.common;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {
    /**
     * 注册登录拦截器并配置放行路径
     *
     * @param registry 拦截器注册表
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new LoginInterceptor())
                .addPathPatterns("/**")
                .excludePathPatterns("/css/**", "/js/**", "/images/**", "/uploads/**", "/ai/**", "/error", "/favicon.ico");
    }
}
