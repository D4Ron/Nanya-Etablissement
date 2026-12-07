<?php

namespace App\Enums;

use Filament\Support\Contracts\HasLabel;

enum PeriodType: string implements HasLabel
{
    case Trimester = 'trimester';
    case Semester = 'semester';

    public function getLabel(): string
    {
        return match ($this) {
            self::Trimester => 'Trimestre',
            self::Semester => 'Semestre',
        };
    }

    public function periodsPerYear(): int
    {
        return $this === self::Semester ? 2 : 3;
    }
}
