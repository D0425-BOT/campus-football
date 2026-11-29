package com.campus.football.util;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public final class PasswordUtil {
    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();
    private PasswordUtil() {}
    public static boolean matches(String raw, String hash) {
        if (raw == null || hash == null) return false;
        try { return ENCODER.matches(raw, hash); } catch (Exception e) { return false; }
    }
    public static String encode(String raw) { return ENCODER.encode(raw); }
}
