<?php

namespace App\Enums;

use Filament\Support\Contracts\HasLabel;

enum StudentStatus: string implements HasLabel
{
    case Active = 'active';
    case Suspended = 'suspended';
    case Graduated = 'graduated';
    case Left = 'left';

    public function getLabel(): string
    {
        return match ($this) {
            self::Active => 'Actif',
            self::Suspended => 'Suspendu',
            self::Graduated => 'Diplômé',
            self::Left => 'Parti',
        };
    }

}
