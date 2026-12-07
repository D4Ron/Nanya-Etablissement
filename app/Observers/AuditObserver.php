<?php

namespace App\Observers;

use App\Models\AuditLog;
use App\Support\Tenancy\TenantContext;
use Illuminate\Database\Eloquent\Model;

/** Journal d'audit: one row per create, update and delete on the watched models. */
class AuditObserver
{
    private const HIDDEN = ['password', 'remember_token', 'created_at', 'updated_at'];

    public function created(Model $model): void { $this->write('created', $model, $model->getAttributes()); }
    public function updated(Model $model): void { $this->write('updated', $model, $this->diff($model)); }
    public function deleted(Model $model): void { $this->write('deleted', $model, null); }

    private function diff(Model $model): array
    {
        $changes = [];
        foreach ($model->getChanges() as $key => $new) {
            $changes[$key] = ['old' => $model->getOriginal($key), 'new' => $new];
        }

        return $changes;
    }

    private function write(string $event, Model $model, ?array $changes): void
    {
        if ($changes !== null) {
            $changes = array_diff_key($changes, array_flip(self::HIDDEN));
            if ($event === 'updated' && $changes === []) {
                return;
            }
        }

        AuditLog::create([
            'establishment_id' => $model->getAttribute('establishment_id') ?? app(TenantContext::class)->id(),
            'user_id' => auth()->id(),
            'event' => $event,
            'auditable_type' => $model->getMorphClass(),
            'auditable_id' => $model->getKey(),
            'changes' => $changes,
            'ip' => app()->runningInConsole() ? null : request()->ip(),
        ]);
    }
}
