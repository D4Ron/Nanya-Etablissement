<?php

namespace App\Filament\Resources\Invoices\Pages;

use App\Enums\EnrolmentStatus;
use App\Filament\Resources\Invoices\InvoiceResource;
use App\Models\Enrolment;
use App\Services\Billing\BillingService;
use Filament\Actions\Action;
use Filament\Notifications\Notification;
use Filament\Resources\Pages\ListRecords;
use Filament\Support\Icons\Heroicon;

class ListInvoices extends ListRecords
{
    protected static string $resource = InvoiceResource::class;

    protected function getHeaderActions(): array
    {
        return [
            Action::make('generate')->label('Générer les factures')->icon(Heroicon::OutlinedDocumentPlus)
                ->authorize(fn () => auth()->user()->can('create', \App\Models\Invoice::class))
                ->requiresConfirmation()
                ->modalDescription('Crée une facture, d’après la grille des frais, pour chaque élève inscrit cette année qui n’en a pas encore.')
                ->action(function (BillingService $billing): void {
                    $missing = Enrolment::query()->where('status', EnrolmentStatus::Active)
                        ->whereHas('academicYear', fn ($query) => $query->where('is_current', true))
                        ->doesntHave('invoice')->with('schoolClass', 'establishment')->get();

                    $missing->each(fn (Enrolment $e) => $billing->invoiceFor($e));

                    Notification::make()->title($missing->count().' facture(s) créée(s)')->success()->send();
                }),
        ];
    }
}
