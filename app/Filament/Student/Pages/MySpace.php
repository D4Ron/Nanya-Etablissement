<?php

namespace App\Filament\Student\Pages;

use App\Filament\Shared\FamilyHome;
use App\Models\Student;
use Illuminate\Contracts\Support\Htmlable;
use Illuminate\Support\Collection;

class MySpace extends FamilyHome
{
    protected static ?string $navigationLabel = 'Mon espace';

    public function audience(): string { return 'student'; }

    public function getTitle(): string|Htmlable
    {
        return 'Bonjour '.($this->child()?->first_name ?? '').' !';
    }

    protected function children(): Collection
    {
        return Student::withoutGlobalScopes()->with('establishment.country')->whereNull('deleted_at')
            ->where('user_id', auth()->id())->get();
    }
}
