<?php

namespace App\Enums;

use Filament\Support\Contracts\HasLabel;

enum EnrolmentStatus: string implements HasLabel
{
    case Pending = 'pending';
    case Active = 'active';
    case Withdrawn = 'withdrawn';
    case Completed = 'completed';

    public function getLabel(): string
    {
        return match ($this) {
            self::Pending => 'En attente',
            self::Active => 'Inscrit',
            self::Withdrawn => 'Retiré',
            self::Completed => 'Terminé',
        };
    }

}
