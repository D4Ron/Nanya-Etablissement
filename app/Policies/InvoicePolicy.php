<?php

namespace App\Policies;

class InvoicePolicy extends EstablishmentPolicy
{
    protected function resource(): string
    {
        return 'finance';
    }
}
