<?php

namespace App\Filament\Widgets;

use App\Models\Invoice;
use App\Models\Payment;
use Filament\Facades\Filament;
use Filament\Widgets\StatsOverviewWidget;
use Filament\Widgets\StatsOverviewWidget\Stat;

/** Collections of the current school year. */
class FinanceOverview extends StatsOverviewWidget
{
    protected static ?int $sort = 2;

    public static function canView(): bool
    {
        return auth()->user()?->can('viewAny', Invoice::class) ?? false;
    }

    protected function getStats(): array
    {
        $tenant = Filament::getTenant();
        $year = $tenant?->currentAcademicYear();
        $money = fn ($v) => $tenant->country->formatMoney((float) $v);

        $invoices = Invoice::query()->when($year, fn ($query) => $query->whereHas('enrolment', fn ($e) => $e->where('academic_year_id', $year->id)))->with('lines')->get();
        $total = $invoices->sum('total');
        $paid = $invoices->sum('paid');
        $overdue = $invoices->sum(fn (Invoice $i) => $i->overdueAt());
        $late = $invoices->filter(fn (Invoice $i) => $i->overdueAt() > 0)->count();
        $week = Payment::where('paid_on', '>=', today()->subDays(6))->sum('amount');

        return [
            Stat::make('Recouvrement', $total > 0 ? round($paid / $total * 100).' %' : '—')
                ->description($money($paid).' sur '.$money($total)),
            Stat::make('Impayés échus', $money($overdue))
                ->description($late ? "{$late} famille(s) en retard" : 'Aucun retard')
                ->color($late ? 'danger' : 'success'),
            Stat::make('Encaissé sur 7 jours', $money($week)),
        ];
    }
}
