<?php

namespace App\Filament\Shared;

use App\Enums\AttendanceStatus;
use App\Models\AttendanceRecord;
use App\Models\SchoolClass;
use Closure;
use Filament\Actions\Action;
use Filament\Forms\Components\DatePicker;
use Filament\Forms\Components\TextInput;
use Filament\Forms\Components\ToggleButtons;
use Filament\Notifications\Notification;
use Filament\Schemas\Components\Grid;
use Filament\Support\Icons\Heroicon;

/**
 * "Faire l'appel": one line per student, Présent by default. Saved per day;
 * absences and lateness reach the families straight away (AttendanceObserver).
 */
class RollCallAction
{
    /** @param Closure(mixed $record): SchoolClass $resolveClass */
    public static function make(Closure $resolveClass, string $name = 'rollCall'): Action
    {
        return Action::make($name)
            ->label('Faire l’appel')
            ->icon(Heroicon::OutlinedClipboardDocumentCheck)
            ->modalHeading(fn ($record) => 'Appel — '.$resolveClass($record)->name)
            ->modalWidth('3xl')
            ->modalSubmitActionLabel('Enregistrer l’appel')
            ->fillForm(function ($record) use ($resolveClass): array {
                $class = $resolveClass($record);
                $today = AttendanceRecord::where('school_class_id', $class->id)->whereDate('date', today())->whereNull('timetable_slot_id')
                    ->get()->keyBy('student_id');

                return [
                    'date' => today()->toDateString(),
                    'status' => $class->students()->mapWithKeys(fn ($s) => [$s->id => $today->get($s->id)?->status?->value ?? AttendanceStatus::Present->value])->all(),
                    'late' => $class->students()->mapWithKeys(fn ($s) => [$s->id => $today->get($s->id)?->minutes_late])->all(),
                ];
            })
            ->schema(fn ($record) => [
                DatePicker::make('date')->label('Date')->required()->maxDate(today()),
                ...$resolveClass($record)->students()->map(fn ($student) => Grid::make(4)->schema([
                    ToggleButtons::make("status.{$student->id}")->label($student->full_name)
                        ->options(AttendanceStatus::class)->inline()->required()->columnSpan(3),
                    TextInput::make("late.{$student->id}")->label('Retard (min)')->numeric()->minValue(1)->maxValue(240),
                ]))->all(),
            ])
            ->action(function (array $data, $record) use ($resolveClass): void {
                $class = $resolveClass($record);
                $absent = 0;

                foreach ($class->students() as $student) {
                    // Filament hands back the enum itself when the options come from an enum.
                    $status = $data['status'][$student->id] ?? AttendanceStatus::Present;
                    $status = $status instanceof AttendanceStatus ? $status : AttendanceStatus::from($status);
                    $absent += $status === AttendanceStatus::Absent ? 1 : 0;

                    // whereDate, so that SQLite (which stores a time) finds the earlier record too.
                    $record = AttendanceRecord::where('student_id', $student->id)->whereDate('date', $data['date'])->whereNull('timetable_slot_id')->first()
                        ?? new AttendanceRecord(['student_id' => $student->id, 'date' => $data['date']]);

                    // A justified absence stays justified when the roll is taken again.
                    if ($record->status === AttendanceStatus::Excused && $status === AttendanceStatus::Absent) {
                        continue;
                    }

                    $record->fill([

                            'school_class_id' => $class->id,
                            'status' => $status,
                            'minutes_late' => $status === AttendanceStatus::Late ? ($data['late'][$student->id] ?? null) : null,
                            'recorded_by' => auth()->id(),
                    ])->save();
                }

                Notification::make()->title('Appel enregistré')
                    ->body($absent ? "{$absent} absent(s) — les familles sont prévenues." : 'Classe au complet.')
                    ->success()->send();
            });
    }
}
