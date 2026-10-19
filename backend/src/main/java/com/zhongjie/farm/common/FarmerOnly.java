package com.zhongjie.farm.common;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记接口仅登录农户（farmerUser 会话）可访问
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface FarmerOnly {
}
