<?php

namespace App\Models;

use App\Models\Scopes\EstablishmentScope;
use Illuminate\Database\Eloquent\Attributes\ScopedBy;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/**
 * One text message: who it went to, what it said, and whether the provider
 * took it. Kept so the office can answer "I never got the SMS".
 */
#[ScopedBy(EstablishmentScope::class)]
class SmsMessage extends Model
{
    protected $guarded = ['id'];

    protected function casts(): array
    {
        return ['sent_at' => 'datetime'];
    }

    public function establishment(): BelongsTo { return $this->belongsTo(Establishment::class); }

    public const STATUSES = ['queued' => 'En attente', 'sent' => 'Envoyé', 'failed' => 'Échec'];
}
