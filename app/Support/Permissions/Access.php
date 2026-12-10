<?php

namespace App\Support\Permissions;

/**
 * The single source of truth for roles and what they may do.
 *
 * Permissions are named "{resource}.{ability}". Roles are global definitions,
 * but they are *granted per establishment* (spatie teams on establishment_id):
 * being director of Tokoin gives no right in Bujumbura.
 */
final class Access
{
    public const ABILITIES = ['view', 'create', 'update', 'delete'];

    public const RESOURCES = [
        'campuses', 'academic_years', 'cycles', 'levels', 'rooms', 'school_classes',
        'students', 'guardians', 'enrolments', 'users',
        // modules C to F
        'subjects', 'staff', 'teaching', 'lessons', 'attendance', 'grades', 'admissions', 'finance', 'payments', 'audit_logs',
    ];

    public const DIRECTOR = 'director';
    public const SECRETARY = 'secretary';
    public const ACCOUNTANT = 'accountant';
    public const CASHIER = 'cashier';
    public const TEACHER = 'teacher';
    public const PARENT = 'parent';
    public const STUDENT = 'student';

    public const LABELS = [
        self::DIRECTOR => 'Direction',
        self::SECRETARY => 'Secrétariat',
        self::ACCOUNTANT => 'Comptabilité',
        self::CASHIER => 'Caisse',
        self::TEACHER => 'Enseignant',
        self::PARENT => 'Parent ou tuteur',
        self::STUDENT => 'Élève ou étudiant',
    ];

    /** @return list<string> */
    public static function allPermissions(): array
    {
        $all = [];
        foreach (self::RESOURCES as $resource) {
            foreach (self::ABILITIES as $ability) {
                $all[] = "{$resource}.{$ability}";
            }
        }

        return $all;
    }

    /** @return array<string, list<string>> */
    public static function matrix(): array
    {
        $structure = ['campuses', 'academic_years', 'cycles', 'levels', 'rooms', 'school_classes'];
        $learners = ['students', 'guardians', 'enrolments'];

        $pedagogy = ['subjects', 'staff', 'teaching', 'lessons'];

        return [
            self::DIRECTOR => self::allPermissions(),
            self::SECRETARY => [
                ...self::abilities([...$structure, ...$pedagogy, 'grades', 'finance', 'payments'], ['view']),
                ...self::abilities([...$learners, 'attendance', 'admissions'], self::ABILITIES),
            ],
            self::ACCOUNTANT => [
                ...self::abilities([...$learners, 'school_classes', 'admissions'], ['view']),
                ...self::abilities(['finance', 'payments'], ['view', 'create', 'update']),
            ],
            // Takes money and slips; only accounting imports the statement that confirms them.
            self::CASHIER => [
                ...self::abilities(['students', 'enrolments', 'school_classes', 'finance'], ['view']),
                ...self::abilities(['payments'], ['view', 'create']),
            ],
            self::TEACHER => [
                ...self::abilities(['school_classes', 'students', 'subjects', 'teaching'], ['view']),
                ...self::abilities(['lessons', 'attendance', 'grades'], ['view', 'create', 'update']),
            ],
            self::PARENT => [],
            self::STUDENT => [],
        ];
    }

    /** Roles that may sign in to the back-office. */
    public const STAFF_ROLES = [self::DIRECTOR, self::SECRETARY, self::ACCOUNTANT, self::CASHIER, self::TEACHER];

    /** @return list<string> */
    private static function abilities(array $resources, array $abilities): array
    {
        $out = [];
        foreach ($resources as $r) {
            foreach ($abilities as $a) {
                $out[] = "{$r}.{$a}";
            }
        }

        return $out;
    }
}
