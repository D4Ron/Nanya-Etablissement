<?php

namespace App\Filament\Teacher\Resources\Assessments\Pages;

use App\Filament\Teacher\Resources\Assessments\AssessmentResource;
use App\Support\Portal\CurrentTeacher;
use Filament\Resources\Pages\EditRecord;

class EditAssessment extends EditRecord
{
    protected static string $resource = AssessmentResource::class;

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
