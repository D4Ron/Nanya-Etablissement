<?php

namespace App\Enums;

use Filament\Support\Contracts\HasLabel;
use Filament\Support\Contracts\HasColor;

/** Étapes du dossier de candidature. */
enum AdmissionStatus: string implements HasLabel, HasColor
{
    case Submitted = 'submitted';
    case UnderReview = 'under_review';
    case TestScheduled = 'test_scheduled';
    case Accepted = 'accepted';
    case Waitlisted = 'waitlisted';
    case Rejected = 'rejected';
    case Enrolled = 'enrolled';

    public function getLabel(): string
    {
        return match ($this) {
            self::Submitted => 'Reçu',
            self::UnderReview => 'En étude',
            self::TestScheduled => 'Test programmé',
            self::Accepted => 'Accepté',
            self::Waitlisted => 'Liste d’attente',
            self::Rejected => 'Refusé',
            self::Enrolled => 'Inscrit',
        };
    }

    public function getColor(): string
    {
        return match ($this) {
            self::Submitted => 'gray',
            self::UnderReview => 'info',
            self::TestScheduled => 'info',
            self::Accepted => 'success',
            self::Waitlisted => 'warning',
            self::Rejected => 'danger',
            self::Enrolled => 'success',
        };
    }
}
