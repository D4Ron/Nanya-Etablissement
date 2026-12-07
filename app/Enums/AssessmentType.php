<?php

namespace App\Enums;

use Filament\Support\Contracts\HasLabel;

/** Nature d’une évaluation. */
enum AssessmentType: string implements HasLabel
{
    case Quiz = 'quiz';
    case Homework = 'homework';
    case Exam = 'exam';
    case Practical = 'practical';
    case Final = 'final';

    public function getLabel(): string
    {
        return match ($this) {
            self::Quiz => 'Interrogation',
            self::Homework => 'Devoir',
            self::Exam => 'Composition',
            self::Practical => 'Travaux pratiques',
            self::Final => 'Examen final',
        };
    }
}
