<?php

namespace App\Enums;

use Filament\Support\Contracts\HasLabel;

enum EnrolmentType: string implements HasLabel
{
    case New = 'new';
    case ReEnrolment = 're_enrolment';
    case Transfer = 'transfer';

    public function getLabel(): string
    {
        return match ($this) {
            self::New => 'Nouvelle inscription',
            self::ReEnrolment => 'Réinscription',
            self::Transfer => 'Transfert',
        };
    }

}
