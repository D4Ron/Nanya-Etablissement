<?php

namespace App\Policies;

class LessonLogPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'lessons';
    }
}
