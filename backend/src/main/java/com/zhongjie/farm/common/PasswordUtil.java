package com.zhongjie.farm.common;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * 密码哈希工具：BCrypt 存储，兼容旧明文口令比对（老数据过渡）
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
public final class PasswordUtil {

    /** 密码编码器 */
    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();

    /** 私有构造方法 */
    private PasswordUtil() {}

    /**
     * 对明文密码进行 BCrypt 加密
     *
     * @param raw 明文密码
     * @return 加密后的密码，明文为空返回 null
     */
    public static String encode(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        return ENCODER.encode(raw);
    }

    /**
     * 校验明文密码与存储密码是否匹配
     *
     * @param raw 明文密码
     * @param stored 存储密码（BCrypt 或旧明文）
     * @return 是否匹配
     */
    public static boolean matches(String raw, String stored) {
        if (raw == null || stored == null || stored.isEmpty()) return false;
        if (!isBcrypt(stored)) return raw.equals(stored);
        try {
            return ENCODER.matches(raw, stored);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 判断字符串是否为 BCrypt 哈希
     *
     * @param s 待判断字符串
     * @return 是否 BCrypt 哈希
     */
    public static boolean isBcrypt(String s) {
        return s != null && (s.startsWith("$2a$") || s.startsWith("$2b$") || s.startsWith("$2y$"));
    }
}
