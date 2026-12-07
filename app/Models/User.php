<?php

namespace App\Models;

// use Illuminate\Contracts\Auth\MustVerifyEmail;
use Database\Factories\UserFactory;
use Filament\Models\Contracts\FilamentUser;
use Filament\Models\Contracts\HasTenants;
use Filament\Panel;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsToMany;
use Illuminate\Foundation\Auth\User as Authenticatable;
use Illuminate\Notifications\Notifiable;
use Illuminate\Support\Collection;
use Spatie\Permission\Traits\HasRoles;

class User extends Authenticatable implements FilamentUser, HasTenants
{
    /** @use HasFactory<UserFactory> */
    use HasFactory, HasRoles, Notifiable;

    protected $fillable = ['name', 'email', 'phone', 'password'];

    protected $hidden = ['password', 'remember_token'];

    protected function casts(): array
    {
        return [
            'email_verified_at' => 'datetime',
            'password' => 'hashed',
            'is_super_admin' => 'boolean',
        ];
    }

    public function establishments(): BelongsToMany
    {
        return $this->belongsToMany(Establishment::class)->withTimestamps();
    }

    /** Portal links: across establishments, so outside the tenant scope. */
    public function staffProfiles(): \Illuminate\Database\Eloquent\Relations\HasMany
    {
        return $this->hasMany(StaffProfile::class)->withoutGlobalScopes();
    }

    public function guardianProfiles(): \Illuminate\Database\Eloquent\Relations\HasMany
    {
        return $this->hasMany(Guardian::class)->withoutGlobalScopes();
    }

    public function studentProfiles(): \Illuminate\Database\Eloquent\Relations\HasMany
    {
        return $this->hasMany(Student::class)->withoutGlobalScopes();
    }

    /** Back-office access: group super-admins, or staff of at least one establishment. */
    public function canAccessPanel(Panel $panel): bool
    {
        return $this->is_super_admin || $this->establishments()->exists();
    }

    public function getTenants(Panel $panel): array|Collection
    {
        return $this->is_super_admin
            ? Establishment::where('is_active', true)->orderBy('name')->get()
            : $this->establishments()->where('is_active', true)->orderBy('name')->get();
    }

    public function canAccessTenant(Model $tenant): bool
    {
        return $this->is_super_admin || $this->establishments()->whereKey($tenant->getKey())->exists();
    }
}
