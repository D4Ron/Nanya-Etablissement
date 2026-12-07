<?php

namespace App\Enums;

use Filament\Support\Contracts\HasLabel;

enum CycleType: string implements HasLabel
{
    case Preschool = 'preschool';
    case Primary = 'primary';
    case LowerSecondary = 'lower_secondary';
    case UpperSecondary = 'upper_secondary';
    case University = 'university';

    public function getLabel(): string
    {
        return match ($this) {
            self::Preschool => 'Préscolaire',
            self::Primary => 'Primaire',
            self::LowerSecondary => 'Collège',
            self::UpperSecondary => 'Lycée',
            self::University => 'Université',
        };
    }

    /** Default way the year is split for this cycle. */
    public function defaultPeriodType(): PeriodType
    {
        return $this === self::University ? PeriodType::Semester : PeriodType::Trimester;
    }
}
