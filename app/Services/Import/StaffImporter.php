<?php

namespace App\Services\Import;

use App\Models\Establishment;
use App\Models\StaffProfile;
use App\Models\User;
use App\Support\Permissions\Access;
use App\Support\Phone;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;

/**
 * Creates staff accounts from a list: one account per person across the
 * group (re-used when the e-mail is known), the role in this establishment,
 * and a teacher profile for teachers. New accounts get a temporary password,
 * returned once so the office can hand it over.
 */
class StaffImporter
{
    public const HEADERS = ['Nom complet', 'E-mail', 'Téléphone', 'Rôle', 'Matricule employé'];

    private const COLUMNS = [
        'name' => ['nom complet', 'nom', 'nom et prenoms'],
        'email' => ['e mail', 'email', 'adresse e mail'],
        'phone' => ['telephone', 'tel'],
        'role' => ['role', 'fonction', 'poste'],
        'employee_number' => ['matricule employe', 'matricule'],
    ];

    private const ROLES = [
        'direction' => Access::DIRECTOR, 'directeur' => Access::DIRECTOR, 'directrice' => Access::DIRECTOR,
        'secretariat' => Access::SECRETARY, 'secretaire' => Access::SECRETARY,
        'comptabilite' => Access::ACCOUNTANT, 'comptable' => Access::ACCOUNTANT,
        'caisse' => Access::CASHIER, 'caissier' => Access::CASHIER, 'caissiere' => Access::CASHIER,
        'enseignant' => Access::TEACHER, 'enseignante' => Access::TEACHER, 'professeur' => Access::TEACHER, 'instituteur' => Access::TEACHER, 'institutrice' => Access::TEACHER,
    ];

    public function __construct(private Establishment $establishment) {}

    public function check(array $rows): array
    {
        $out = [];
        $seen = [];

        foreach ($rows as $row) {
            $d = [];
            foreach (self::COLUMNS as $field => $aliases) {
                $d[$field] = '';
                foreach ($aliases as $a) {
                    if (array_key_exists($a, $row['values'])) {
                        $d[$field] = trim($row['values'][$a]);
                        break;
                    }
                }
            }

            $errors = [];
            $warnings = [];
            blank($d['name']) && $errors[] = '« Nom complet » est vide.';

            $d['email'] = strtolower($d['email']);
            if (! filter_var($d['email'], FILTER_VALIDATE_EMAIL)) {
                $errors[] = blank($d['email']) ? 'E-mail manquant : il sert d’identifiant.' : "E-mail invalide : « {$d['email']} ».";
            } elseif (isset($seen[$d['email']])) {
                $errors[] = "Doublon : même e-mail que la ligne {$seen[$d['email']]}.";
            }
            $seen[$d['email']] ??= $row['line'];

            $d['role'] = self::ROLES[Spreadsheet::key($d['role'])] ?? null;
            $d['role'] ?? $errors[] = 'Rôle inconnu : Direction, Secrétariat, Comptabilité, Caisse ou Enseignant.';

            $d['phone'] = Phone::normalize($d['phone'], $this->establishment->country);
            if ($d['phone'] !== null && ! Phone::isPlausible($d['phone'])) {
                $errors[] = 'Téléphone invalide.';
            }

            if ($errors === [] && User::where('email', $d['email'])->exists()) {
                $warnings[] = 'Compte existant : il est relié à cet établissement avec ce rôle.';
            }

            $out[] = ['line' => $row['line'], 'data' => $d, 'errors' => $errors, 'warnings' => $warnings];
        }

        $valid = count(array_filter($out, fn ($r) => $r['errors'] === []));
        $missing = [];
        $present = array_keys($rows[0]['values'] ?? []);
        foreach (['name' => 'Nom complet', 'email' => 'E-mail', 'role' => 'Rôle'] as $f => $label) {
            if (array_intersect(self::COLUMNS[$f], $present) === []) {
                $missing[] = $label;
            }
        }

        return ['rows' => $out, 'valid' => $valid, 'invalid' => count($out) - $valid, 'missing_columns' => $missing];
    }

    /** @return array{created: int, linked: int, credentials: list<array{name: string, email: string, password: string}>} */
    public function import(array $rows): array
    {
        $report = $this->check($rows);
        $result = ['created' => 0, 'linked' => 0, 'credentials' => []];

        DB::transaction(function () use ($report, &$result): void {
            foreach ($report['rows'] as $row) {
                if ($row['errors'] !== []) {
                    continue;
                }
                $d = $row['data'];

                $user = User::firstWhere('email', $d['email']);
                if (! $user) {
                    $password = Str::password(10, symbols: false);
                    $user = User::create(['name' => $d['name'], 'email' => $d['email'], 'phone' => $d['phone'], 'password' => $password]);
                    $result['created']++;
                    $result['credentials'][] = ['name' => $d['name'], 'email' => $d['email'], 'password' => $password];
                } else {
                    $result['linked']++;
                }

                $this->establishment->users()->syncWithoutDetaching([$user->id]);
                $user->assignRole($d['role']);

                if ($d['role'] === Access::TEACHER) {
                    $exists = StaffProfile::withoutGlobalScopes()->where(['establishment_id' => $this->establishment->id, 'user_id' => $user->id])->exists();
                    if (! $exists) {
                        (new StaffProfile)->forceFill([
                            'establishment_id' => $this->establishment->id, 'user_id' => $user->id,
                            'employee_number' => $d['employee_number'] ?: null,
                        ])->save();
                    }
                }
            }
        });

        return $result;
    }

    public static function templatePath(): string
    {
        return Spreadsheet::template(self::HEADERS, [
            ['Kokou Amouzou', 'k.amouzou@exemple.tg', '90 11 22 33', 'Enseignant', 'EMP-014'],
            ['Mawuli Akakpo', 'secretariat@exemple.tg', '91 22 33 44', 'Secrétariat', ''],
        ]);
    }
}
