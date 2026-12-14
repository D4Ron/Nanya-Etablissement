<?php

namespace App\Support;

use App\Models\Country;

/**
 * Phone numbers in one shape, +22890123456, so the same parent typed three
 * different ways ("90 12 34 56", "0022890123456", "+228 90-12-34-56") is
 * recognised as one person and SMS providers accept the number.
 */
final class Phone
{
    public static function normalize(?string $raw, ?Country $country = null): ?string
    {
        if (blank($raw)) {
            return null;
        }

        $digits = preg_replace('/\D+/', '', $raw);
        $plus = str_starts_with(trim($raw), '+');

        if ($digits === '') {
            return null;
        }

        if (! $plus && str_starts_with($digits, '00')) {
            return '+'.substr($digits, 2);
        }

        if ($plus) {
            return '+'.$digits;
        }

        $prefix = $country ? preg_replace('/\D+/', '', $country->phone_prefix) : null;

        // Already carries the country code without the "+".
        if ($prefix && str_starts_with($digits, $prefix) && strlen($digits) > 9) {
            return '+'.$digits;
        }

        return $prefix ? '+'.$prefix.ltrim($digits, '0') : $digits;
    }

    /** All the shapes a number may have been stored in before normalisation, for lookups. */
    public static function variants(string $normalized, ?Country $country = null): array
    {
        $local = $normalized;
        $prefix = $country ? '+'.preg_replace('/\D+/', '', $country->phone_prefix) : null;

        if ($prefix && str_starts_with($normalized, $prefix)) {
            $local = substr($normalized, strlen($prefix));
        }

        return array_values(array_unique([$normalized, $local, ltrim($normalized, '+')]));
    }

    public static function isPlausible(?string $normalized): bool
    {
        return $normalized !== null && (bool) preg_match('/^\+\d{8,15}$/', $normalized);
    }
}
