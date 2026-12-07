<?php

namespace App\Enums;

use Filament\Support\Contracts\HasLabel;

/** Domaines suivis au préscolaire. */
enum SkillDomain: string implements HasLabel
{
    case Language = 'language';
    case Motor = 'motor';
    case Social = 'social';
    case Discovery = 'discovery';
    case Arts = 'arts';

    public function getLabel(): string
    {
        return match ($this) {
            self::Language => 'Langage',
            self::Motor => 'Motricité',
            self::Social => 'Vivre ensemble',
            self::Discovery => 'Découverte du monde',
            self::Arts => 'Expression artistique',
        };
    }
}
