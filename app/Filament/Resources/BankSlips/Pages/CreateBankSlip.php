<?php

namespace App\Filament\Resources\BankSlips\Pages;

use App\Filament\Resources\BankSlips\BankSlipResource;
use Filament\Resources\Pages\CreateRecord;

class CreateBankSlip extends CreateRecord
{
    protected static string $resource = BankSlipResource::class;

    protected function mutateFormDataBeforeCreate(array $data): array
    {
        return $data + ['recorded_by' => auth()->id()];
    }

    protected function getRedirectUrl(): string
    {
        return static::getResource()::getUrl('index');
    }
}
