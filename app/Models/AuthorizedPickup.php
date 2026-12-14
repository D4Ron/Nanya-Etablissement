<?php

namespace App\Models;

use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

/** Someone other than a guardian who may collect the child at the gate. */
class AuthorizedPickup extends Model
{
    use \App\Models\Concerns\NormalizesPhones, BelongsToEstablishment;

    protected array $phoneAttributes = ['phone'];

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['verified_at' => 'datetime', 'valid_until' => 'date'];
    }

    protected function inferEstablishmentId(): ?int
    {
        return $this->student?->establishment_id;
    }

    protected function establishmentReferences(): array
    {
        return ['student_id' => Student::class];
    }

    public function student(): BelongsTo { return $this->belongsTo(Student::class); }
    public function verifier(): BelongsTo { return $this->belongsTo(User::class, 'verified_by'); }

    public function isValid(): bool
    {
        return $this->verified_at !== null && ($this->valid_until === null || $this->valid_until->isFuture() || $this->valid_until->isToday());
    }
}
