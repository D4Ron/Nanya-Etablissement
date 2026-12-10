<?php

namespace App\Filament\Pages;

use App\Filament\Shared\Options;
use App\Models\StaffProfile;
use App\Models\TimetableSlot;
use BackedEnum;
use Filament\Pages\Page;
use Filament\Support\Icons\Heroicon;
use Illuminate\Support\Collection;

/** The week as a grid, for a class or for a teacher. */
class Timetable extends Page
{
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedCalendar;
    protected static string|\UnitEnum|null $navigationGroup = 'Pédagogie';
    protected static ?int $navigationSort = 3;
    protected static ?string $navigationLabel = 'Emplois du temps';
    protected static ?string $title = 'Emplois du temps';
    protected static ?string $slug = 'emplois-du-temps';
    protected string $view = 'filament.pages.timetable';

    public ?int $classId = null;
    public ?int $teacherId = null;

    public static function canAccess(): bool
    {
        return auth()->user()?->can('viewAny', TimetableSlot::class) ?? false;
    }

    public function mount(): void
    {
        $this->classId = (int) (request()->query('classe') ?: array_key_first(Options::currentClasses()));
    }

    public function updatedClassId(): void { $this->teacherId = null; }
    public function updatedTeacherId(): void { if ($this->teacherId) { $this->classId = null; } }

    public function getViewData(): array
    {
        return [
            'classes' => Options::currentClasses(),
            'teachers' => StaffProfile::with('user')->get()->sortBy('name')->pluck('name', 'id')->all(),
            'lessons' => $this->slots(),
        ];
    }

    private function slots(): Collection
    {
        return TimetableSlot::query()
            ->with(['assignment.subject', 'assignment.schoolClass', 'assignment.teacher.user', 'room'])
            ->whereHas('assignment', fn ($query) => $query
                ->when($this->teacherId, fn ($q) => $q->where('staff_profile_id', $this->teacherId))
                ->when(! $this->teacherId, fn ($q) => $q->where('school_class_id', $this->classId)))
            ->get();
    }
}
