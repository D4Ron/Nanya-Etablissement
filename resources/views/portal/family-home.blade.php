@php($fmt = fn ($v) => $v === null ? '—' : number_format($v, 2, ',', ''))
@php($you = $audience === 'student')
<x-filament-panels::page>
    @if ($children->isEmpty())
        <x-filament::section>Aucun dossier n’est encore relié à ce compte. Contactez le secrétariat de l’établissement.</x-filament::section>
    @else
        @if ($children->count() > 1)
            <nav class="ny-kids">
                @foreach ($children as $kid)
                    <button type="button" wire:click="selectChild({{ $kid->id }})" @class(['ny-kid', 'is-on' => $data['student']->id === $kid->id])>
                        <span class="ny-kid-initial">{{ mb_substr($kid->first_name, 0, 1) }}</span>
                        <span><b>{{ $kid->first_name }}</b><small>{{ $kid->currentEnrolment?->schoolClass?->name ?? '—' }}</small></span>
                    </button>
                @endforeach
            </nav>
        @endif

        @php($d = $data)
        <header class="ny-who">
            <div>
                <h2>{{ $d['student']->full_name }}</h2>
                <p>{{ $d['class']?->name ?? 'Pas de classe cette année' }} · {{ $d['student']->establishment->name }} · matricule {{ $d['student']->matricule }}</p>
            </div>
            <svg class="ny-chalk" viewBox="0 0 220 20" preserveAspectRatio="none" aria-hidden="true"><path d="M3 14 C 50 4, 110 18, 160 8 S 210 10, 217 6" /></svg>
        </header>

        <div class="ny-facts">
            @unless ($d['isPreschool'])
                <div class="ny-fact">
                    <small>Moyenne {{ $d['period']?->name ? '— '.$d['period']->name : '' }}</small>
                    <b>{{ $fmt($d['average']) }}<i>/20</i></b>
                    <span>@if ($d['rank']){{ \App\Services\Grading\GradeBook::ordinal($d['rank']) }} sur {{ $d['size'] }} · @endif classe {{ $fmt($d['classMean']) }}</span>
                </div>
            @endunless
            <div class="ny-fact">
                <small>Absences cette année</small>
                <b>{{ $d['absences'] }}</b>
                <span>{{ $d['unjustified'] ? $d['unjustified'].' non justifiée(s)' : 'toutes justifiées' }} · {{ $d['lates'] }} retard(s)</span>
            </div>
            @if (! $you && $d['invoice'])
                <div @class(['ny-fact', 'is-alert' => $d['overdue'] > 0])>
                    <small>Reste à payer</small>
                    <b>{{ ($d['money'])($d['invoice']->balance) }}</b>
                    <span>
                        @if ($d['overdue'] > 0) dont {{ ($d['money'])($d['overdue']) }} en retard
                        @elseif ($d['nextDue']) prochaine échéance le {{ $d['nextDue']->due_on->format('d/m/Y') }}
                        @else à jour @endif
                    </span>
                </div>
            @endif
            @if ($you)
                <div class="ny-fact">
                    <small>Devoirs à venir</small>
                    <b>{{ $d['homework']->count() }}</b>
                    <span>{{ $d['homework']->first()?->homework_due_on?->locale('fr')->isoFormat('[prochain :] dddd D MMM') ?? 'rien de prévu' }}</span>
                </div>
            @endif
        </div>

        <div class="ny-cols">
            <x-filament::section :heading="$you ? 'Ton programme du jour' : 'Aujourd’hui'">
                @forelse ($d['today'] as $slot)
                    <div class="ny-lesson" style="--hue: {{ crc32($slot->assignment->subject->name) % 360 }}">
                        <span class="ny-lesson-time">{{ $slot->hours }}</span>
                        <b>{{ $slot->assignment->subject->name }}</b>
                        <span>{{ $slot->assignment->teacher?->name }}@if ($slot->room) · {{ $slot->room->name }}@endif</span>
                    </div>
                @empty
                    <p class="ny-muted">Pas de cours aujourd’hui.</p>
                @endforelse
            </x-filament::section>

            <x-filament::section :heading="$you ? 'Tes devoirs' : 'Travail à faire'">
                @forelse ($d['homework'] as $log)
                    <div class="ny-row">
                        <span><b>{{ $log->assignment->subject->name }}</b><br>{{ $log->homework }}</span>
                        <span class="ny-pill">{{ $log->homework_due_on->locale('fr')->isoFormat('ddd D MMM') }}</span>
                    </div>
                @empty
                    <p class="ny-muted">Aucun devoir noté pour les jours à venir.</p>
                @endforelse
            </x-filament::section>
        </div>

        @if ($d['isPreschool'])
            <x-filament::section heading="Ce que {{ $d['student']->first_name }} apprend">
                @forelse ($d['skills'] as $skill)
                    <div class="ny-row">
                        <span><b>{{ $skill->skill }}</b><br><small>{{ $skill->domain->getLabel() }} · {{ $skill->period->name }}</small>@if ($skill->comment)<br><em>{{ $skill->comment }}</em>@endif</span>
                        <x-filament::badge :color="$skill->level->getColor()">{{ $skill->level->getLabel() }}</x-filament::badge>
                    </div>
                @empty
                    <p class="ny-muted">Les premières observations de l’enseignante arriveront bientôt.</p>
                @endforelse
            </x-filament::section>
        @else
            <x-filament::section :heading="($you ? 'Tes moyennes' : 'Moyennes par matière').($d['period'] ? ' — '.$d['period']->name : '')">
                <div class="ny-bars">
                    @foreach ($d['subjects'] as $s)
                        <div class="ny-bar">
                            <span class="ny-bar-name">{{ $s['name'] }} <small>coef. {{ rtrim(rtrim(number_format($s['coefficient'], 1, ',', ''), '0'), ',') }}</small></span>
                            <span class="ny-bar-track">
                                @if ($s['average'] !== null)<i style="width: {{ min(100, $s['average'] * 5) }}%" @class(['is-low' => $s['average'] < 10])></i>@endif
                                @if ($s['mean'] !== null)<em style="left: {{ min(100, $s['mean'] * 5) }}%" title="Moyenne de la classe"></em>@endif
                            </span>
                            <b>{{ $fmt($s['average']) }}</b>
                        </div>
                    @endforeach
                </div>
                <p class="ny-muted ny-legend"><em></em> trait = moyenne de la classe. Seules les notes publiées par les enseignants apparaissent.</p>
            </x-filament::section>

            @if ($d['latestGrades']->isNotEmpty())
                <x-filament::section :heading="$you ? 'Tes dernières notes' : 'Dernières notes'">
                    @foreach ($d['latestGrades'] as $g)
                        <div class="ny-row">
                            <span><b>{{ $g->assessment->assignment->subject->name }}</b> — {{ $g->assessment->title }}<br><small>{{ $g->assessment->held_on->format('d/m/Y') }}</small></span>
                            <span class="ny-pill">{{ $g->is_absent ? 'Absent(e)' : rtrim(rtrim(number_format($g->score, 2, ',', ''), '0'), ',').' / '.$g->assessment->max_score }}</span>
                        </div>
                    @endforeach
                </x-filament::section>
            @endif
        @endif

        <div class="ny-cols">
            <x-filament::section heading="Absences et retards récents">
                @forelse ($d['attendance'] as $a)
                    <div class="ny-row">
                        <span>{{ $a->date->locale('fr')->isoFormat('dddd D MMMM') }}@if ($a->reason)<br><small>{{ $a->reason }}</small>@endif</span>
                        <x-filament::badge :color="$a->status->getColor()">{{ $a->status->getLabel() }}{{ $a->minutes_late ? ' · '.$a->minutes_late.' min' : '' }}</x-filament::badge>
                    </div>
                @empty
                    <p class="ny-muted">Aucune absence. Bravo !</p>
                @endforelse
            </x-filament::section>

            @if (! $you && $d['invoice'])
                <x-filament::section heading="Paiements">
                    @foreach ($d['invoice']->lines as $line)
                        <div class="ny-row"><span>{{ $line->label }}<br><small>{{ $line->due_on ? 'échéance '.$line->due_on->format('d/m/Y') : '' }}</small></span><span>{{ ($d['money'])($line->amount) }}</span></div>
                    @endforeach
                    @foreach ($d['invoice']->payments as $p)
                        <div class="ny-row is-paid">
                            <span>Versé le {{ $p->paid_on->format('d/m/Y') }} · {{ $p->method->getLabel() }}<br><small>{{ $p->receipt_number }}</small></span>
                            <span>{{ ($d['money'])($p->amount) }} <button type="button" class="ny-link" wire:click="downloadReceipt({{ $p->id }})">reçu</button></span>
                        </div>
                    @endforeach
                </x-filament::section>
            @else
                <x-filament::section heading="Derniers cours">
                    @forelse ($d['lessons'] as $log)
                        <div class="ny-row"><span><b>{{ $log->assignment->subject->name }}</b> — {{ $log->title }}</span><small>{{ $log->taught_on->format('d/m') }}</small></div>
                    @empty
                        <p class="ny-muted">Rien pour l’instant.</p>
                    @endforelse
                </x-filament::section>
            @endif
        </div>

        <x-filament::section :heading="$you ? 'Ton emploi du temps' : 'Emploi du temps de la classe'" collapsible :collapsed="! $you">
            <x-week-grid :items="$d['slots']" show="teacher" compact />
        </x-filament::section>
    @endif
</x-filament-panels::page>
