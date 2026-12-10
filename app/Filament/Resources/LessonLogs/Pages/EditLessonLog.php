<?php

namespace App\Filament\Resources\LessonLogs\Pages;

use App\Filament\Resources\LessonLogs\LessonLogResource;
use Filament\Resources\Pages\EditRecord;

class EditLessonLog extends EditRecord
{
    protected static string $resource = LessonLogResource::class;

    protected function getRedirectUrl(): string
    {
        return static::getResource()::getUrl('index');
    }
}
