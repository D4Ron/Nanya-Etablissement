<?php

namespace App\Models;

use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

/** A faculty of the university. */
class Faculty extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['is_affiliated' => 'boolean'];
    }

    protected function establishmentReferences(): array
    {
        return [];
    }

    public function departments(): HasMany { return $this->hasMany(Department::class); }
}
