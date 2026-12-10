<?php

namespace App\Models;

use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

/** A department of a faculty. */
class Department extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return [];
    }

    protected function establishmentReferences(): array
    {
        return ['faculty_id' => Faculty::class];
    }

    public function faculty(): BelongsTo { return $this->belongsTo(Faculty::class); }
    public function programmes(): HasMany { return $this->hasMany(Programme::class); }
}
