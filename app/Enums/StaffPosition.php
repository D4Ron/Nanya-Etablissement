<?php

namespace App\Enums;

use Filament\Support\Contracts\HasLabel;

/** Poste d’un membre du personnel. */
enum StaffPosition: string implements HasLabel
{
    case Teacher = 'teacher';
    case Supervisor = 'supervisor';
    case Educator = 'educator';
    case Agent = 'agent';

    public function getLabel(): string
    {
        return match ($this) {
            self::Teacher => 'Enseignant',
            self::Supervisor => 'Surveillant',
            self::Educator => 'Éducateur',
            self::Agent => 'Agent',
        };
    }
}
