<?php

namespace App\Models;

use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

/** A programme ("filière") of a department. */
class Programme extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return [];
    }

    protected function establishmentReferences(): array
    {
        return ['department_id' => Department::class];
    }

    public function department(): BelongsTo { return $this->belongsTo(Department::class); }
    public function schoolClasses(): HasMany { return $this->hasMany(SchoolClass::class); }
}
