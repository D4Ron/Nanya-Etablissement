<?php

namespace App\Policies;

class RequiredDocumentPolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'cycles';
    }
}
