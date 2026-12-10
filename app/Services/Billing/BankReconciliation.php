<?php

namespace App\Services\Billing;

use App\Enums\BankSlipStatus;
use App\Enums\PaymentMethod;
use App\Models\BankSlip;
use App\Models\BankStatementLine;
use App\Models\Invoice;
use App\Models\Payment;
use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;
use Illuminate\Validation\ValidationException;

/**
 * Checks the slips students bring against the bank's statement. A slip is only
 * a claim: it becomes a payment when the same reference and amount are found
 * on the statement, and a statement line can pay for one slip only.
 */
class BankReconciliation
{
    public function __construct(private BillingService $billing) {}

    /**
     * Reads a CSV statement (date, référence, montant, libellé; any order).
     *
     * @return array{added: int, known: int, errors: list<string>}
     */
    public function import(string $bank, string $csv): array
    {
        $csv = preg_replace('/^\xEF\xBB\xBF/', '', $csv);
        if (! mb_check_encoding($csv, 'UTF-8')) {
            $csv = mb_convert_encoding($csv, 'UTF-8', 'Windows-1252');
        }

        $rows = preg_split('/\r\n|\r|\n/', trim($csv));
        $delimiter = collect([';', "\t", ','])->sortByDesc(fn ($d) => substr_count($rows[0], $d))->first();
        $header = array_map(fn ($h) => Str::slug((string) $h, '_'), str_getcsv(array_shift($rows), $delimiter, '"', ''));
        $column = function (array $names) use ($header): ?int {
            foreach ($header as $i => $name) {
                if (in_array($name, $names, true)) {
                    return $i;
                }
            }

            return null;
        };
        $date = $column(['date', 'date_operation', 'date_valeur']);
        $reference = $column(['reference', 'ref', 'bordereau', 'n_bordereau', 'no_bordereau']);
        $amount = $column(['montant', 'credit', 'amount']);
        $label = $column(['libelle', 'description', 'motif']);

        if ($date === null || $amount === null || $reference === null) {
            throw ValidationException::withMessages(['file' => 'Le relevé doit avoir les colonnes « date », « référence » et « montant ».']);
        }

        $result = ['added' => 0, 'known' => 0, 'errors' => []];
        $seen = [];

        DB::transaction(function () use ($rows, $delimiter, $bank, $date, $reference, $amount, $label, &$result, &$seen) {
            foreach ($rows as $n => $row) {
                if (trim($row) === '') {
                    continue;
                }
                $cells = array_map('trim', str_getcsv($row, $delimiter, '"', ''));
                $money = $this->money($cells[$amount] ?? '');
                $day = $this->day($cells[$date] ?? '');

                if ($money === null || $day === null) {
                    $result['errors'][] = 'Ligne '.($n + 2).' illisible';

                    continue;
                }
                if ($money <= 0) {
                    continue; // money going out
                }

                $base = implode('|', [$bank, $day, $cells[$reference] ?? '', $money, $label === null ? '' : ($cells[$label] ?? '')]);
                $seen[$base] = ($seen[$base] ?? 0) + 1; // two identical deposits on one day are two deposits
                $line = BankStatementLine::firstOrCreate(['fingerprint' => hash('sha256', $base.'|'.$seen[$base])], [
                    'bank' => $bank, 'booked_on' => $day, 'reference' => ($cells[$reference] ?? '') ?: null,
                    'amount' => $money, 'description' => $label === null ? null : Str::limit($cells[$label] ?? '', 250, ''),
                ]);
                $result[$line->wasRecentlyCreated ? 'added' : 'known']++;
            }
        });

        return $result;
    }

    /** @return array{confirmed: int, flagged: int} */
    public function match(): array
    {
        $result = ['confirmed' => 0, 'flagged' => 0];

        foreach (BankSlip::where('status', BankSlipStatus::Pending)->get() as $slip) {
            $lines = BankStatementLine::where('bank', $slip->bank)->where('reference_key', $slip->reference_key)->get();
            $free = $lines->whereNull('payment_id');
            $line = $free->first(fn ($l) => abs($l->amount - $slip->amount) < 0.01);

            $issue = null;
            if ($line) {
                try {
                    $this->confirm($slip, $line);
                    $result['confirmed']++;

                    continue;
                } catch (ValidationException $e) {
                    $issue = $e->getMessage();
                }
            } elseif ($free->isNotEmpty()) {
                $issue = 'Montant différent sur le relevé : '.$this->billing->format($slip->invoice, $free->first()->amount);
            } elseif ($lines->isNotEmpty()) {
                $issue = 'Versement déjà utilisé pour un autre paiement';
            } elseif (BankStatementLine::where('bank', $slip->bank)->whereDate('booked_on', '>=', $slip->paid_on)->exists()) {
                $issue = 'Introuvable sur le relevé de la banque';
            }

            $slip->update(['issue' => $issue]);
            $result['flagged'] += $issue ? 1 : 0;
        }

        return $result;
    }

    private function confirm(BankSlip $slip, BankStatementLine $line): void
    {
        DB::transaction(function () use ($slip, $line) {
            $payment = $this->pay($line, $slip->invoice, $slip->payer_name);
            $slip->update(['status' => BankSlipStatus::Confirmed, 'payment_id' => $payment->id, 'issue' => null]);
        });
    }

    /** Gives a deposit nobody brought a slip for to the right student. */
    public function assign(BankStatementLine $line, Invoice $invoice): Payment
    {
        return DB::transaction(fn () => $this->pay($line, $invoice, null));
    }

    private function pay(BankStatementLine $line, Invoice $invoice, ?string $payer): Payment
    {
        $line = BankStatementLine::whereKey($line->id)->lockForUpdate()->firstOrFail();
        if ($line->payment_id) {
            throw ValidationException::withMessages(['line' => 'Ce versement est déjà affecté.']);
        }

        $payment = $this->billing->recordPayment($invoice->fresh(), $line->amount, PaymentMethod::BankTransfer, $line->reference, $payer, $line->booked_on);
        $line->update(['payment_id' => $payment->id]);

        return $payment;
    }

    private function money(string $value): ?float
    {
        $value = preg_replace('/[^\d,.\-]/u', '', $value);
        // "300.000" and "300,000" are thousands; "300 000,50" has decimals.
        $value = preg_replace('/[.,](?=\d{3}(?:\D|$))/', '', $value);
        $value = str_replace(',', '.', $value);

        return is_numeric($value) ? (float) $value : null;
    }

    private function day(string $value): ?string
    {
        foreach (['d/m/Y', 'Y-m-d', 'd-m-Y', 'd.m.Y'] as $format) {
            if (Carbon::canBeCreatedFromFormat($value, $format)) {
                return Carbon::createFromFormat($format, $value)->toDateString();
            }
        }

        return null;
    }
}
