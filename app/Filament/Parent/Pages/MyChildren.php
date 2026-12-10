<?php

namespace App\Filament\Parent\Pages;

use App\Filament\Shared\FamilyHome;
use App\Models\Student;
use Illuminate\Support\Collection;

class MyChildren extends FamilyHome
{
    protected static ?string $navigationLabel = 'Mes enfants';
    protected static ?string $title = 'Mes enfants';

    public function audience(): string { return 'parent'; }

    protected function children(): Collection
    {
        $guardians = auth()->user()->guardianProfiles()->pluck('id');

        return Student::withoutGlobalScopes()->with('establishment.country')
            ->whereNull('deleted_at')
            ->whereHas('guardians', fn ($query) => $query->withoutGlobalScopes()->whereIn('guardians.id', $guardians))
            ->orderBy('birth_date')->get()
            // Adults' files are theirs alone.
            ->reject(fn (Student $student) => $student->isUniversityStudent())->values();
    }
}
