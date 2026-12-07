<?php

namespace App\Models;

use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsToMany;
use Illuminate\Database\Eloquent\Relations\HasMany;

/** A subject taught in the establishment: Mathématiques, Droit civil… */
class Subject extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    public function curriculum(): HasMany { return $this->hasMany(CurriculumEntry::class); }
    public function teachers(): BelongsToMany { return $this->belongsToMany(StaffProfile::class, 'staff_profile_subject'); }
    public function assignments(): HasMany { return $this->hasMany(TeachingAssignment::class); }
}
