<?php

namespace App\Filament\Shared;

use App\Models\Assessment;
use App\Models\Grade;
use App\Notifications\GradesPublished;
use App\Services\Messaging\GuardianNotifier;
use Filament\Actions\Action;
use Filament\Forms\Components\Checkbox;
use Filament\Forms\Components\TextInput;
use Filament\Notifications\Notification;
use Filament\Schemas\Components\Grid;
use Filament\Support\Icons\Heroicon;

/** Grade entry for one assessment, and publication to families. */
class GradeActions
{
    public static function enter(): Action
    {
        return Action::make('enterGrades')
            ->label('Saisir les notes')
            ->icon(Heroicon::OutlinedPencilSquare)
            ->modalHeading(fn (Assessment $record) => "{$record->title} — {$record->assignment->label}")
            ->modalDescription(fn (Assessment $record) => "Notes sur {$record->max_score}. Laisser vide si la copie n’est pas encore corrigée.")
            ->modalWidth('2xl')
            ->modalSubmitActionLabel('Enregistrer les notes')
            ->authorize('update')
            ->fillForm(function (Assessment $record): array {
                $grades = $record->grades()->get()->keyBy('student_id');

                return [
                    'scores' => $grades->map(fn (Grade $g) => $g->score)->all(),
                    'absent' => $grades->map(fn (Grade $g) => $g->is_absent)->all(),
                ];
            })
            ->schema(fn (Assessment $record) => $record->assignment->schoolClass->students()
                ->map(fn ($student) => Grid::make(3)->schema([
                    TextInput::make("scores.{$student->id}")->label($student->full_name)
                        ->numeric()->minValue(0)->maxValue($record->max_score)->step(0.25)->columnSpan(2),
                    Checkbox::make("absent.{$student->id}")->label('Absent(e)')->inline(false),
                ]))->all())
            ->action(function (array $data, Assessment $record): void {
                foreach ($record->assignment->schoolClass->students() as $student) {
                    $score = $data['scores'][$student->id] ?? null;
                    $absent = (bool) ($data['absent'][$student->id] ?? false);

                    if (! $absent && ($score === null || $score === '')) {
                        Grade::where('assessment_id', $record->id)->where('student_id', $student->id)->delete();

                        continue;
                    }

                    Grade::updateOrCreate(
                        ['assessment_id' => $record->id, 'student_id' => $student->id],
                        ['score' => $absent ? null : (float) $score, 'is_absent' => $absent],
                    );
                }

                Notification::make()->title('Notes enregistrées')->success()->send();
            });
    }

    public static function publish(): Action
    {
        return Action::make('publishGrades')
            ->label('Publier')
            ->icon(Heroicon::OutlinedMegaphone)
            ->requiresConfirmation()
            ->modalDescription('Les notes deviennent visibles dans les espaces parents et élèves, et les familles reçoivent un message.')
            ->visible(fn (Assessment $record) => ! $record->isPublished())
            ->authorize('update')
            ->action(function (Assessment $record): void {
                $record->update(['published_at' => now()]);

                foreach ($record->grades()->with('student')->get() as $grade) {
                    app(GuardianNotifier::class)->notify($grade->student, new GradesPublished($record, $grade));
                }

                Notification::make()->title('Notes publiées')->success()->send();
            });
    }
}
