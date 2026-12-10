<x-filament-panels::page>
    <style>
        .ny-sum { display: flex; gap: 2.5rem; flex-wrap: wrap; }
        .ny-sum small { display: block; opacity: .65; }
        .ny-sum b { font-size: 1.5rem; font-variant-numeric: tabular-nums; }
        .ny-lines { width: 100%; border-collapse: collapse; }
        .ny-lines td { padding: .5rem; border-bottom: 1px solid rgba(127,127,127,.18); }
        .ny-lines td + td { text-align: right; font-variant-numeric: tabular-nums; }
        .ny-pair { display: grid; grid-template-columns: repeat(auto-fit, minmax(18rem, 1fr)); gap: 1.5rem; align-items: start; }
    </style>
    <div style="max-width:14rem"><x-filament::input.wrapper><x-filament::input type="month" wire:model.live="month" aria-label="Mois" /></x-filament::input.wrapper></div>

    <x-filament::section :heading="$label">
        <div class="ny-sum">
            <span><small>Encaissé</small><b>{{ $money($total) }}</b></span>
            <span><small>Paiements</small><b>{{ $count }}</b></span>
            <span><small>Impayés échus à ce jour</small><b>{{ $money($arrears) }}</b></span>
        </div>
    </x-filament::section>

    <x-filament::section heading="À vérifier avant de valider le mois">
        @if ($pending + $free === 0)
            Rien à signaler : tous les bordereaux et versements sont rapprochés.
        @else
            <table class="ny-lines">
                <tr><td>Bordereaux pas encore confirmés par la banque</td><td>{{ $pending }}</td></tr>
                <tr><td>dont introuvables ou différents du relevé</td><td>{{ $flagged }}</td></tr>
                <tr><td>Versements bancaires non affectés à un étudiant</td><td>{{ $free }}</td></tr>
            </table>
        @endif
    </x-filament::section>

    <div class="ny-pair">
        @foreach (['Par mode de paiement' => $methods, 'Par jour' => $days] as $title => $rows)
            <x-filament::section :heading="$title">
                <table class="ny-lines">
                    @forelse ($rows as $name => $row)
                        <tr><td>{{ $name }} <small style="opacity:.6">({{ $row['count'] }})</small></td><td>{{ $money($row['sum']) }}</td></tr>
                    @empty
                        <tr><td>Aucun encaissement.</td></tr>
                    @endforelse
                </table>
            </x-filament::section>
        @endforeach
    </div>
</x-filament-panels::page>
