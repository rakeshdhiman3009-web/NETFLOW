package com.netflow;

import java.util.regex.Pattern;

final class Validate {
    private static final Pattern EMAIL = Pattern.compile("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$");
    private static final Pattern IPV4 =
            Pattern.compile("^((25[0-5]|2[0-4]\\d|1?\\d?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1?\\d?\\d)$");

    private Validate() { }

    static String text(String value, String field, int max) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " cannot be empty");
        String v = value.strip();
        if (v.length() > max) throw new IllegalArgumentException(field + " must be at most " + max + " characters");
        return v;
    }

    static String email(String value) {
        String v = text(value, "Email", 120).toLowerCase();
        if (!EMAIL.matcher(v).matches()) throw new IllegalArgumentException("Invalid email address");
        return v;
    }

    static String ip(String value) {
        String v = text(value, "IP address", 15);
        if (!IPV4.matcher(v).matches()) throw new IllegalArgumentException("Invalid IPv4 address: " + v);
        return v;
    }
}
