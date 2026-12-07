<?php

namespace App\Filament\Resources\Staff\Pages;

use App\Filament\Resources\Staff\StaffResource;
use App\Models\User;
use Filament\Facades\Filament;
use Filament\Resources\Pages\CreateRecord;
use Illuminate\Database\Eloquent\Model;

class CreateStaff extends CreateRecord
{
    protected static string $resource = StaffResource::class;

    /** One account per person across the group: reuse it if the e-mail is known. */
    protected function handleRecordCreation(array $data): Model
    {
        $user = User::firstWhere('email', $data['email']) ?? User::create($data);

        Filament::getTenant()->users()->syncWithoutDetaching([$user->getKey()]);

        return $user;
    }

    protected function afterCreate(): void
    {
        // The team (establishment) is already set, so the role is scoped to it.
        $this->record->syncRoles([$this->data['role']]);
    }

    protected function getRedirectUrl(): string
    {
        return static::getResource()::getUrl('index');
    }
}
