<?php

namespace App\Filament\Resources\Students\Pages;

use App\Filament\Resources\Students\StudentResource;
use App\Models\Enrolment;
use Filament\Resources\Pages\CreateRecord;

class CreateStudent extends CreateRecord
{
    protected static string $resource = StudentResource::class;

    protected function afterCreate(): void
    {
        if ($classId = $this->data['school_class_id'] ?? null) {
            Enrolment::create(['student_id' => $this->record->getKey(), 'school_class_id' => $classId]);
        }
    }

    protected function getCreatedNotificationTitle(): ?string
    {
        return "Dossier créé — matricule {$this->record->matricule}";
    }

    protected function getRedirectUrl(): string
    {
        return static::getResource()::getUrl('view', ['record' => $this->record]);
    }
}
