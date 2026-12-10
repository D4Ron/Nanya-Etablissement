<?php

namespace App\Policies;

class LectureCheckPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'attendance';
    }
}
