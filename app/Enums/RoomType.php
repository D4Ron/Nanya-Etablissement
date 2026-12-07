<?php

namespace App\Enums;

use Filament\Support\Contracts\HasLabel;

enum RoomType: string implements HasLabel
{
    case Classroom = 'classroom';
    case Laboratory = 'laboratory';
    case Amphitheatre = 'amphitheatre';
    case ComputerRoom = 'computer_room';
    case Library = 'library';
    case SportsField = 'sports_field';
    case Other = 'other';

    public function getLabel(): string
    {
        return match ($this) {
            self::Classroom => 'Salle de classe',
            self::Laboratory => 'Laboratoire',
            self::Amphitheatre => 'Amphithéâtre',
            self::ComputerRoom => 'Salle informatique',
            self::Library => 'Bibliothèque',
            self::SportsField => 'Terrain de sport',
            self::Other => 'Autre',
        };
    }

}
