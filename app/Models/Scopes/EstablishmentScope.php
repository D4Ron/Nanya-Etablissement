<?php

namespace App\Models\Scopes;

use App\Support\Tenancy\TenantContext;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Scope;

/**
 * Restricts queries to the establishment held by TenantContext.
 *
 * With no establishment in context (seeders, console, group-level reports)
 * the query is left unfiltered: every entry point that serves users must set
 * the context first.
 */
class EstablishmentScope implements Scope
{
    public function apply(Builder $builder, Model $model): void
    {
        $context = app(TenantContext::class);

        if ($context->has()) {
            $builder->where($model->qualifyColumn('establishment_id'), $context->id());
        }
    }
}
