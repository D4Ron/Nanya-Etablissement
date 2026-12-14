<?php

namespace App\Models;

use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/**
 * A payment started by a family online. It becomes a real Payment (with its
 * receipt) only once the provider itself confirms it.
 */
class OnlinePayment extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['amount' => 'float'];
    }

    protected function inferEstablishmentId(): ?int { return $this->invoice?->establishment_id; }

    protected function establishmentReferences(): array
    {
        return ['invoice_id' => Invoice::class];
    }

    public function invoice(): BelongsTo { return $this->belongsTo(Invoice::class); }
    public function payment(): BelongsTo { return $this->belongsTo(Payment::class); }
    public function user(): BelongsTo { return $this->belongsTo(User::class); }

    public const STATUSES = [
        'pending' => 'En attente', 'approved' => 'Payé', 'declined' => 'Refusé', 'canceled' => 'Annulé',
        'failed' => 'Échec', 'review' => 'À vérifier par la comptabilité',
    ];
}
