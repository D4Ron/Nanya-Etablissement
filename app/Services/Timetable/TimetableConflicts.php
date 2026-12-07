<?php

namespace App\Services\Timetable;

use App\Models\TeachingAssignment;
use App\Models\TimetableSlot;

/**
 * Finds the slots that overlap a new or moved slot on the same day for the
 * same class, the same teacher or the same room (within one school year).
 */
class TimetableConflicts
{
    /** @return list<string> human-readable conflicts, empty when the slot fits */
    public function for(TimetableSlot $slot): array
    {
        $assignment = TeachingAssignment::withoutGlobalScopes()->with('schoolClass')->find($slot->teaching_assignment_id);

        if (! $assignment) {
            return [];
        }

        $overlapping = TimetableSlot::withoutGlobalScopes()
            ->with(['assignment' => fn ($query) => $query->withoutGlobalScopes()->with(['schoolClass', 'subject', 'teacher.user']), 'room'])
            ->where('establishment_id', $assignment->establishment_id)
            ->where('weekday', $slot->weekday)
            ->where('starts_at', '<', $slot->ends_at)
            ->where('ends_at', '>', $slot->starts_at)
            ->when($slot->exists, fn ($query) => $query->whereKeyNot($slot->getKey()))
            ->whereHas('assignment.schoolClass', fn ($query) => $query->withoutGlobalScopes()
                ->where('academic_year_id', $assignment->schoolClass->academic_year_id))
            ->get();

        $messages = [];

        foreach ($overlapping as $other) {
            $what = "{$other->assignment->subject->name} en {$other->assignment->schoolClass->name} ({$other->hours})";

            if ($other->assignment->school_class_id === $assignment->school_class_id) {
                $messages[] = "La classe a déjà cours à cette heure : {$what}.";
            }

            if ($assignment->staff_profile_id && $other->assignment->staff_profile_id === $assignment->staff_profile_id) {
                $messages[] = "L’enseignant(e) {$other->assignment->teacher->name} est déjà pris(e) : {$what}.";
            }

            if ($slot->room_id && $other->room_id === (int) $slot->room_id) {
                $messages[] = "La salle {$other->room->name} est déjà occupée : {$what}.";
            }
        }

        return array_values(array_unique($messages));
    }
}
