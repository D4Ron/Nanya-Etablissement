<?php

namespace App\Filament\Resources\BankSlips\Pages;

use App\Filament\Resources\BankSlips\BankSlipResource;
use Filament\Resources\Pages\EditRecord;

class EditBankSlip extends EditRecord
{
    protected static string $resource = BankSlipResource::class;

    protected function getRedirectUrl(): string
    {
        return static::getResource()::getUrl('index');
    }
}
