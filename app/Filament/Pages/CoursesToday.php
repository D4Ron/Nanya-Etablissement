<?php

namespace App\Filament\Pages;

use App\Models\LectureCheck;
use App\Models\TimetableSlot;
use BackedEnum;
use Filament\Pages\Page;
use Filament\Support\Icons\Heroicon;
use Illuminate\Support\Carbon;

/** Who teaches what, where and when on a given day, and whether they came. */
class CoursesToday extends Page
{
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedClock;
    protected static string|\UnitEnum|null $navigationGroup = 'Vie scolaire';
    protected static ?int $navigationSort = 0;
    protected static ?string $navigationLabel = 'Cours du jour';
    protected static ?string $title = 'Cours du jour';
    protected static ?string $slug = 'cours-du-jour';
    protected string $view = 'filament.pages.courses-today';

    public ?string $date = null;

    public static function canAccess(): bool
    {
        return auth()->user()?->can('viewAny', TimetableSlot::class) ?? false;
    }

    public function mount(): void
    {
        $this->date = today()->toDateString();
    }

    private function day(): Carbon
    {
        return Carbon::canBeCreatedFromFormat((string) $this->date, 'Y-m-d') ? Carbon::createFromFormat('Y-m-d', $this->date)->startOfDay() : today();
    }

    private function slots()
    {
        return TimetableSlot::query()
            ->with(['assignment.subject', 'assignment.schoolClass' => fn ($query) => $query->withCount('activeEnrolments'), 'assignment.teacher.user', 'room'])
            ->where('weekday', $this->day()->dayOfWeekIso)
            ->whereHas('assignment.schoolClass.academicYear', fn ($query) => $query
                ->whereDate('starts_on', '<=', $this->day())->whereDate('ends_on', '>=', $this->day()))
            ->orderBy('starts_at');
    }

    protected function getViewData(): array
    {
        return [
            'courses' => $this->slots()->get(),
            'checks' => LectureCheck::whereDate('date', $this->day())->pluck('status', 'timetable_slot_id'),
            'canCheck' => $this->canCheck(),
            'label' => ucfirst($this->day()->locale('fr')->isoFormat('dddd D MMMM YYYY')),
        ];
    }

    private function canCheck(): bool
    {
        return auth()->user()->can('create', LectureCheck::class) && $this->day()->lte(today());
    }

    public function check(int $slotId, string $status): void
    {
        abort_unless($this->canCheck() && array_key_exists($status, LectureCheck::STATUSES), 403);
        $slot = $this->slots()->whereKey($slotId)->firstOrFail();

        $check = LectureCheck::where('timetable_slot_id', $slot->id)->whereDate('date', $this->day())->first()
            ?? new LectureCheck(['timetable_slot_id' => $slot->id, 'date' => $this->day()]);
        $check->fill(['status' => $status, 'staff_profile_id' => $slot->assignment->staff_profile_id, 'recorded_by' => auth()->id()])->save();
    }
}
