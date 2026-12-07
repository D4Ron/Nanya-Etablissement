<?php

namespace App\Models;

use App\Enums\RoomType;
use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class Room extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['type' => RoomType::class, 'is_bookable' => 'boolean'];
    }

    protected function inferEstablishmentId(): ?int
    {
        return $this->campus?->establishment_id;
    }

    protected function establishmentReferences(): array
    {
        return ['campus_id' => Campus::class];
    }

    public function campus(): BelongsTo { return $this->belongsTo(Campus::class); }
}
