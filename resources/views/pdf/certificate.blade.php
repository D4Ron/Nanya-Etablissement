@extends('pdf.layout')
@section('content')
@include('pdf.partials.head', ['title' => 'Attestation de scolarité', 'right' => 'N° '.$number])
@php($enrolment = $student->currentEnrolment)
<div style="margin-top:40px;font-size:13px;line-height:1.9">
    <p>Je soussigné(e), chef d’établissement de <b>{{ $establishment->name }}</b>, atteste que :</p>
    <p style="font-size:16px;margin:18px 0"><b>{{ $student->full_name }}</b></p>
    <p>
        {{ $student->gender?->value === 'F' ? 'née' : 'né' }} le {{ $student->birth_date?->format('d/m/Y') ?? '—' }}{{ $student->birth_place ? ' à '.$student->birth_place : '' }},
        matricule {{ $student->matricule }},
        @if ($enrolment)
            est régulièrement {{ $student->gender?->value === 'F' ? 'inscrite' : 'inscrit' }} en classe de <b>{{ $enrolment->schoolClass->name }}</b>
            pour l’année scolaire {{ $enrolment->academicYear->name }}.
        @else
            n’est pas inscrit(e) pour l’année en cours.
        @endif
    </p>
    <p>En foi de quoi la présente attestation lui est délivrée pour servir et valoir ce que de droit.</p>
</div>
<table class="sign" style="margin-top:50px"><tr>
    <td>Fait à {{ $establishment->city }}, le {{ now()->format('d/m/Y') }}</td>
    <td><span class="muted">Le chef d’établissement</span></td>
</tr></table>
@endsection
