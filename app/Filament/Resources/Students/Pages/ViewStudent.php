<?php

namespace App\Filament\Resources\Students\Pages;

use App\Filament\Resources\Students\StudentResource;
use App\Filament\Shared\Options;
use App\Models\AcademicPeriod;
use App\Services\Documents\PdfDocuments;
use Filament\Actions\Action;
use Filament\Actions\EditAction;
use Filament\Forms\Components\Select;
use Filament\Resources\Pages\ViewRecord;
use Filament\Support\Icons\Heroicon;

class ViewStudent extends ViewRecord
{
    protected static string $resource = StudentResource::class;

    protected function getHeaderActions(): array
    {
        return [
            Action::make('reportCard')->label('Bulletin')->icon(Heroicon::OutlinedDocumentText)->color('gray')
                ->visible(fn () => $this->record->currentEnrolment !== null && auth()->user()->can('viewAny', \App\Models\Assessment::class))
                ->schema([Select::make('period')->label('Période')->options(fn () => Options::currentPeriods())->default(fn () => Options::currentPeriodId())->required()])
                ->modalSubmitActionLabel('Télécharger (PDF)')
                ->action(function (array $data, PdfDocuments $pdf) {
                    $period = AcademicPeriod::findOrFail($data['period']);
                    $class = $this->record->currentEnrolment->schoolClass;

                    return $pdf->download($pdf->reportCards($class, $period, $this->record), "bulletin-{$this->record->matricule}-{$period->name}.pdf");
                }),
            Action::make('certificate')->label('Attestation de scolarité')->icon(Heroicon::OutlinedDocumentCheck)->color('gray')
                ->visible(fn () => $this->record->currentEnrolment !== null)
                ->action(fn (PdfDocuments $pdf) => $pdf->download($pdf->certificate($this->record), "attestation-{$this->record->matricule}.pdf")),
            \App\Filament\Shared\PortalAccessAction::make('élève'),
            EditAction::make(),
        ];
    }
}
