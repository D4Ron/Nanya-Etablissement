<?php

namespace App\Filament\Resources\AdmissionApplications\Pages;

use App\Filament\Resources\AdmissionApplications\AdmissionApplicationResource;
use Filament\Resources\Pages\CreateRecord;

class CreateAdmissionApplication extends CreateRecord
{
    protected static string $resource = AdmissionApplicationResource::class;

    protected function getRedirectUrl(): string
    {
        return static::getResource()::getUrl('index');
    }
}
