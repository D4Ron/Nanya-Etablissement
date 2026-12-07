<?php

namespace App\Support\Ui;

/**
 * Soft "chalk" colours for charts, the same family as the demo: muted,
 * readable on paper and on the dark theme, never saturated.
 */
final class Palette
{
    public const CHALK = [
        '#8fa7bd', // dusty blue
        '#c9ad84', // sand
        '#9fb79a', // sage
        '#cf9d97', // clay rose
        '#ab9fc4', // lavender grey
        '#a8b5b2', // slate mist
    ];

    public static function at(int $i): string
    {
        return self::CHALK[$i % count(self::CHALK)];
    }
}
