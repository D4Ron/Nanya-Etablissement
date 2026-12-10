<?php

namespace App\Filament\Teacher\Resources\LessonLogs\Pages;

use App\Filament\Teacher\Resources\LessonLogs\LessonLogResource;
use App\Support\Portal\CurrentTeacher;
use Filament\Resources\Pages\CreateRecord;

class CreateLessonLog extends CreateRecord
{
    protected static string $resource = LessonLogResource::class;

    protected function afterFill(): void
    {
        if ($course = request()->integer('cours')) {
            $this->data['teaching_assignment_id'] = $course;
        }
    }

    protected function mutateFormDataBeforeCreate(array $data): array
    {
        // Only into one of the teacher's own courses.
        abort_unless(\App\Models\TeachingAssignment::whereKey($data['teaching_assignment_id'])->where('staff_profile_id', CurrentTeacher::id())->exists(), 403);

        return $data + ['author_id' => auth()->id()];
    }

    protected function getRedirectUrl(): string
    {
        return static::getResource()::getUrl('index');
    }
}
