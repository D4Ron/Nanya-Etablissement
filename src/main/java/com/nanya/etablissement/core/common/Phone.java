package com.nanya.etablissement.core.common;

/**
 * Phone numbers are stored as +22890123456, however they were typed
 * ("90 12 34 56", "0022890123456", "+228 90-12-34-56"), so the same parent is found
 * by number and SMS providers accept it.
 */
public final class Phone {

    private Phone() {
    }

    /** @param countryPrefix "+228" when the number may be local, or null. */
    public static String normalize(String raw, String countryPrefix) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        String digits = trimmed.replaceAll("\\D", "");
        if (digits.isEmpty()) {
            return null;
        }
        if (trimmed.startsWith("+")) {
            return "+" + digits;
        }
        if (digits.startsWith("00")) {
            return "+" + digits.substring(2);
        }
        if (countryPrefix != null) {
            String prefix = countryPrefix.replaceAll("\\D", "");
            if (digits.startsWith(prefix) && digits.length() > prefix.length() + 6) {
                return "+" + digits;
            }
            return "+" + prefix + digits.replaceFirst("^0+", "");
        }
        return "+" + digits;
    }

    public static boolean isPlausible(String normalized) {
        return normalized != null && normalized.matches("\\+\\d{8,15}");
    }
}
