<?php

namespace App\Models;

use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

/** A document asked for in an application file. */
class RequiredDocument extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['is_mandatory' => 'boolean'];
    }

    protected function establishmentReferences(): array
    {
        return ['cycle_id' => Cycle::class];
    }

    public function cycle(): BelongsTo { return $this->belongsTo(Cycle::class); }
}
