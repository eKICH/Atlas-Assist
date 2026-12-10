package com.example.atlas.atlas_assist.common;

public final class Masking {

    private Masking() {}

    /** Keeps only the last 4 characters, so logs never hold full account numbers. */
    public static String account(String value) {
        if (value == null) {
            return "null";
        }
        return value.length() <= 4 ? "****" : "****" + value.substring(value.length() - 4);
    }
    
}
