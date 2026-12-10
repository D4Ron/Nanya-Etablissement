<?php

namespace App\Services\Billing;

use App\Enums\PaymentMethod;
use App\Models\Enrolment;
use App\Models\FeeItem;
use App\Models\Invoice;
use App\Models\Payment;
use App\Notifications\PaymentReceived;
use App\Services\DocumentNumber;
use App\Services\Messaging\GuardianNotifier;
use Illuminate\Support\Facades\DB;
use Illuminate\Validation\ValidationException;

/** Module E: invoices from the fee schedule, payments, balances and receipts. */
class BillingService
{
    public function __construct(private DocumentNumber $numbers, private GuardianNotifier $notifier) {}

    /** One invoice per enrolment, built from the mandatory fees of its year and level. */
    public function invoiceFor(Enrolment $enrolment): Invoice
    {
        if ($existing = $enrolment->invoice) {
            return $existing;
        }

        $enrolment->loadMissing('schoolClass', 'establishment');

        $fees = FeeItem::query()
            ->where('academic_year_id', $enrolment->academic_year_id)
            ->where('is_mandatory', true)
            ->where(fn ($query) => $query->whereNull('level_id')->orWhere('level_id', $enrolment->schoolClass->level_id))
            ->where(fn ($query) => $query->whereNull('programme_id')->orWhere('programme_id', $enrolment->schoolClass->programme_id))
            ->orderBy('due_on')
            ->get();

        return DB::transaction(function () use ($enrolment, $fees): Invoice {
            $invoice = Invoice::create([
                'enrolment_id' => $enrolment->id,
                'student_id' => $enrolment->student_id,
                'number' => $this->numbers->next($enrolment->establishment, 'invoice', 'FAC'),
                'issued_on' => now(),
                'total' => $fees->sum('amount'),
            ]);

            foreach ($fees as $fee) {
                $invoice->lines()->create(['fee_item_id' => $fee->id, 'label' => $fee->name, 'amount' => $fee->amount, 'due_on' => $fee->due_on]);
            }

            return $invoice;
        });
    }

    public function recordPayment(Invoice $invoice, float $amount, PaymentMethod $method, ?string $reference = null, ?string $payer = null, $paidOn = null): Payment
    {
        $amount = round($amount, 2);

        if ($amount <= 0) {
            throw ValidationException::withMessages(['amount' => 'Le montant doit être positif.']);
        }

        if ($amount > $invoice->balance + 0.001) {
            throw ValidationException::withMessages(['amount' => 'Le montant dépasse le reste à payer ('.$this->format($invoice, $invoice->balance).').']);
        }

        $payment = DB::transaction(function () use ($invoice, $amount, $method, $reference, $payer, $paidOn): Payment {
            $payment = $invoice->payments()->create([
                'receipt_number' => $this->numbers->next($invoice->establishment, 'receipt', 'REC'),
                'amount' => $amount,
                'paid_on' => $paidOn ?? now(),
                'method' => $method,
                'reference' => $reference,
                'payer_name' => $payer,
                'received_by' => auth()->id(),
            ]);

            $invoice->update(['paid' => (float) $invoice->payments()->sum('amount')]);

            return $payment;
        });

        $this->notifier->notify($invoice->student, new PaymentReceived($payment));

        return $payment;
    }

    public function format(Invoice $invoice, float $amount): string
    {
        return $invoice->establishment->country->formatMoney($amount);
    }
}
