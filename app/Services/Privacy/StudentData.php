<?php

namespace App\Services\Privacy;

use App\Enums\StudentStatus;
use App\Models\AdmissionApplication;
use App\Models\AuditLog;
use App\Models\Guardian;
use App\Models\SmsMessage;
use App\Models\Student;
use Illuminate\Support\Facades\DB;
use Illuminate\Validation\ValidationException;

/**
 * Personal data rights for a pupil and their family: a copy of everything the
 * school holds (access request), and anonymisation once the pupil has left
 * (erasure request, or the end of the retention period). Grades and payments
 * are kept, without the name, because the school must keep its records.
 */
class StudentData
{
    /** Everything held about the pupil, as one readable array (exported as JSON). */
    public function export(Student $student): array
    {
        $student->load(['guardians', 'authorizedPickups', 'enrolments.schoolClass', 'enrolments.decision',
            'grades.assessment.assignment.subject', 'attendanceRecords', 'invoices.lines', 'invoices.payments', 'skillRecords']);

        $phones = array_filter([$student->phone, ...$student->guardians->pluck('phone')->all()]);

        return [
            'exporte_le' => now()->toIso8601String(),
            'etablissement' => $student->establishment->name,
            'eleve' => $student->only(['matricule', 'first_name', 'last_name', 'gender', 'birth_date', 'birth_place', 'nationality', 'phone', 'email', 'status', 'medical_notes', 'created_at']),
            'responsables' => $student->guardians->map(fn (Guardian $g) => $g->only(['first_name', 'last_name', 'phone', 'phone_alt', 'email', 'profession', 'address']) + ['lien' => $g->pivot->relationship])->all(),
            'personnes_autorisees' => $student->authorizedPickups->map->only(['full_name', 'relationship', 'phone', 'id_document_type', 'id_document_number', 'valid_until'])->all(),
            'inscriptions' => $student->enrolments->map(fn ($e) => ['classe' => $e->schoolClass?->name, 'le' => $e->enrolled_on?->toDateString(), 'statut' => $e->status?->value, 'decision' => $e->decision?->decision?->value ?? null])->all(),
            'notes' => $student->grades->map(fn ($g) => ['matiere' => $g->assessment?->assignment?->subject?->name, 'evaluation' => $g->assessment?->title, 'note' => $g->score, 'sur' => $g->assessment?->max_score])->all(),
            'presences' => $student->attendanceRecords->map(fn ($a) => ['date' => $a->date?->toDateString(), 'statut' => $a->status?->value, 'justifiee' => $a->is_justified])->all(),
            'factures' => $student->invoices->map(fn ($i) => ['numero' => $i->number, 'total' => $i->total, 'paye' => $i->paid,
                'paiements' => $i->payments->map->only(['receipt_number', 'amount', 'paid_on', 'method', 'reference', 'payer_name'])->all()])->all(),
            'competences' => $student->skillRecords->map->only(['domain', 'level', 'comment'])->all(),
            'sms' => SmsMessage::withoutGlobalScopes()->whereIn('to', $phones)->get(['to', 'body', 'status', 'created_at'])->toArray(),
        ];
    }

    public function canAnonymize(Student $student): bool
    {
        return $student->anonymized_at === null && in_array($student->status, [StudentStatus::Left, StudentStatus::Graduated], true);
    }

    /** Removes what identifies the pupil and the family; keeps the academic and financial records. */
    public function anonymize(Student $student): void
    {
        if (! $this->canAnonymize($student)) {
            throw ValidationException::withMessages(['status' => 'Seul le dossier d’un élève parti ou diplômé peut être anonymisé.']);
        }

        DB::transaction(function () use ($student): void {
            $phones = array_filter([$student->phone]);

            foreach ($student->guardians()->get() as $guardian) {
                $student->guardians()->detach($guardian->id);
                // A parent who still has a child at school keeps their record.
                if (! $guardian->students()->exists()) {
                    $phones[] = $guardian->phone;
                    $phones[] = $guardian->phone_alt;
                    Guardian::withoutEvents(fn () => $guardian->delete());
                    AuditLog::withoutGlobalScopes()->where('auditable_type', Guardian::class)->where('auditable_id', $guardian->id)->update(['changes' => null]);
                }
            }

            $student->authorizedPickups()->delete();
            AdmissionApplication::where('student_id', $student->id)->get()
                ->each(fn ($a) => $a->forceFill(array_intersect_key([
                    'first_name' => 'Anonyme', 'last_name' => '#'.$student->id, 'phone' => null, 'email' => null,
                    'guardian_name' => null, 'guardian_phone' => null, 'notes' => null,
                ], $a->getAttributes()))->saveQuietly());

            $student->forceFill([
                'first_name' => 'Anonyme', 'last_name' => '#'.$student->id, 'birth_date' => null, 'birth_place' => null,
                'nationality' => null, 'phone' => null, 'email' => null, 'photo_path' => null, 'medical_notes' => null,
                'user_id' => null, 'anonymized_at' => now(),
            ])->saveQuietly();

            SmsMessage::withoutGlobalScopes()->whereIn('to', array_filter($phones))->update(['to' => '—', 'body' => '[supprimé]']);
            // The audit trail keeps who changed what and when, not the old personal values.
            AuditLog::withoutGlobalScopes()->where('auditable_type', Student::class)->where('auditable_id', $student->id)->update(['changes' => null]);

            AuditLog::create([
                'establishment_id' => $student->establishment_id, 'user_id' => auth()->id(), 'event' => 'anonymized',
                'auditable_type' => Student::class, 'auditable_id' => $student->id, 'ip' => request()?->ip(),
            ]);
        });
    }
}
