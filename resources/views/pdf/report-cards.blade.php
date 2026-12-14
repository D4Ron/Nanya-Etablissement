@extends('pdf.layout')
@php($fmt = fn ($v) => $v === null ? '—' : number_format($v, 2, ',', ''))
@php($pts = fn ($v) => $v === null ? '—' : rtrim(rtrim(number_format($v, 1, ',', ''), '0'), ','))
@php($percent = $establishment->report_card_style === 'percentages')
@php($showRank = (bool) ($establishment->show_rank ?? true))
@section('content')
@foreach ($rows as $row)
    @if ($establishment->ministry_line)
        <p style="text-align:center;font-size:9px;letter-spacing:.04em;margin:0 0 6px">{{ $establishment->ministry_line }}</p>
    @endif
    @include('pdf.partials.head', ['title' => 'Bulletin de notes', 'right' => $period->name, 'sub' => 'Année scolaire '.$class->academicYear->name])
    <table style="width:100%;margin-bottom:10px"><tr>
        <td><span class="muted">Élève</span><br><b style="font-size:13px">{{ $row['student']->full_name }}</b></td>
        <td><span class="muted">Matricule</span><br><b>{{ $row['student']->matricule }}</b></td>
        <td><span class="muted">Classe</span><br><b>{{ $class->name }}</b> <span class="muted">({{ $class->level->cycle->name }})</span></td>
        <td><span class="muted">Effectif</span><br><b>{{ $size }}</b></td>
    </tr></table>

    @if ($percent)
        {{-- Points out of a maximum per course (maximum = coefficient × 20), totals and percentage. --}}
        @php($totalMax = 0)
        @php($totalGot = 0)
        <table class="grid">
            <thead><tr><th>Cours</th><th class="num">Maximum</th><th class="num">Points obtenus</th><th class="num">%</th><th class="num">% classe</th><th>Appréciation</th></tr></thead>
            <tbody>
            @foreach ($report['subjects'] as $id => $subject)
                @php($avg = $row['subjects'][$id])
                @php($max = $subject['coefficient'] * 20)
                @php($got = $avg === null ? null : $avg * $subject['coefficient'])
                @if ($got !== null) @php($totalMax += $max) @php($totalGot += $got) @endif
                <tr>
                    <td>{{ $subject['assignment']->subject->name }}<br><span class="muted">{{ $subject['assignment']->teacher?->name }}</span></td>
                    <td class="num">{{ $pts($max) }}</td>
                    <td class="num"><b>{{ $pts($got) }}</b></td>
                    <td class="num">{{ $avg === null ? '—' : $pts($avg * 5) }}</td>
                    <td class="num">{{ $subject['mean'] === null ? '—' : $pts($subject['mean'] * 5) }}</td>
                    <td>{{ match (true) { $avg === null => '', $avg >= 16 => 'Très bien', $avg >= 14 => 'Bien', $avg >= 12 => 'Assez bien', $avg >= 10 => 'Satisfaisant', default => 'Insuffisant' } }}</td>
                </tr>
            @endforeach
            <tr><td><b>Total</b></td><td class="num"><b>{{ $pts($totalMax) }}</b></td><td class="num"><b>{{ $pts($totalGot) }}</b></td><td colspan="3"></td></tr>
            </tbody>
        </table>
        <table style="width:100%;margin-top:10px"><tr>
            <td class="box" style="width:33%"><span class="muted">Pourcentage</span><br><span class="big">{{ $totalMax > 0 ? $pts($totalGot / $totalMax * 100) : '—' }}</span> %</td>
            <td style="width:2%"></td>
            @if ($showRank)
                <td class="box" style="width:31%"><span class="muted">Place</span><br><span class="big">{{ \App\Services\Grading\GradeBook::ordinal($row['rank']) }}</span> / {{ $size }}</td>
                <td style="width:2%"></td>
            @endif
            <td class="box"><span class="muted">Pourcentage de la classe</span><br><span class="big">{{ $report['class_mean'] === null ? '—' : $pts($report['class_mean'] * 5) }}</span> %</td>
        </tr></table>
    @else
        <table class="grid">
            <thead><tr><th>Matière</th><th class="num">Coef.</th><th class="num">Moyenne /20</th><th class="num">Moy. × coef.</th><th class="num">Moy. classe</th><th class="num">Min</th><th class="num">Max</th><th>Appréciation</th></tr></thead>
            <tbody>
            @foreach ($report['subjects'] as $id => $subject)
                @php($avg = $row['subjects'][$id])
                <tr>
                    <td>{{ $subject['assignment']->subject->name }}<br><span class="muted">{{ $subject['assignment']->teacher?->name }}</span></td>
                    <td class="num">{{ $pts($subject['coefficient']) }}</td>
                    <td class="num"><b>{{ $fmt($avg) }}</b></td>
                    <td class="num">{{ $avg === null ? '—' : $fmt($avg * $subject['coefficient']) }}</td>
                    <td class="num">{{ $fmt($subject['mean']) }}</td>
                    <td class="num">{{ $fmt($subject['min']) }}</td>
                    <td class="num">{{ $fmt($subject['max']) }}</td>
                    <td>{{ match (true) { $avg === null => '', $avg >= 16 => 'Très bien', $avg >= 14 => 'Bien', $avg >= 12 => 'Assez bien', $avg >= 10 => 'Passable', default => 'Insuffisant' } }}</td>
                </tr>
            @endforeach
            </tbody>
        </table>
        <table style="width:100%;margin-top:10px"><tr>
            <td class="box" style="width:33%"><span class="muted">Moyenne générale</span><br><span class="big">{{ $fmt($row['average']) }}</span> /20</td>
            <td style="width:2%"></td>
            @if ($showRank)
                <td class="box" style="width:31%"><span class="muted">Rang</span><br><span class="big">{{ \App\Services\Grading\GradeBook::ordinal($row['rank']) }}</span> / {{ $size }}</td>
                <td style="width:2%"></td>
            @endif
            <td class="box"><span class="muted">Moyenne de la classe</span><br><span class="big">{{ $fmt($report['class_mean']) }}</span></td>
        </tr></table>
    @endif
    <table class="sign"><tr>
        <td><span class="muted">Appréciation du conseil de classe</span><br>{{ $row['average'] === null ? '' : ($row['average'] >= 10 ? 'Travail satisfaisant, à poursuivre.' : 'Des efforts sont nécessaires.') }}</td>
        <td><span class="muted">Le chef d’établissement</span></td>
    </tr></table>
    @if (! $loop->last)<div class="page-break"></div>@endif
@endforeach
@endsection
