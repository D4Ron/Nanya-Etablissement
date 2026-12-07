<?php

namespace App\Services;

use App\Models\Establishment;
use Illuminate\Support\Facades\DB;

/**
 * Issues student matricules: {PREFIX}-{YY}-{NNNNN}, e.g. NY-26-00412.
 *
 * Numbers run per establishment and per year of first enrolment, and are
 * taken under a row lock so two secretaries never get the same number.
 */
class MatriculeGenerator
{
    public function next(Establishment $establishment, ?int $year = null): string
    {
        $year ??= (int) now()->format('Y');

        $number = DB::transaction(function () use ($establishment, $year): int {
            $key = ['establishment_id' => $establishment->getKey(), 'year' => $year];

            DB::table('matricule_sequences')->insertOrIgnore($key + [
                'last_number' => 0, 'created_at' => now(), 'updated_at' => now(),
            ]);

            $row = DB::table('matricule_sequences')->where($key)->lockForUpdate()->first();
            $next = $row->last_number + 1;

            DB::table('matricule_sequences')->where($key)->update(['last_number' => $next, 'updated_at' => now()]);

            return $next;
        });

        return sprintf('%s-%02d-%05d', strtoupper($establishment->matricule_prefix), $year % 100, $number);
    }
}
