<?php

namespace App\Services\Import;

use App\Enums\CycleType;
use App\Enums\Gender;
use App\Enums\GuardianRelationship;
use App\Models\Enrolment;
use App\Models\Establishment;
use App\Models\Guardian;
use App\Models\SchoolClass;
use App\Models\Student;
use App\Support\Phone;
use Carbon\Carbon;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;

/**
 * Brings a school's existing pupil list (usually an Excel file) into the
 * current establishment: pupil, enrolment in a class of the current year,
 * and the parent, recognised by phone number when siblings share one.
 *
 * check() never writes; import() writes the valid lines in one transaction.
 */
class StudentImporter
{
    public const HEADERS = [
        'Nom', 'Prénoms', 'Sexe', 'Né(e) le', 'Lieu de naissance', 'Classe', 'Matricule',
        'Responsable nom', 'Responsable prénoms', 'Responsable téléphone', 'Lien', 'Responsable e-mail',
        'Téléphone élève', 'E-mail élève',
    ];

    /** Accepted spellings of each column, as Spreadsheet::key() gives them. */
    private const COLUMNS = [
        'last_name' => ['nom', 'nom de famille', 'nom eleve'],
        'first_name' => ['prenoms', 'prenom', 'prenoms eleve'],
        'gender' => ['sexe', 'genre'],
        'birth_date' => ['ne e le', 'nee le', 'ne le', 'date de naissance', 'naissance'],
        'birth_place' => ['lieu de naissance', 'lieu'],
        'class' => ['classe'],
        'matricule' => ['matricule', 'ancien matricule'],
        'guardian_last_name' => ['responsable nom', 'nom du responsable', 'nom parent', 'parent nom'],
        'guardian_first_name' => ['responsable prenoms', 'responsable prenom', 'prenoms du responsable', 'parent prenoms'],
        'guardian_phone' => ['responsable telephone', 'telephone du responsable', 'telephone parent', 'telephone'],
        'relationship' => ['lien', 'lien de parente', 'qualite'],
        'guardian_email' => ['responsable e mail', 'responsable email', 'e mail parent', 'email parent'],
        'phone' => ['telephone eleve', 'telephone etudiant'],
        'email' => ['e mail eleve', 'email eleve', 'e mail etudiant', 'email etudiant'],
    ];

    private const RELATIONSHIPS = [
        'pere' => GuardianRelationship::Father, 'papa' => GuardianRelationship::Father,
        'mere' => GuardianRelationship::Mother, 'maman' => GuardianRelationship::Mother,
        'tuteur' => GuardianRelationship::LegalGuardian, 'tutrice' => GuardianRelationship::LegalGuardian,
        'tuteur legal' => GuardianRelationship::LegalGuardian,
        'grand pere' => GuardianRelationship::Grandparent, 'grand mere' => GuardianRelationship::Grandparent, 'grand parent' => GuardianRelationship::Grandparent,
        'oncle' => GuardianRelationship::Uncle, 'tante' => GuardianRelationship::Aunt,
        'frere' => GuardianRelationship::Sibling, 'soeur' => GuardianRelationship::Sibling,
    ];

    public function __construct(private Establishment $establishment) {}

    /**
     * @param  list<array{line: int, values: array<string, string>}>  $rows
     * @return array{rows: list<array{line: int, data: array, errors: list<string>, warnings: list<string>}>, valid: int, invalid: int, missing_columns: list<string>}
     */
    public function check(array $rows): array
    {
        $missing = $this->missingColumns($rows);
        $classes = $this->classes();
        $planned = [];   // class id => new pupils so far in this file
        $seenInFile = [];
        $out = [];

        foreach ($rows as $row) {
            $d = $this->map($row['values']);
            $errors = [];
            $warnings = [];

            foreach (['last_name' => 'Nom', 'first_name' => 'Prénoms', 'class' => 'Classe'] as $field => $label) {
                if (blank($d[$field])) {
                    $errors[] = "« {$label} » est vide.";
                }
            }

            $gender = $this->gender($d['gender']);
            $gender ?? $errors[] = 'Sexe à indiquer : M ou F.';
            $d['gender'] = $gender;

            if (filled($d['birth_date'])) {
                $date = $this->date($d['birth_date']);
                $date ?? $errors[] = "Date de naissance illisible : « {$d['birth_date']} » (attendu : 25/09/2014).";
                $d['birth_date'] = $date?->toDateString();
            } else {
                $d['birth_date'] = null;
            }

            $class = filled($d['class']) ? ($classes[$this->classKey($d['class'])] ?? null) : null;
            if (filled($d['class']) && ! $class) {
                $errors[] = "Classe « {$d['class']} » introuvable pour l’année en cours.";
            }
            $d['school_class_id'] = $class?->id;

            $university = $class?->level?->cycle?->type === CycleType::University;

            $d['guardian_phone'] = Phone::normalize($d['guardian_phone'], $this->establishment->country);
            $d['phone'] = Phone::normalize($d['phone'], $this->establishment->country);

            if ($d['guardian_phone'] !== null && ! Phone::isPlausible($d['guardian_phone'])) {
                $errors[] = 'Téléphone du responsable invalide.';
            }
            if ($d['phone'] !== null && ! Phone::isPlausible($d['phone'])) {
                $errors[] = 'Téléphone de l’élève invalide.';
            }
            if (! $university && $d['guardian_phone'] === null) {
                $errors[] = 'Téléphone du responsable manquant : sans lui, la famille ne reçoit aucun SMS.';
            }
            if ($university && $d['phone'] === null && $d['guardian_phone'] === null) {
                $warnings[] = 'Aucun téléphone : l’étudiant ne recevra pas de SMS.';
            }

            $d['relationship'] = $this->relationship($d['relationship']);

            foreach (['guardian_email', 'email'] as $field) {
                if (filled($d[$field]) && ! filter_var($d[$field], FILTER_VALIDATE_EMAIL)) {
                    $errors[] = "E-mail invalide : « {$d[$field]} ».";
                }
            }

            if (filled($d['matricule'])) {
                $d['matricule'] = strtoupper($d['matricule']);
                if (Student::withTrashed()->where('matricule', $d['matricule'])->exists()) {
                    $errors[] = "Le matricule {$d['matricule']} existe déjà.";
                }
            }

            $identity = Str::lower(Str::ascii("{$d['last_name']}|{$d['first_name']}|{$d['birth_date']}"));
            if (isset($seenInFile[$identity])) {
                $errors[] = "Doublon : même élève que la ligne {$seenInFile[$identity]}.";
            } elseif ($this->alreadyKnown($d)) {
                $errors[] = 'Cet élève existe déjà dans l’établissement (même nom et même date de naissance).';
            }
            $seenInFile[$identity] ??= $row['line'];

            if ($class && $errors === []) {
                $planned[$class->id] = ($planned[$class->id] ?? 0) + 1;
                if ($class->capacity !== null && $class->active_enrolments_count + $planned[$class->id] > $class->capacity) {
                    $errors[] = "La classe {$class->name} serait au-delà de sa capacité ({$class->capacity}).";
                    $planned[$class->id]--;
                }
            }

            $out[] = ['line' => $row['line'], 'data' => $d, 'errors' => $errors, 'warnings' => $warnings];
        }

        $valid = count(array_filter($out, fn ($r) => $r['errors'] === []));

        return ['rows' => $out, 'valid' => $valid, 'invalid' => count($out) - $valid, 'missing_columns' => $missing];
    }

    /**
     * Writes every valid line. Lines with errors are skipped, never half-written.
     *
     * @return array{students: int, guardians_created: int, guardians_reused: int}
     */
    public function import(array $rows): array
    {
        $report = $this->check($rows);
        $stats = ['students' => 0, 'guardians_created' => 0, 'guardians_reused' => 0];

        DB::transaction(function () use ($report, &$stats): void {
            foreach ($report['rows'] as $row) {
                if ($row['errors'] !== []) {
                    continue;
                }
                $d = $row['data'];

                $student = new Student([
                    'last_name' => Str::upper($d['last_name']),
                    'first_name' => $d['first_name'],
                    'gender' => $d['gender'],
                    'birth_date' => $d['birth_date'],
                    'birth_place' => $d['birth_place'] ?: null,
                    'phone' => $d['phone'],
                    'email' => $d['email'] ? strtolower($d['email']) : null,
                ]);
                $student->establishment_id = $this->establishment->id;
                if (filled($d['matricule'])) {
                    $student->matricule = $d['matricule'];
                }
                $student->save();
                $stats['students']++;

                Enrolment::create(['student_id' => $student->id, 'school_class_id' => $d['school_class_id']]);

                if ($d['guardian_phone']) {
                    $guardian = $this->findGuardian($d['guardian_phone']);
                    if ($guardian) {
                        $stats['guardians_reused']++;
                    } else {
                        $guardian = Guardian::create([
                            'last_name' => Str::upper($d['guardian_last_name'] ?: $d['last_name']),
                            'first_name' => $d['guardian_first_name'] ?: '',
                            'phone' => $d['guardian_phone'],
                            'email' => $d['guardian_email'] ? strtolower($d['guardian_email']) : null,
                        ]);
                        $stats['guardians_created']++;
                    }

                    $student->guardians()->attach($guardian->id, [
                        'relationship' => ($d['relationship'] ?? GuardianRelationship::Other)->value,
                        'is_primary_contact' => true,
                        'is_payer' => true,
                        'can_pick_up' => true,
                    ]);
                }
            }
        });

        return $stats;
    }

    public static function templatePath(): string
    {
        return Spreadsheet::template(self::HEADERS, [
            ['AGBEKO', 'Kossi Junior', 'M', '14/03/2013', 'Lomé', '6ème A', '', 'AGBEKO', 'Komla', '90 12 34 56', 'Père', 'komla.agbeko@exemple.tg', '', ''],
            ['AGBEKO', 'Afi', 'F', '02/11/2016', 'Lomé', 'CE2 A', '', 'AGBEKO', 'Komla', '90 12 34 56', 'Père', '', '', ''],
        ]);
    }

    private function map(array $values): array
    {
        $d = [];
        foreach (self::COLUMNS as $field => $aliases) {
            $d[$field] = '';
            foreach ($aliases as $alias) {
                if (array_key_exists($alias, $values)) {
                    $d[$field] = trim($values[$alias]);
                    break;
                }
            }
        }

        return $d;
    }

    private function missingColumns(array $rows): array
    {
        $present = array_keys($rows[0]['values'] ?? []);
        $required = ['last_name' => 'Nom', 'first_name' => 'Prénoms', 'gender' => 'Sexe', 'class' => 'Classe'];
        $missing = [];
        foreach ($required as $field => $label) {
            if (array_intersect(self::COLUMNS[$field], $present) === []) {
                $missing[] = $label;
            }
        }

        return $missing;
    }

    /** @return array<string, SchoolClass> */
    private function classes(): array
    {
        return SchoolClass::query()
            ->where('establishment_id', $this->establishment->id)
            ->whereHas('academicYear', fn ($q) => $q->where('is_current', true))
            ->with('level.cycle')
            ->withCount('activeEnrolments')
            ->get()
            ->keyBy(fn (SchoolClass $c) => $this->classKey($c->name))
            ->all();
    }

    private function classKey(string $name): string
    {
        // "6e A", "6ème A", "6EME-A" all match.
        $k = Spreadsheet::key($name);
        $k = preg_replace('/\b(\d+)\s*(e|eme|er|ere|re)\b/', '$1e', $k);

        return str_replace(' ', '', $k);
    }

    private function gender(string $v): ?Gender
    {
        return match (Spreadsheet::key($v)) {
            'm', 'g', 'garcon', 'masculin', 'homme', 'h' => Gender::Male,
            'f', 'fille', 'feminin', 'femme' => Gender::Female,
            default => null,
        };
    }

    private function relationship(string $v): ?GuardianRelationship
    {
        $k = Spreadsheet::key($v);

        return $k === '' ? null : (self::RELATIONSHIPS[$k] ?? GuardianRelationship::Other);
    }

    private function date(string $v): ?Carbon
    {
        foreach (['d/m/Y', 'Y-m-d', 'd-m-Y', 'd.m.Y', 'd/m/y'] as $format) {
            try {
                $date = Carbon::createFromFormat('!'.$format, $v);
                if ($date && $date->format($format) === $v && $date->isPast() && $date->year > 1940) {
                    return $date;
                }
            } catch (\Throwable) {
            }
        }

        // Excel serial day number.
        if (ctype_digit($v) && (int) $v > 10000 && (int) $v < 80000) {
            return Carbon::create(1899, 12, 30)->addDays((int) $v);
        }

        return null;
    }

    private function alreadyKnown(array $d): bool
    {
        if (blank($d['last_name']) || blank($d['first_name'])) {
            return false;
        }

        return Student::query()
            ->where('establishment_id', $this->establishment->id)
            ->whereRaw('lower(last_name) = ?', [Str::lower($d['last_name'])])
            ->whereRaw('lower(first_name) = ?', [Str::lower($d['first_name'])])
            ->when($d['birth_date'], fn ($q) => $q->whereDate('birth_date', $d['birth_date']), fn ($q) => $q->whereNull('birth_date'))
            ->exists();
    }

    private function findGuardian(string $phone): ?Guardian
    {
        return Guardian::query()
            ->where('establishment_id', $this->establishment->id)
            ->whereIn('phone', Phone::variants($phone, $this->establishment->country))
            ->first();
    }
}
