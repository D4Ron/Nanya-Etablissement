<?php

namespace App\Filament\Resources\Invoices\RelationManagers;

use App\Models\Payment;
use App\Services\Documents\PdfDocuments;
use Filament\Actions\Action;
use Filament\Facades\Filament;
use Filament\Resources\RelationManagers\RelationManager;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Table;

class PaymentsRelationManager extends RelationManager
{
    protected static string $relationship = 'payments';
    protected static ?string $title = 'Paiements';
    protected static ?string $modelLabel = 'paiement';

    public function isReadOnly(): bool { return true; }

    public function table(Table $table): Table
    {
        return $table
            ->modifyQueryUsing(fn ($query) => $query->with('receiver'))
            ->columns([
                TextColumn::make('paid_on')->label('Date')->date('d/m/Y'),
                TextColumn::make('receipt_number')->label('Reçu')->fontFamily('mono'),
                TextColumn::make('amount')->label('Montant')->alignEnd()->formatStateUsing(fn ($state) => Filament::getTenant()->country->formatMoney((float) $state)),
                TextColumn::make('method')->label('Mode'),
                TextColumn::make('reference')->label('Référence')->placeholder('—'),
                TextColumn::make('payer_name')->label('Versé par')->placeholder('—'),
                TextColumn::make('receiver.name')->label('Reçu par')->placeholder('—'),
            ])
            ->recordActions([
                Action::make('receipt')->label('Reçu PDF')->icon(Heroicon::OutlinedPrinter)
                    ->action(fn (Payment $record, PdfDocuments $pdf) => $pdf->download($pdf->receipt($record), "recu-{$record->receipt_number}.pdf")),
            ]);
    }
}
