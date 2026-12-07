<?php

namespace App\Enums;

use Filament\Support\Contracts\HasLabel;

enum GuardianRelationship: string implements HasLabel
{
    case Father = 'father';
    case Mother = 'mother';
    case LegalGuardian = 'legal_guardian';
    case Grandparent = 'grandparent';
    case Uncle = 'uncle';
    case Aunt = 'aunt';
    case Sibling = 'sibling';
    case Other = 'other';

    public function getLabel(): string
    {
        return match ($this) {
            self::Father => 'Père',
            self::Mother => 'Mère',
            self::LegalGuardian => 'Tuteur légal',
            self::Grandparent => 'Grand-parent',
            self::Uncle => 'Oncle',
            self::Aunt => 'Tante',
            self::Sibling => 'Frère ou sœur',
            self::Other => 'Autre',
        };
    }

}
