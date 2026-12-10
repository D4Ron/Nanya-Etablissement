<?php

namespace App\Filament\Shared;

use App\Models\AcademicPeriod;
use App\Models\SchoolClass;
use App\Models\TeachingAssignment;

/** Option lists shared by the back-office and the teacher portal. */
class Options
{
    /** Assignments of the current year grouped by class, optionally for one teacher. */
    public static function assignments(?int $staffProfileId = null): array
    {
        return TeachingAssignment::query()
            ->with(['subject', 'schoolClass'])
            ->whereHas('schoolClass.academicYear', fn ($query) => $query->where('is_current', true))
            ->when($staffProfileId, fn ($query) => $query->where('staff_profile_id', $staffProfileId))
            ->get()
            ->sortBy(fn (TeachingAssignment $a) => $a->schoolClass->name.$a->subject->name)
            ->groupBy(fn (TeachingAssignment $a) => $a->schoolClass->name)
            ->map(fn ($group) => $group->mapWithKeys(fn (TeachingAssignment $a) => [$a->id => $a->subject->name]))
            ->toArray();
    }

    public static function currentPeriods(): array
    {
        return AcademicPeriod::query()
            ->whereHas('academicYear', fn ($query) => $query->where('is_current', true))
            ->orderBy('position')->pluck('name', 'id')->all();
    }

    public static function currentPeriodId(): ?int
    {
        $periods = AcademicPeriod::query()->whereHas('academicYear', fn ($query) => $query->where('is_current', true))->orderBy('position')->get();

        return ($periods->first(fn ($p) => today()->between($p->starts_on, $p->ends_on)) ?? $periods->first())?->id;
    }

    public static function currentClasses(): array
    {
        return SchoolClass::query()->whereHas('academicYear', fn ($query) => $query->where('is_current', true))
            ->orderBy('name')->pluck('name', 'id')->all();
    }
}
