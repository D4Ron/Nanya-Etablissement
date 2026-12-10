<?php

namespace App\Filament\Resources\TimetableSlots\Pages;

use App\Filament\Resources\TimetableSlots\TimetableSlotResource;
use Filament\Resources\Pages\CreateRecord;

class CreateTimetableSlot extends CreateRecord
{
    protected static string $resource = TimetableSlotResource::class;

    protected function getRedirectUrl(): string
    {
        return static::getResource()::getUrl('index');
    }
}
