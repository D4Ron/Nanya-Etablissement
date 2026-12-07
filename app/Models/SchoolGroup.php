<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\HasMany;

/** A group owning several establishments (e.g. "Groupe Nanya"). */
class SchoolGroup extends Model
{
    protected $guarded = ['id'];

    public function establishments(): HasMany
    {
        return $this->hasMany(Establishment::class);
    }
}
