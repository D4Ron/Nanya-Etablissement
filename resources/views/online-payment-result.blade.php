<x-layouts.public title="Paiement — Nanya">
    @php($money = fn ($v) => $online->invoice->establishment->country->formatMoney((float) $v))
    <h1>Paiement de la scolarité</h1>
    <div class="card">
        <p class="muted">{{ $online->invoice->student->full_name }} · facture {{ $online->invoice->number }}</p>
        <p class="status @if ($online->status === 'approved') ok @endif">{{ $money($online->amount) }} — {{ \App\Models\OnlinePayment::STATUSES[$online->status] ?? $online->status }}</p>
        @switch($online->status)
            @case('approved')
                <p>Merci. Le reçu {{ $online->payment?->receipt_number }} vous est envoyé par SMS ; il est aussi dans votre espace parent.</p>
                @break
            @case('pending')
                <p>Le paiement n’est pas encore confirmé par l’opérateur. Validez-le sur votre téléphone si ce n’est pas fait, puis actualisez cette page. Le reçu arrivera par SMS.</p>
                @break
            @case('review')
                <p>Le paiement est bien reçu. La comptabilité doit l’affecter à la main (le solde a changé entre-temps) ; vous serez contacté.</p>
                @break
            @default
                <p>Aucun montant n’a été débité. Vous pouvez réessayer depuis votre espace parent ou payer à la caisse.</p>
        @endswitch
        <a class="btn" href="{{ url('/parent') }}">Retour à mon espace</a>
        @if ($online->status === 'pending')<a class="btn line" href="{{ request()->url() }}">Actualiser</a>@endif
    </div>
</x-layouts.public>
