<?php

namespace App\Filament\Resources\Students\Pages;

use App\Filament\Resources\Students\StudentResource;
use App\Models\Student;
use Filament\Actions\Action;
use Filament\Actions\CreateAction;
use Filament\Resources\Pages\ListRecords;
use Filament\Support\Icons\Heroicon;
use Symfony\Component\HttpFoundation\StreamedResponse;

class ListStudents extends ListRecords
{
    protected static string $resource = StudentResource::class;

    protected function getHeaderActions(): array
    {
        return [
            Action::make('export')->label('Exporter (CSV)')->icon(Heroicon::OutlinedArrowDownTray)->color('gray')
                ->action(fn () => $this->exportCsv()),
            CreateAction::make(),
        ];
    }

    /** Exports what the table currently shows (filters and search applied). */
    private function exportCsv(): StreamedResponse
    {
        $students = $this->getFilteredTableQuery()->with(['currentEnrolment.schoolClass', 'guardians'])->get();

        return response()->streamDownload(function () use ($students) {
            $out = fopen('php://output', 'w');
            fwrite($out, "\xEF\xBB\xBF");
            fputcsv($out, ['Matricule', 'Nom', 'Prénom', 'Sexe', 'Né(e) le', 'Classe', 'Statut', 'Responsable', 'Téléphone'], ';');
            foreach ($students as $s) {
                /** @var Student $s */
                $g = $s->guardians->first();
                fputcsv($out, [
                    $s->matricule, $s->last_name, $s->first_name, $s->gender?->value, $s->birth_date?->format('d/m/Y'),
                    $s->currentEnrolment?->schoolClass?->name, $s->status?->getLabel(), $g?->full_name, $g?->phone,
                ], ';');
            }
            fclose($out);
        }, 'eleves-'.now()->format('Y-m-d').'.csv', ['Content-Type' => 'text/csv; charset=UTF-8']);
    }
}
