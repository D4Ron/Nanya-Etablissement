<?php

namespace App\Filament\Pages;

use App\Enums\BankSlipStatus;
use App\Models\BankSlip;
use App\Models\BankStatementLine;
use App\Models\Invoice;
use App\Models\Payment;
use BackedEnum;
use Filament\Actions\Action;
use Filament\Facades\Filament;
use Filament\Pages\Page;
use Filament\Support\Icons\Heroicon;
use Illuminate\Support\Carbon;

/** Money received in a month, and what must be checked before signing it off. */
class CollectionsReport extends Page
{
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedChartBar;
    protected static string|\UnitEnum|null $navigationGroup = 'Finances';
    protected static ?int $navigationSort = 5;
    protected static ?string $navigationLabel = 'État mensuel';
    protected static ?string $title = 'État mensuel des encaissements';
    protected static ?string $slug = 'etat-mensuel';
    protected string $view = 'filament.pages.collections-report';

    public ?string $month = null;

    public static function canAccess(): bool
    {
        return auth()->user()?->can('viewAny', Payment::class) ?? false;
    }

    public function mount(): void
    {
        $this->month = now()->format('Y-m');
    }

    private function start(): Carbon
    {
        return preg_match('/^\d{4}-(0[1-9]|1[0-2])$/', (string) $this->month) ? Carbon::parse($this->month.'-01') : now()->startOfMonth();
    }

    private function payments()
    {
        return Payment::with(['invoice.student', 'invoice.enrolment.schoolClass', 'receiver'])
            ->whereDate('paid_on', '>=', $this->start())->whereDate('paid_on', '<=', $this->start()->endOfMonth())
            ->orderBy('paid_on')->orderBy('receipt_number')->get();
    }

    protected function getViewData(): array
    {
        $payments = $this->payments();

        return [
            'money' => fn ($v) => Filament::getTenant()->country->formatMoney((float) $v),
            'label' => ucfirst($this->start()->locale('fr')->isoFormat('MMMM YYYY')),
            'total' => $payments->sum('amount'),
            'count' => $payments->count(),
            'methods' => $payments->groupBy(fn (Payment $p) => $p->method->getLabel())->map(fn ($g) => ['count' => $g->count(), 'sum' => $g->sum('amount')]),
            'days' => $payments->groupBy(fn (Payment $p) => $p->paid_on->format('d/m/Y'))->map(fn ($g) => ['count' => $g->count(), 'sum' => $g->sum('amount')]),
            'pending' => BankSlip::where('status', BankSlipStatus::Pending)->whereDate('paid_on', '<=', $this->start()->endOfMonth())->count(),
            'flagged' => BankSlip::where('status', BankSlipStatus::Pending)->whereNotNull('issue')->whereDate('paid_on', '<=', $this->start()->endOfMonth())->count(),
            'free' => BankStatementLine::whereNull('payment_id')->whereDate('booked_on', '<=', $this->start()->endOfMonth())->count(),
            'arrears' => Invoice::with('lines')->whereColumn('paid', '<', 'total')->get()->sum(fn (Invoice $i) => $i->overdueAt()),
        ];
    }

    protected function getHeaderActions(): array
    {
        return [
            Action::make('csv')->label('Exporter (CSV)')->icon(Heroicon::OutlinedArrowDownTray)->color('gray')
                ->action(function () {
                    $payments = $this->payments();

                    return response()->streamDownload(function () use ($payments) {
                        $out = fopen('php://output', 'w');
                        fwrite($out, "\xEF\xBB\xBF");
                        fputcsv($out, ['Date', 'Reçu', 'Matricule', 'Nom', 'Classe', 'Mode', 'Référence', 'Montant', 'Reçu par'], ';', '"', '');
                        foreach ($payments as $p) {
                            fputcsv($out, array_map(self::safe(...), [
                                $p->paid_on->format('d/m/Y'), $p->receipt_number, $p->invoice->student->matricule, $p->invoice->student->full_name,
                                $p->invoice->enrolment->schoolClass->name, $p->method->getLabel(), $p->reference, $p->amount, $p->receiver?->name,
                            ]), ';', '"', '');
                        }
                        fclose($out);
                    }, 'encaissements-'.$this->start()->format('Y-m').'.csv', ['Content-Type' => 'text/csv; charset=UTF-8']);
                }),
        ];
    }

    /** A typed-in value must not run as a formula when the file is opened in Excel. */
    private static function safe(mixed $value): mixed
    {
        return is_string($value) && preg_match('/^[=+\-@\t\r]/', $value) ? "'".$value : $value;
    }
}
