<x-filament-panels::page>
    <style>
        .ny-checks { display: inline-flex; gap: .3rem; flex-wrap: wrap; }
        .ny-checks button { padding: .25rem .7rem; border-radius: 99px; border: 1px solid rgba(127,127,127,.35); font-size: .82rem; }
        .ny-checks button.is-present { background: #7fa98a; border-color: #7fa98a; color: #10201a; }
        .ny-checks button.is-late { background: #e0c07a; border-color: #e0c07a; color: #2b220c; }
        .ny-checks button.is-absent { background: #cf8f7c; border-color: #cf8f7c; color: #2b120b; }
        .ny-courses { width: 100%; border-collapse: collapse; font-size: .92rem; }
        .ny-courses th { text-align: left; font-weight: 500; opacity: .65; font-size: .82rem; }
        .ny-courses th, .ny-courses td { padding: .6rem .5rem; border-bottom: 1px solid rgba(127,127,127,.18); }
    </style>
    <div style="display:flex;gap:1rem;align-items:center;flex-wrap:wrap">
        <x-filament::input.wrapper><x-filament::input type="date" wire:model.live="date" aria-label="Date" /></x-filament::input.wrapper>
        <span>{{ $label }} : {{ $courses->count() }} cours, {{ $checks->filter(fn ($s) => $s === 'absent')->count() }} enseignant(s) absent(s)</span>
    </div>
    <x-filament::section>
        @if ($courses->isEmpty())
            Aucun cours prévu ce jour-là.
        @else
            <div style="overflow-x:auto"><table class="ny-courses">
                <thead><tr><th>Heures</th><th>Cours</th><th>Enseignant</th><th>Classe</th><th>Inscrits</th><th>Salle</th><th>Présence de l’enseignant</th></tr></thead>
                <tbody>
                @foreach ($courses as $slot)
                    <tr wire:key="slot-{{ $slot->id }}">
                        <td style="white-space:nowrap">{{ $slot->hours }}</td>
                        <td><b>{{ $slot->assignment->subject->name }}</b></td>
                        <td>{{ $slot->assignment->teacher?->name ?? 'À pourvoir' }}</td>
                        <td>{{ $slot->assignment->schoolClass->name }}</td>
                        <td>{{ $slot->assignment->schoolClass->active_enrolments_count }}</td>
                        <td>{{ $slot->room?->name ?? '—' }}</td>
                        <td>
                            @if ($canCheck)
                                <span class="ny-checks">
                                    @foreach (\App\Models\LectureCheck::STATUSES as $key => $text)
                                        <button type="button" wire:click="check({{ $slot->id }}, '{{ $key }}')" aria-pressed="{{ ($checks[$slot->id] ?? null) === $key ? 'true' : 'false' }}" @class(['is-'.$key => ($checks[$slot->id] ?? null) === $key])>{{ $text }}</button>
                                    @endforeach
                                </span>
                            @else
                                {{ \App\Models\LectureCheck::STATUSES[$checks[$slot->id] ?? ''] ?? '—' }}
                            @endif
                        </td>
                    </tr>
                @endforeach
                </tbody>
            </table></div>
        @endif
    </x-filament::section>
</x-filament-panels::page>
