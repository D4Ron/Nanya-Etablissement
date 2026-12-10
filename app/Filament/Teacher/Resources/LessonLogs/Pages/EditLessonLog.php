<?php

namespace App\Filament\Teacher\Resources\LessonLogs\Pages;

use App\Filament\Teacher\Resources\LessonLogs\LessonLogResource;
use App\Support\Portal\CurrentTeacher;
use Filament\Resources\Pages\EditRecord;

class EditLessonLog extends EditRecord
{
    protected static string $resource = LessonLogResource::class;

    protected function mutateFormDataBeforeSave(array $data): array
    {
        abort_unless(\App\Models\TeachingAssignment::whereKey($data['teaching_assignment_id'])->where('staff_profile_id', CurrentTeacher::id())->exists(), 403);

        return $data;
    }

    protected function getRedirectUrl(): string
    {
        return static::getResource()::getUrl('index');
    }
}
