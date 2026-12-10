<?php

namespace App\Filament\Resources\BankStatementLines\Pages;

use App\Filament\Resources\BankStatementLines\BankStatementLineResource;
use App\Models\BankSlip;
use App\Models\BankStatementLine;
use App\Services\Billing\BankReconciliation;
use Filament\Actions\Action;
use Filament\Forms\Components\FileUpload;
use Filament\Forms\Components\TextInput;
use Filament\Notifications\Notification;
use Filament\Resources\Pages\ListRecords;
use Filament\Support\Icons\Heroicon;
use Illuminate\Validation\ValidationException;

class ListBankStatementLines extends ListRecords
{
    protected static string $resource = BankStatementLineResource::class;

    protected function getHeaderActions(): array
    {
        return [
            Action::make('import')->label('Importer un relevé')->icon(Heroicon::OutlinedArrowUpTray)
                ->authorize(fn () => auth()->user()->can('create', BankStatementLine::class))
                ->modalDescription('Fichier CSV de la banque, avec au moins les colonnes « date », « référence » et « montant ». Réimporter le même fichier ne crée pas de doublon.')
                ->modalSubmitActionLabel('Importer et rapprocher')
                ->schema([
                    TextInput::make('bank')->label('Banque')->required()
                        ->datalist(fn () => BankSlip::distinct()->pluck('bank')->merge(BankStatementLine::distinct()->pluck('bank'))->unique()->values()->all()),
                    FileUpload::make('file')->label('Relevé (CSV)')->required()->storeFiles(false)->maxSize(5120)
                        ->acceptedFileTypes(['text/csv', 'text/plain', 'application/csv', 'application/vnd.ms-excel']),
                ])
                ->action(function (array $data, BankReconciliation $bank): void {
                    try {
                        $import = $bank->import($data['bank'], $data['file']->get());
                    } catch (ValidationException $e) {
                        Notification::make()->title($e->getMessage())->danger()->persistent()->send();

                        return;
                    }
                    $match = $bank->match();

                    Notification::make()->title("{$import['added']} versement(s) importé(s), {$match['confirmed']} bordereau(x) confirmé(s)")
                        ->body(collect([
                            $match['flagged'] ? "{$match['flagged']} bordereau(x) à examiner." : null,
                            $import['errors'] ? implode(', ', array_slice($import['errors'], 0, 5)).'.' : null,
                        ])->filter()->implode(' '))
                        ->status($match['flagged'] || $import['errors'] ? 'warning' : 'success')->persistent()->send();
                }),
        ];
    }
}
