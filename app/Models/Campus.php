<?php

namespace App\Models;

use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\HasMany;

class Campus extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['is_main' => 'boolean'];
    }

    public function rooms(): HasMany { return $this->hasMany(Room::class); }
    public function schoolClasses(): HasMany { return $this->hasMany(SchoolClass::class); }
}
