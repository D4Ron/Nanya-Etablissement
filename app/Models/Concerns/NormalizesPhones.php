<?php

namespace App\Models\Concerns;

use App\Models\Establishment;
use App\Support\Phone;

/**
 * Stores phone numbers as +22890123456 whatever way they were typed, so a
 * parent is found by number (siblings, SMS sign-up) and SMS providers accept it.
 * The model lists its phone columns in $phoneAttributes.
 */
trait NormalizesPhones
{
    public static function bootNormalizesPhones(): void
    {
        static::saving(function (self $model): void {
            $country = null;
            $establishmentId = $model->getAttributes()['establishment_id'] ?? null;
            if ($establishmentId) {
                $country = Establishment::find($establishmentId)?->country;
            }

            foreach ($model->phoneAttributes ?? ['phone'] as $attribute) {
                $value = $model->getAttribute($attribute);
                if (filled($value) && $model->isDirty($attribute)) {
                    $normalized = Phone::normalize($value, $country);
                    if (Phone::isPlausible($normalized)) {
                        $model->setAttribute($attribute, $normalized);
                    }
                }
            }
        });
    }
}
