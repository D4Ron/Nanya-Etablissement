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
            EditAction::make()->visible(fn () => $this->record->anonymized_at === null),
            \Filament\Actions\ActionGroup::make([
                Action::make('exportData')->label('Exporter ses données (droit d’accès)')->icon(Heroicon::OutlinedArrowDownTray)
                    ->authorize('update')
                    ->action(function (\App\Services\Privacy\StudentData $data) {
                        $json = json_encode($data->export($this->record), JSON_PRETTY_PRINT | JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);

                        return response()->streamDownload(fn () => print($json), "donnees-{$this->record->matricule}.json", ['Content-Type' => 'application/json']);
                    }),
                Action::make('anonymize')->label('Anonymiser le dossier')->icon(Heroicon::OutlinedEyeSlash)->color('danger')
                    ->visible(fn () => auth()->user()->is_super_admin || auth()->user()->hasRole(\App\Support\Permissions\Access::DIRECTOR))
                    ->disabled(fn () => ! app(\App\Services\Privacy\StudentData::class)->canAnonymize($this->record))
                    ->tooltip(fn () => app(\App\Services\Privacy\StudentData::class)->canAnonymize($this->record) ? null : 'Possible seulement pour un élève parti ou diplômé.')
                    ->requiresConfirmation()
                    ->modalHeading('Anonymiser ce dossier ?')
                    ->modalDescription('Le nom, la date de naissance, les contacts, les informations de santé et les personnes autorisées sont effacés, ainsi que les responsables qui n’ont plus d’enfant à l’école. Les notes et les paiements restent, sans le nom. C’est définitif.')
                    ->modalSubmitActionLabel('Anonymiser définitivement')
                    ->action(function (\App\Services\Privacy\StudentData $data): void {
                        $data->anonymize($this->record);
                        $this->record->refresh();
                        \Filament\Notifications\Notification::make()->success()->title('Dossier anonymisé')->send();
                    }),
            ])->label('Données personnelles')->icon(Heroicon::OutlinedShieldCheck)->color('gray')->button(),
        ];
    }
}
