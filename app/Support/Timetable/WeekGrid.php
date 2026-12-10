<?php

namespace App\Support\Timetable;

use App\Models\TimetableSlot;
use Illuminate\Support\Collection;

/** Lays slots out as a week: rows are time ranges, columns are days. */
class WeekGrid
{
    /**
     * @param  Collection<int, TimetableSlot>  $slots
     * @return array{days: array<int, string>, rows: list<array{time: string, cells: array<int, list<TimetableSlot>>}>}
     */
    public static function build(Collection $slots): array
    {
        $days = collect(TimetableSlot::DAYS)->only($slots->pluck('weekday')->unique()->sort()->values()->all() ?: [1, 2, 3, 4, 5])->all();

        $rows = $slots->groupBy(fn (TimetableSlot $s) => substr($s->starts_at, 0, 5).'–'.substr($s->ends_at, 0, 5))
            ->sortKeys()
            ->map(fn ($group, $time) => [
                'time' => $time,
                'cells' => collect($days)->keys()->mapWithKeys(fn ($d) => [$d => $group->where('weekday', $d)->values()->all()])->all(),
            ])
            ->values()->all();

        return compact('days', 'rows');
    }
}
