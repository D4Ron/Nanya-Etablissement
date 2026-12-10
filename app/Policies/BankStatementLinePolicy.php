<?php

namespace App\Policies;

class BankStatementLinePolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'finance';
    }
}
