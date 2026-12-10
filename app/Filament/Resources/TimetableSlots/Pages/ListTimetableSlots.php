<?php

namespace App\Filament\Resources\TimetableSlots\Pages;

use App\Filament\Resources\TimetableSlots\TimetableSlotResource;
use Filament\Actions\CreateAction;
use Filament\Resources\Pages\ListRecords;

class ListTimetableSlots extends ListRecords
{
    protected static string $resource = TimetableSlotResource::class;

    protected function getHeaderActions(): array
    {
        return [\Filament\Actions\Action::make('grid')->label('Voir la grille')->url(\App\Filament\Pages\Timetable::getUrl())->color('gray'), CreateAction::make()];
    }
}
