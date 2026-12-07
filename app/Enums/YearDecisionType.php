<?php

namespace App\Enums;

use Filament\Support\Contracts\HasLabel;
use Filament\Support\Contracts\HasColor;

/** Décision de fin d’année (conseil de classe ou jury). */
enum YearDecisionType: string implements HasLabel, HasColor
{
    case Pending = 'pending';
    case Promoted = 'promoted';
    case Repeat = 'repeat';
    case Graduated = 'graduated';
    case Excluded = 'excluded';

    public function getLabel(): string
    {
        return match ($this) {
            self::Pending => 'En attente',
            self::Promoted => 'Admis(e) en classe supérieure',
            self::Repeat => 'Redouble',
            self::Graduated => 'Diplômé(e)',
            self::Excluded => 'Exclu(e)',
        };
    }

    public function getColor(): string
    {
        return match ($this) {
            self::Pending => 'gray',
            self::Promoted => 'success',
            self::Repeat => 'warning',
            self::Graduated => 'success',
            self::Excluded => 'danger',
        };
    }
}
