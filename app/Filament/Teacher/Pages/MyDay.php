<?php

namespace App\Filament\Teacher\Pages;

use App\Filament\Shared\RollCallAction;
use App\Models\Assessment;
use App\Models\TeachingAssignment;
use App\Models\TimetableSlot;
use App\Support\Portal\CurrentTeacher;
use Filament\Actions\Action;
use Filament\Pages\Page;
use Filament\Panel;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Concerns\InteractsWithTable;
use Filament\Tables\Contracts\HasTable;
use Filament\Tables\Table;
use Illuminate\Contracts\Support\Htmlable;

/** Today's lessons, the week, and one line per class taught with the daily actions. */
class MyDay extends Page implements HasTable
{
    use InteractsWithTable;

    protected string $view = 'portal.teacher-day';
    protected static string|\BackedEnum|null $navigationIcon = Heroicon::OutlinedSun;
    protected static ?string $navigationLabel = 'Ma journée';
    protected static ?int $navigationSort = 0;

    public static function getRoutePath(Panel $panel): string
    {
        return '/';
    }

    public function getTitle(): string|Htmlable
    {
        return 'Bonjour '.explode(' ', auth()->user()->name)[0];
    }

    public function getSubheading(): ?string
    {
        return ucfirst(now()->locale('fr')->isoFormat('dddd D MMMM YYYY'));
    }

    protected function getViewData(): array
    {
        $slots = TimetableSlot::with(['assignment.subject', 'assignment.schoolClass', 'room'])
            ->whereHas('assignment', fn ($query) => $query->where('staff_profile_id', CurrentTeacher::id()))->get();

        return [
            'week' => $slots,
            'today' => $slots->where('weekday', now()->dayOfWeekIso)->sortBy('starts_at')->values(),
            'toGrade' => Assessment::with('assignment.subject', 'assignment.schoolClass')->withCount('grades')
                ->whereHas('assignment', fn ($query) => $query->where('staff_profile_id', CurrentTeacher::id()))
                ->whereNull('published_at')->orderBy('held_on')->get(),
        ];
    }

    public function table(Table $table): Table
    {
        return $table
            ->heading('Mes classes')
            ->query(fn () => TeachingAssignment::query()->with(['subject', 'schoolClass'])->withCount('assessments')
                ->where('staff_profile_id', CurrentTeacher::id())
                ->whereHas('schoolClass.academicYear', fn ($query) => $query->where('is_current', true)))
            ->paginated(false)
            ->columns([
                TextColumn::make('schoolClass.name')->label('Classe')->weight('medium'),
                TextColumn::make('subject.name')->label('Matière'),
                TextColumn::make('weekly_hours')->label('h / sem.')->placeholder('—')->alignEnd(),
                TextColumn::make('students')->label('Élèves')->alignEnd()->getStateUsing(fn (TeachingAssignment $record) => $record->schoolClass->students()->count()),
                TextColumn::make('assessments_count')->label('Évaluations')->alignEnd(),
            ])
            ->recordActions([
                RollCallAction::make(fn (TeachingAssignment $record) => $record->schoolClass),
                Action::make('assess')->label('Évaluation')->icon(Heroicon::OutlinedPlus)->color('gray')
                    ->url(fn (TeachingAssignment $record) => \App\Filament\Teacher\Resources\Assessments\AssessmentResource::getUrl('create', ['cours' => $record->id])),
                Action::make('log')->label('Cahier de texte')->icon(Heroicon::OutlinedBookmarkSquare)->color('gray')
                    ->url(fn (TeachingAssignment $record) => \App\Filament\Teacher\Resources\LessonLogs\LessonLogResource::getUrl('create', ['cours' => $record->id])),
            ]);
    }
}
