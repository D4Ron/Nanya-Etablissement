<?php

namespace App\Filament\Resources\Students\Support;

use App\Models\Enrolment;
use App\Models\SchoolClass;
use Closure;

/** Class picker shared by the student form and the enrolments tab. */
class ClassOptions
{
    /** Classes of the current year, grouped by cycle, with headcount. */
    public static function currentYear(): array
    {
        return SchoolClass::query()
            ->whereHas('academicYear', fn ($q) => $q->where('is_current', true))
            ->with('level.cycle')
            ->withCount('activeEnrolments')
            ->get()
            ->sortBy(fn (SchoolClass $c) => sprintf('%03d-%03d-%s', $c->level->cycle->position, $c->level->position, $c->name))
            ->groupBy(fn (SchoolClass $c) => $c->level->cycle->name)
            ->map(fn ($classes) => $classes->mapWithKeys(fn (SchoolClass $c) => [
                $c->id => $c->capacity
                    ? "{$c->name} — {$c->active_enrolments_count}/{$c->capacity}"
                    : $c->name,
            ]))
            ->toArray();
    }

    /** All classes, every year, newest first. */
    public static function all(): array
    {
        return SchoolClass::query()
            ->with('academicYear')
            ->get()
            ->sortByDesc(fn (SchoolClass $c) => $c->academicYear->starts_on)
            ->groupBy(fn (SchoolClass $c) => $c->academicYear->name)
            ->map(fn ($classes) => $classes->pluck('name', 'id'))
            ->toArray();
    }

    /**
     * Same checks as the Enrolment model, as a field rule so the message
     * shows under the field instead of failing the whole action.
     */
    public static function rule(?int $studentId, ?Enrolment $current = null): Closure
    {
        return function (string $attribute, mixed $value, Closure $fail) use ($studentId, $current): void {
            $class = SchoolClass::find($value);

            if (! $class) {
                return;
            }

            $duplicate = $studentId && Enrolment::query()
                ->where('student_id', $studentId)
                ->where('academic_year_id', $class->academic_year_id)
                ->when($current, fn ($q) => $q->whereKeyNot($current->getKey()))
                ->exists();

            if ($duplicate) {
                $fail('Cet apprenant est déjà inscrit pour cette année scolaire.');
            }

            $moving = ! $current || (int) $current->school_class_id !== (int) $class->id;

            if ($moving && $class->isFull()) {
                $fail("La classe {$class->name} a atteint sa capacité ({$class->capacity}).");
            }
        };
    }
}
