<?php

namespace App\Enums;

use Filament\Support\Contracts\HasLabel;
use Filament\Support\Contracts\HasColor;

/** Niveau d’acquisition d’une compétence (préscolaire). */
enum SkillLevel: string implements HasLabel, HasColor
{
    case Acquired = 'acquired';
    case InProgress = 'in_progress';
    case NotYet = 'not_yet';

    public function getLabel(): string
    {
        return match ($this) {
            self::Acquired => 'Acquis',
            self::InProgress => 'En cours d’acquisition',
            self::NotYet => 'Pas encore acquis',
        };
    }

    public function getColor(): string
    {
        return match ($this) {
            self::Acquired => 'success',
            self::InProgress => 'warning',
            self::NotYet => 'gray',
        };
    }
}
