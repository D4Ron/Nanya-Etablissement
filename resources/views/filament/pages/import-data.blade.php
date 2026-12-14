<x-filament-panels::page>
    <style>
        .ny-kind { display: flex; gap: .5rem; flex-wrap: wrap; }
        .ny-kind button { padding: .5rem .9rem; border: 1px solid rgba(127,127,127,.3); border-radius: .5rem; }
        .ny-kind button.on { border-color: var(--primary-600); background: var(--primary-50); font-weight: 600; }
        .ny-steps { margin: 1.1rem 0 0; padding: 0; list-style: none; counter-reset: step; display: grid; gap: .7rem; }
        .ny-steps li { counter-increment: step; display: grid; grid-template-columns: 1.6rem 1fr; gap: .6rem; line-height: 1.55; }
        .ny-steps li::before { content: counter(step); width: 1.6rem; height: 1.6rem; border-radius: 999px; display: grid; place-items: center; font-size: .8rem; font-weight: 600; background: var(--primary-50); color: var(--primary-700); }
        .ny-drop { margin-top: 1.1rem; display: flex; align-items: center; gap: .9rem; flex-wrap: wrap; padding: 1.1rem 1.2rem; border: 1.5px dashed rgba(127,127,127,.4); border-radius: .75rem; cursor: pointer; }
        .ny-drop:hover, .ny-drop:focus-within { border-color: var(--primary-600); background: var(--primary-50); }
        .ny-drop input { position: absolute; width: 1px; height: 1px; opacity: 0; }
        .ny-drop b { display: block; }
        .ny-drop small { opacity: .7; }
        .ny-pick { padding: .45rem .9rem; border-radius: .5rem; background: var(--primary-600); color: #fff; font-weight: 600; font-size: .875rem; }
        .ny-sum { display: flex; gap: 2rem; flex-wrap: wrap; }
        .ny-sum small { display: block; opacity: .65; }
        .ny-sum b { font-size: 1.5rem; font-variant-numeric: tabular-nums; }
        .ny-rows { width: 100%; border-collapse: collapse; font-size: .875rem; }
        .ny-rows th { text-align: left; font-weight: 600; padding: .45rem .5rem; border-bottom: 1px solid rgba(127,127,127,.3); }
        .ny-rows td { padding: .45rem .5rem; border-bottom: 1px solid rgba(127,127,127,.15); vertical-align: top; }
        .ny-err { color: rgb(185 28 28); }
        .ny-warn { color: rgb(161 98 7); }
        .ny-ok { color: rgb(21 128 61); }
    </style>

    <x-filament::section>
        <div class="ny-kind" role="radiogroup" aria-label="Que voulez-vous importer ?">
            @if ($this->canImport('students'))
                <button type="button" wire:click="$set('kind', 'students')" @class(['on' => $kind === 'students'])>Élèves et parents</button>
            @endif
            @if ($this->canImport('staff'))
                <button type="button" wire:click="$set('kind', 'staff')" @class(['on' => $kind === 'staff'])>Personnel</button>
            @endif
        </div>

        <ol class="ny-steps">
            <li><span>Téléchargez le modèle et remplissez-le, ou utilisez votre propre fichier avec les mêmes intitulés de colonnes.
                <x-filament::link tag="button" wire:click="downloadTemplate" icon="heroicon-o-arrow-down-tray">Modèle Excel</x-filament::link></span></li>
            @if ($kind === 'students')
                <li>La colonne « Classe » doit reprendre le nom d’une classe de l’année en cours (« 6ème A »). Les frères et sœurs sont reliés au même parent par son numéro de téléphone.</li>
            @else
                <li>Rôles possibles : Direction, Secrétariat, Comptabilité, Caisse, Enseignant. Une personne déjà connue dans le groupe garde son compte.</li>
            @endif
            <li>Déposez le fichier : il est vérifié ligne par ligne. Rien n’est enregistré avant votre confirmation.</li>
        </ol>

        <label class="ny-drop">
            <input type="file" wire:model="file" accept=".xlsx,.csv">
            <span class="ny-pick">Choisir le fichier</span>
            <span><b>{{ $file?->getClientOriginalName() ?? 'Fichier Excel (.xlsx) ou CSV' }}</b><small>10 Mo au plus, 5 000 lignes.</small></span>
        </label>
        <div>
            <div wire:loading wire:target="file" style="margin-top:.5rem">Vérification du fichier…</div>
            @error('file') <p class="ny-err" style="margin-top:.5rem">{{ $message }}</p> @enderror
        </div>
    </x-filament::section>

    @if ($report)
        <x-filament::section heading="Vérification">
            @if ($report['missing_columns'])
                <p class="ny-err">Colonnes introuvables : {{ implode(', ', $report['missing_columns']) }}. Vérifiez la première ligne du fichier.</p>
            @endif
            <div class="ny-sum">
                <span><small>Lignes prêtes</small><b class="ny-ok">{{ $report['valid'] }}</b></span>
                <span><small>Lignes à corriger</small><b @class(['ny-err' => $report['invalid'] > 0])>{{ $report['invalid'] }}</b></span>
            </div>

            @php($problems = array_values(array_filter($report['rows'], fn ($r) => $r['errors'] || $r['warnings'])))
            @if ($problems)
                <table class="ny-rows" style="margin-top:1rem">
                    <thead><tr><th>Ligne</th><th>{{ $kind === 'students' ? 'Élève' : 'Personne' }}</th><th>À voir</th></tr></thead>
                    <tbody>
                    @foreach (array_slice($problems, 0, 200) as $r)
                        <tr>
                            <td>{{ $r['line'] }}</td>
                            <td>{{ $kind === 'students' ? trim(($r['data']['last_name'] ?? '').' '.($r['data']['first_name'] ?? '')) : $r['data']['name'] }}</td>
                            <td>
                                @foreach ($r['errors'] as $e)<div class="ny-err">{{ $e }}</div>@endforeach
                                @foreach ($r['warnings'] as $w)<div class="ny-warn">{{ $w }}</div>@endforeach
                            </td>
                        </tr>
                    @endforeach
                    </tbody>
                </table>
                @if (count($problems) > 200)<p style="margin-top:.5rem">… et {{ count($problems) - 200 }} autre(s).</p>@endif
            @endif

            <div style="margin-top:1rem;display:flex;gap:.75rem;align-items:center;flex-wrap:wrap">
                <x-filament::button wire:click="import" :disabled="$report['valid'] === 0" wire:loading.attr="disabled" wire:target="import">
                    Importer {{ $report['valid'] }} ligne(s)
                </x-filament::button>
                @if ($report['invalid'])
                    <span>Les lignes à corriger seront ignorées : corrigez le fichier et importez-le de nouveau, les lignes déjà importées seront signalées comme doublons.</span>
                @endif
            </div>
        </x-filament::section>
    @endif

    @if ($done && $kind === 'staff' && ($done['credentials'] ?? []) !== [])
        <x-filament::section heading="Accès des nouveaux comptes">
            <p>{{ count($done['credentials']) }} compte(s) créé(s) avec un mot de passe provisoire. Téléchargez la liste maintenant : elle n’est affichée qu’une fois.</p>
            <div style="margin-top:.75rem"><x-filament::button wire:click="downloadCredentials" icon="heroicon-o-arrow-down-tray" color="warning">Télécharger les accès</x-filament::button></div>
        </x-filament::section>
    @endif
</x-filament-panels::page>
