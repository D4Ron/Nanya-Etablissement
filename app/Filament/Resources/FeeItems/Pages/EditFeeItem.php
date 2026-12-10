<?php

namespace App\Filament\Resources\FeeItems\Pages;

use App\Filament\Resources\FeeItems\FeeItemResource;
use Filament\Resources\Pages\EditRecord;

class EditFeeItem extends EditRecord
{
    protected static string $resource = FeeItemResource::class;

    protected function getRedirectUrl(): string
    {
        return static::getResource()::getUrl('index');
    }
}
