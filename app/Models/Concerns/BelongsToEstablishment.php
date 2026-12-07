<?php

namespace App\Models\Concerns;

use App\Models\Establishment;
use App\Models\Scopes\EstablishmentScope;
use App\Support\Tenancy\TenantContext;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use LogicException;

/**
 * For every table that carries establishment_id.
 *
 * - reads are filtered to the current establishment (EstablishmentScope);
 * - new rows get the current establishment automatically;
 * - a row can never be saved under another establishment than the current one,
 *   and never without an establishment at all.
 */
trait BelongsToEstablishment
{
    public static function bootBelongsToEstablishment(): void
    {
        static::addGlobalScope(new EstablishmentScope);

        // "saving" fires before "creating", so ownership is settled here.
        static::saving(function (self $model): void {
            $context = app(TenantContext::class);

            if (! $model->exists && blank($model->establishment_id)) {
                if ($context->has()) {
                    $model->establishment_id = $context->id();
                } elseif (method_exists($model, 'inferEstablishmentId')) {
                    $model->establishment_id = $model->inferEstablishmentId();
                }

                if (blank($model->establishment_id)) {
                    throw new LogicException(sprintf(
                        'Cannot create %s without an establishment: set TenantContext or establishment_id.',
                        class_basename($model),
                    ));
                }
            }

            if ($model->exists && $model->isDirty('establishment_id')) {
                throw new LogicException(sprintf('%s cannot be moved to another establishment.', class_basename($model)));
            }

            if ($context->has() && (int) $model->establishment_id !== $context->id()) {
                throw new LogicException(sprintf(
                    'Refusing to save %s for establishment #%s while working in establishment #%s.',
                    class_basename($model),
                    $model->establishment_id,
                    $context->id(),
                ));
            }

            $model->guardEstablishmentReferences();
        });
    }

    /**
     * Foreign keys that must point to a record of the same establishment,
     * e.g. ['school_class_id' => SchoolClass::class]. Override in the model.
     *
     * @return array<string, class-string<\Illuminate\Database\Eloquent\Model>>
     */
    protected function establishmentReferences(): array
    {
        return [];
    }

    /** Stops a request from linking a record to another establishment's data. */
    protected function guardEstablishmentReferences(): void
    {
        foreach ($this->establishmentReferences() as $attribute => $class) {
            $value = $this->getAttribute($attribute);

            if ($value === null || ! $this->isDirty($attribute)) {
                continue;
            }

            $owner = $class::withoutGlobalScopes()->whereKey($value)->value('establishment_id');

            if ((int) $owner !== (int) $this->establishment_id) {
                throw new LogicException(sprintf(
                    '%s.%s points to a %s outside establishment #%s.',
                    class_basename($this),
                    $attribute,
                    class_basename($class),
                    $this->establishment_id,
                ));
            }
        }
    }

    public function establishment(): BelongsTo
    {
        return $this->belongsTo(Establishment::class);
    }
}
