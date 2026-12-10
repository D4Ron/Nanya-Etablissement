<?php

namespace App\Filament\Shared;

use App\Enums\PaymentMethod;
use App\Models\Invoice;
use App\Services\Billing\BillingService;
use Filament\Actions\Action;
use Filament\Forms\Components\DatePicker;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\TextInput;
use Filament\Notifications\Notification;
use Filament\Schemas\Components\Utilities\Get;
use Filament\Support\Icons\Heroicon;

/** "Encaisser": records a payment against an invoice and sends the receipt SMS. */
class PaymentAction
{
    /** Filament gives either the enum or its value, depending on the moment. */
    private static function method(PaymentMethod|string|null $value): ?PaymentMethod
    {
        return $value instanceof PaymentMethod ? $value : PaymentMethod::tryFrom((string) $value);
    }

    public static function make(?\Closure $resolveInvoice = null): Action
    {
        $invoice = fn ($record) => $resolveInvoice ? $resolveInvoice($record) : $record;

        return Action::make('pay')
            ->label('Encaisser')
            ->icon(Heroicon::OutlinedBanknotes)
            ->color('success')
            ->visible(fn ($record) => $invoice($record)->balance > 0)
            ->authorize(fn () => auth()->user()->can('create', \App\Models\Payment::class))
            ->modalHeading(fn ($record) => 'Encaisser — '.$invoice($record)->student->full_name)
            ->modalDescription(fn ($record) => 'Reste à payer : '.$invoice($record)->establishment->country->formatMoney($invoice($record)->balance))
            ->fillForm(fn ($record) => ['amount' => $invoice($record)->balance, 'method' => PaymentMethod::Cash->value, 'paid_on' => today()->toDateString()])
            ->schema([
                TextInput::make('amount')->label('Montant')->numeric()->minValue(1)->maxValue(fn ($record) => $invoice($record)->balance)->required(),
                Select::make('method')->label('Mode')->options(PaymentMethod::class)->required()->live(),
                TextInput::make('reference')->label(fn (Get $get) => self::method($get('method')) === PaymentMethod::MobileMoney ? 'ID de transaction' : 'Référence')
                    ->required(fn (Get $get) => ! in_array(self::method($get('method')), [null, PaymentMethod::Cash], true)),
                TextInput::make('payer_name')->label('Versé par'),
                DatePicker::make('paid_on')->label('Date')->maxDate(today())->required(),
            ])
            ->action(function ($record, array $data, BillingService $billing) use ($invoice): void {
                /** @var Invoice $target */
                $target = $invoice($record);
                $payment = $billing->recordPayment($target, (float) $data['amount'], self::method($data['method']), $data['reference'] ?? null, $data['payer_name'] ?? null, $data['paid_on']);

                Notification::make()->title('Paiement enregistré')->body("Reçu {$payment->receipt_number}. La famille est prévenue par SMS.")->success()->send();
            });
    }
}
