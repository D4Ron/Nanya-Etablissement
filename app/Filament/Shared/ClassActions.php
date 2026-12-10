<?php

namespace App\Filament\Shared;

use App\Models\AcademicPeriod;
use App\Models\Enrolment;
use App\Models\SchoolClass;
use App\Models\YearDecision;
use App\Services\Documents\PdfDocuments;
use App\Services\Grading\GradeBook;
use Filament\Actions\Action;
use Filament\Forms\Components\Select;
use Filament\Notifications\Notification;
use Filament\Support\Icons\Heroicon;

/** Report cards and year-end decisions for a whole class. */
class ClassActions
{
    public static function reportCards(): Action
    {
        return Action::make('reportCards')
            ->label('Bulletins')
            ->icon(Heroicon::OutlinedDocumentArrowDown)
            ->modalHeading(fn (SchoolClass $record) => "Bulletins — {$record->name}")
            ->modalSubmitActionLabel('Télécharger (PDF)')
            ->authorize(fn () => auth()->user()->can('viewAny', \App\Models\Assessment::class))
            ->schema(fn (SchoolClass $record) => [
                Select::make('period')->label('Période')->required()
                    ->options(AcademicPeriod::where('academic_year_id', $record->academic_year_id)->orderBy('position')->pluck('name', 'id'))
                    ->default(Options::currentPeriodId()),
            ])
            ->action(function (SchoolClass $record, array $data) {
                $period = AcademicPeriod::findOrFail($data['period']);
                $pdf = app(PdfDocuments::class);

                return $pdf->download($pdf->reportCards($record, $period), "bulletins-{$record->name}-{$period->name}.pdf");
            });
    }

    public static function decisions(): Action
    {
        return Action::make('decisions')
            ->label('Décisions de fin d’année')
            ->icon(Heroicon::OutlinedScale)
            ->requiresConfirmation()
            ->modalDescription('Calcule la moyenne annuelle et le rang de chaque élève et propose une décision (admis à 10/20). Les décisions déjà modifiées à la main sont conservées.')
            ->authorize(fn () => auth()->user()->can('create', \App\Models\Assessment::class))
            ->action(function (SchoolClass $record): void {
                $grades = app(GradeBook::class);
                $record->loadMissing('level');

                foreach ($grades->yearReport($record) as $studentId => $row) {
                    $enrolment = Enrolment::where('student_id', $studentId)->where('school_class_id', $record->id)->first();
                    $existing = YearDecision::where('enrolment_id', $enrolment->id)->first();

                    YearDecision::updateOrCreate(['enrolment_id' => $enrolment->id], [
                        'annual_average' => $row['average'],
                        'rank' => $row['rank'],
                        'decision' => $existing && $existing->decided_by ? $existing->decision : $grades->suggestDecision($row['average'], $record->level),
                    ]);
                }

                Notification::make()->title('Décisions proposées')->body('À valider dans « Décisions de fin d’année ».')->success()->send();
            });
    }
}
