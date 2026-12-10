@extends('pdf.layout')
@php($money = fn ($v) => $establishment->country->formatMoney($v))
@section('content')
@include('pdf.partials.head', ['title' => 'Reçu de paiement', 'right' => $payment->receipt_number])
<table style="width:100%;margin-bottom:12px"><tr>
    <td><span class="muted">Élève</span><br><b style="font-size:13px">{{ $invoice->student->full_name }}</b><br>{{ $invoice->student->matricule }} · {{ $invoice->enrolment->schoolClass->name }}</td>
    <td><span class="muted">Facture</span><br><b>{{ $invoice->number }}</b></td>
    <td><span class="muted">Date</span><br><b>{{ $payment->paid_on->format('d/m/Y') }}</b></td>
</tr></table>
<table class="grid">
    <tr><th>Montant reçu</th><td class="num"><b style="font-size:14px">{{ $money($payment->amount) }}</b></td></tr>
    <tr><th>Mode de paiement</th><td>{{ $payment->method->getLabel() }}{{ $payment->reference ? ' — réf. '.$payment->reference : '' }}</td></tr>
    <tr><th>Versé par</th><td>{{ $payment->payer_name ?: '—' }}</td></tr>
    <tr><th>Total de la facture</th><td class="num">{{ $money($invoice->total) }}</td></tr>
    <tr><th>Total payé à ce jour</th><td class="num">{{ $money($invoice->paid) }}</td></tr>
    <tr><th>Reste à payer</th><td class="num"><b>{{ $money($invoice->balance) }}</b></td></tr>
</table>
<table class="sign"><tr>
    <td><span class="muted">Reçu par</span><br>{{ $payment->receiver?->name ?? 'Caisse' }}</td>
    <td><span class="muted">Cachet et signature</span></td>
</tr></table>
@endsection
