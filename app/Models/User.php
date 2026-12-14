<?php

namespace App\Models;

// use Illuminate\Contracts\Auth\MustVerifyEmail;
use Database\Factories\UserFactory;
use Filament\Auth\MultiFactor\App\Contracts\HasAppAuthentication;
use Filament\Auth\MultiFactor\App\Contracts\HasAppAuthenticationRecovery;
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

class User extends Authenticatable implements FilamentUser, HasAppAuthentication, HasAppAuthenticationRecovery, HasTenants
{
    /** @use HasFactory<UserFactory> */
    use \App\Models\Concerns\NormalizesPhones, HasFactory, HasRoles, Notifiable;

    protected array $phoneAttributes = ['phone'];

    protected $fillable = ['name', 'email', 'phone', 'password'];

    protected $hidden = ['password', 'remember_token', 'app_authentication_secret', 'app_authentication_recovery_codes'];

    protected function casts(): array
    {
        return [
            'email_verified_at' => 'datetime',
            'password' => 'hashed',
            'is_super_admin' => 'boolean',
            'app_authentication_secret' => 'encrypted',
            'app_authentication_recovery_codes' => 'encrypted:array',
        ];
    }

    // Two-step sign-in with an authenticator app (staff).
    public function getAppAuthenticationSecret(): ?string { return $this->app_authentication_secret; }

    public function saveAppAuthenticationSecret(#[\SensitiveParameter] ?string $secret): void
    {
        $this->forceFill(['app_authentication_secret' => $secret])->save();
    }

    public function getAppAuthenticationHolderName(): string { return $this->email ?? $this->phone ?? $this->name; }

    public function getAppAuthenticationRecoveryCodes(): ?array { return $this->app_authentication_recovery_codes; }

    public function saveAppAuthenticationRecoveryCodes(#[\SensitiveParameter] ?array $codes): void
    {
        $this->forceFill(['app_authentication_recovery_codes' => $codes])->save();
    }

    /** Staff who must use two-step sign-in (config auth.staff_mfa_required). */
    public function mustUseTwoStepLogin(): bool
    {
        return (bool) config('auth.staff_mfa_required') && ($this->is_super_admin || $this->hasOfficeRole());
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

    /**
     * Each panel has its own audience:
     * admin = office staff (a teacher-only account goes to its own space),
     * teacher = has a staff profile, parent = linked to a guardian, student = linked to a student.
     */
    public function canAccessPanel(Panel $panel): bool
    {
        return match ($panel->getId()) {
            'admin' => $this->is_super_admin || $this->hasOfficeRole(),
            'teacher' => $this->staffProfiles()->exists(),
            'parent' => $this->guardianProfiles()->exists(),
            'student' => $this->studentProfiles()->exists(),
            default => false,
        };
    }

    /** A role other than "teacher" in any establishment (roles are per establishment). */
    public function hasOfficeRole(): bool
    {
        return \Illuminate\Support\Facades\DB::table(config('permission.table_names.model_has_roles'))
            ->join(config('permission.table_names.roles'), 'roles.id', '=', 'model_has_roles.role_id')
            ->where('model_has_roles.model_type', self::class)
            ->where('model_has_roles.model_id', $this->getKey())
            ->whereIn('roles.name', [\App\Support\Permissions\Access::DIRECTOR, \App\Support\Permissions\Access::SECRETARY, \App\Support\Permissions\Access::ACCOUNTANT, \App\Support\Permissions\Access::CASHIER])
            ->exists();
    }

    public function getTenants(Panel $panel): array|Collection
    {
        if ($panel->getId() === 'teacher') {
            return Establishment::whereIn('id', $this->staffProfiles()->pluck('establishment_id'))->where('is_active', true)->orderBy('name')->get();
        }

        return $this->is_super_admin
            ? Establishment::where('is_active', true)->orderBy('name')->get()
            : $this->establishments()->where('is_active', true)->orderBy('name')->get();
    }

    public function canAccessTenant(Model $tenant): bool
    {
        if (\Filament\Facades\Filament::getCurrentPanel()?->getId() === 'teacher') {
            return $this->staffProfiles()->where('establishment_id', $tenant->getKey())->exists();
        }

        return $this->is_super_admin || $this->establishments()->whereKey($tenant->getKey())->exists();
    }
}
