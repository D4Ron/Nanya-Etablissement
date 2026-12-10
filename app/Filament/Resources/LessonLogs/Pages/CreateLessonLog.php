<?php

namespace App\Filament\Resources\LessonLogs\Pages;

use App\Filament\Resources\LessonLogs\LessonLogResource;
use Filament\Resources\Pages\CreateRecord;

class CreateLessonLog extends CreateRecord
{
    protected static string $resource = LessonLogResource::class;

    protected function mutateFormDataBeforeCreate(array $data): array
    {
        return $data + ['author_id' => auth()->id()];
    }

    protected function getRedirectUrl(): string
    {
        return static::getResource()::getUrl('index');
    }
}
