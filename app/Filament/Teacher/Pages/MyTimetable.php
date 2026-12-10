<?php

namespace App\Filament\Teacher\Pages;

use App\Models\TimetableSlot;
use App\Support\Portal\CurrentTeacher;
use Filament\Pages\Page;
use Filament\Support\Icons\Heroicon;

class MyTimetable extends Page
{
    protected string $view = 'portal.teacher-timetable';
    protected static string|\BackedEnum|null $navigationIcon = Heroicon::OutlinedCalendar;
    protected static ?string $navigationLabel = 'Mon emploi du temps';
    protected static ?string $title = 'Mon emploi du temps';
    protected static ?string $slug = 'emploi-du-temps';
    protected static ?int $navigationSort = 3;

    protected function getViewData(): array
    {
        return ['week' => TimetableSlot::with(['assignment.subject', 'assignment.schoolClass', 'room'])
            ->whereHas('assignment', fn ($query) => $query->where('staff_profile_id', CurrentTeacher::id()))->get()];
    }
}
