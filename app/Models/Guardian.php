<?php

namespace App\Models;

use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Casts\Attribute;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\BelongsToMany;
use Illuminate\Notifications\Notifiable;

/** A parent or tutor. One guardian can follow several children. */
class Guardian extends Model
{
    use \App\Models\Concerns\NormalizesPhones, BelongsToEstablishment, Notifiable;

    protected array $phoneAttributes = ['phone', 'phone_alt'];

    /** Text messages go to the guardian's phone, whether or not they have an account. */
    public function routeNotificationForSms(): ?string
    {
        return $this->phone;
    }

    protected $guarded = ['id', 'establishment_id'];

    protected function fullName(): Attribute
    {
        return Attribute::get(fn () => trim("{$this->first_name} {$this->last_name}"));
    }

    public function user(): BelongsTo { return $this->belongsTo(User::class); }

    public function students(): BelongsToMany
    {
        return $this->belongsToMany(Student::class)
            ->using(GuardianStudent::class)
            ->withPivot(['relationship', 'is_primary_contact', 'is_payer', 'can_pick_up'])
            ->withTimestamps();
    }
}
