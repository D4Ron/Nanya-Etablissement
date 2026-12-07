<?php

namespace App\Services;

use App\Models\Establishment;
use Illuminate\Support\Facades\DB;

/**
 * Numbers documents per establishment, type and year: FAC-NY-26-00012 for an
 * invoice, REC-… for a receipt, ADM-… for an admission file. Same locking
 * scheme as the matricules, so two cashiers never issue the same receipt.
 */
class DocumentNumber
{
    public function next(Establishment $establishment, string $type, string $code, ?int $year = null): string
    {
        $year ??= (int) now()->format('Y');

        $number = DB::transaction(function () use ($establishment, $type, $year): int {
            $key = ['establishment_id' => $establishment->getKey(), 'type' => $type, 'year' => $year];

            DB::table('document_sequences')->insertOrIgnore($key + ['last_number' => 0]);
            $row = DB::table('document_sequences')->where($key)->lockForUpdate()->first();
            DB::table('document_sequences')->where($key)->update(['last_number' => $row->last_number + 1]);

            return $row->last_number + 1;
        });

        return sprintf('%s-%s-%02d-%05d', $code, strtoupper($establishment->matricule_prefix), $year % 100, $number);
    }
}
