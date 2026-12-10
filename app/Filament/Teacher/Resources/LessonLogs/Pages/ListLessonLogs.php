<?php

namespace App\Filament\Teacher\Resources\LessonLogs\Pages;

use App\Filament\Teacher\Resources\LessonLogs\LessonLogResource;
use Filament\Actions\CreateAction;
use Filament\Resources\Pages\ListRecords;

class ListLessonLogs extends ListRecords
{
    protected static string $resource = LessonLogResource::class;

    protected function getHeaderActions(): array
    {
        return [CreateAction::make()];
    }
}
