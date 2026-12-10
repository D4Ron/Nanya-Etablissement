<?php

namespace Database\Seeders;

use App\Enums\AdmissionStatus;
use App\Enums\AssessmentType;
use App\Enums\AttendanceStatus;
use App\Enums\CycleType;
use App\Enums\EnrolmentStatus;
use App\Enums\Gender;
use App\Enums\GuardianRelationship;
use App\Enums\PaymentMethod;
use App\Enums\SkillDomain;
use App\Enums\SkillLevel;
use App\Enums\StaffPosition;
use App\Models\AcademicPeriod;
use App\Models\AcademicYear;
use App\Models\AdmissionApplication;
use App\Models\Assessment;
use App\Models\AttendanceRecord;
use App\Models\BankSlip;
use App\Models\CurriculumEntry;
use App\Models\Cycle;
use App\Models\Enrolment;
use App\Models\Establishment;
use App\Models\Faculty;
use App\Models\FeeItem;
use App\Models\Grade;
use App\Models\Guardian;
use App\Models\Level;
use App\Models\LessonLog;
use App\Models\RequiredDocument;
use App\Models\SchoolClass;
use App\Models\SkillRecord;
use App\Models\StaffProfile;
use App\Models\Student;
use App\Models\Subject;
use App\Models\TeachingAssignment;
use App\Models\TimetableSlot;
use App\Models\User;
use App\Services\Billing\BillingService;
use App\Support\Permissions\Access;
use App\Support\Tenancy\TenantContext;
use Illuminate\Database\Seeder;
use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\DB;

/**
 * Modules C to F demo data: teachers, timetables, lesson logs, grades,
 * attendance, fees and payments, admissions, and the portal accounts.
 * Fictitious throughout; deterministic (seeded random).
 */
class SchoolLifeSeeder extends Seeder
{
    /** Hour grid used for timetables: [start, end]. Wednesday afternoon is free. */
    private const HOURS = [['07:00', '08:00'], ['08:00', '09:00'], ['09:15', '10:15'], ['10:15', '11:15'], ['11:15', '12:15'], ['15:00', '16:00'], ['16:00', '17:00']];

    private const FIRST = ['F' => ['Abla', 'Adjoa', 'Akouvi', 'Ayaba', 'Dédé', 'Edem', 'Elom', 'Enyonam', 'Kafui', 'Mawuéna', 'Sélom', 'Yawa', 'Dzifa', 'Esinam', 'Akpéné'],
        'M' => ['Komlan', 'Kossivi', 'Koffi', 'Kodjovi', 'Mensah', 'Yaovi', 'Elikem', 'Dodzi', 'Sitsofe', 'Kwami', 'Messan', 'Atsu', 'Fafa', 'Senyo', 'Kokouvi']];
    private const LAST = ['Agbodjan', 'Amegah', 'Akakpo', 'Kuévidjen', 'Tsogbé', 'Adzoh', 'Ahiadzro', 'Kpélly', 'Sodji', 'Djossou', 'Ayivi', 'Gbadoé', 'Atayi', 'Hounkpati', 'Klutsé', 'Wilson', 'Tété', 'Nyuiadzi'];

    private array $teacherBusy = [];

    public function run(): void
    {
        mt_srand(2027);

        $tokoin = Establishment::where('slug', 'tokoin')->firstOrFail();
        $bujumbura = Establishment::where('slug', 'bujumbura')->firstOrFail();

        // One transaction: SQLite otherwise syncs to disk after every insert.
        DB::transaction(function () use ($tokoin, $bujumbura) {
            app(TenantContext::class)->run($tokoin, fn () => $this->school($tokoin));
            app(TenantContext::class)->run($bujumbura, fn () => $this->university($bujumbura));
        });
    }

    // ------------------------------------------------------------------ Tokoin
    private function school(Establishment $e): void
    {
        $year = AcademicYear::where('is_current', true)->first();
        $t1 = AcademicPeriod::where('academic_year_id', $year->id)->where('position', 1)->first();
        $classes = SchoolClass::with('level.cycle')->get()->keyBy('name');

        // More pupils, so classes, ranks and averages look real.
        foreach (['3ème A' => 18, '4ème B' => 10, '1ère C' => 8, 'Terminale D' => 8, 'CE1 A' => 10, 'CM2 A' => 10, 'MS A' => 7] as $name => $count) {
            $born = ['3ème A' => 2011, '4ème B' => 2012, '1ère C' => 2009, 'Terminale D' => 2008, 'CE1 A' => 2018, 'CM2 A' => 2014, 'MS A' => 2022][$name];
            for ($i = 0; $i < $count; $i++) {
                $this->pupil($classes[$name], $born, 'Lomé', '+228 9');
            }
        }

        // Subjects and curriculum.
        $subjects = collect([
            'Mathématiques' => 'MATH', 'Français' => 'FR', 'Anglais' => 'ANG', 'Histoire-Géographie' => 'HG',
            'Sciences de la vie et de la Terre' => 'SVT', 'Physique-Chimie' => 'PC', 'Éducation physique' => 'EPS',
            'Philosophie' => 'PHILO', 'Éveil scientifique' => 'EVS', 'Éducation civique et morale' => 'ECM',
        ])->map(fn ($code, $name) => Subject::create(['name' => $name, 'code' => $code]));

        $secondary = [
            // subject => [coef collège, coef 1ère C, coef Terminale D, hours]
            'Mathématiques' => [3, 5, 4, 5], 'Français' => [3, 3, 2, 5], 'Anglais' => [2, 2, 2, 3], 'Histoire-Géographie' => [2, 2, 2, 3],
            'Sciences de la vie et de la Terre' => [2, 2, 4, 2], 'Physique-Chimie' => [2, 4, 4, 2], 'Éducation physique' => [1, 1, 1, 2], 'Philosophie' => [0, 2, 2, 2],
        ];
        $primary = ['Mathématiques' => [3, 6], 'Français' => [3, 7], 'Éveil scientifique' => [2, 3], 'Éducation civique et morale' => [1, 2], 'Éducation physique' => [1, 2]];

        foreach (Level::with('cycle')->get() as $level) {
            $type = $level->cycle->type;
            if (in_array($type, [CycleType::LowerSecondary, CycleType::UpperSecondary], true)) {
                $column = $type === CycleType::LowerSecondary ? 0 : ($level->name === 'Terminale' ? 2 : 1);
                foreach ($secondary as $subject => $row) {
                    if ($row[$column] > 0) {
                        CurriculumEntry::create(['level_id' => $level->id, 'subject_id' => $subjects[$subject]->id, 'coefficient' => $row[$column], 'weekly_hours' => $row[3]]);
                    }
                }
            } elseif ($type === CycleType::Primary) {
                foreach ($primary as $subject => [$coef, $hours]) {
                    CurriculumEntry::create(['level_id' => $level->id, 'subject_id' => $subjects[$subject]->id, 'coefficient' => $coef, 'weekly_hours' => $hours]);
                }
            }
        }

        // Teachers (Kokou Amouzou already has an account).
        $teachers = [];
        foreach ([
            ['Kokou Amouzou', 'k.amouzou@nanya.test', ['Mathématiques'], 'CAPES Mathématiques', StaffPosition::Teacher],
            ['Abla Sossou', 'a.sossou@nanya.test', ['Français'], 'Maîtrise de Lettres modernes', StaffPosition::Teacher],
            ['John Attoh', 'j.attoh@nanya.test', ['Anglais'], 'Licence d’anglais', StaffPosition::Teacher],
            ['Komla Tetteh', 'k.tetteh@nanya.test', ['Histoire-Géographie', 'Éducation civique et morale'], 'Maîtrise d’histoire', StaffPosition::Teacher],
            ['Yawa Akakpo', 'y.akakpo@nanya.test', ['Sciences de la vie et de la Terre'], 'DEA de biologie', StaffPosition::Teacher],
            ['Edem Kuevi', 'e.kuevi@nanya.test', ['Physique-Chimie'], 'CAPES Physique-Chimie', StaffPosition::Teacher],
            ['Folly Ayité', 'f.ayite@nanya.test', ['Éducation physique'], 'Brevet INJS', StaffPosition::Teacher],
            ['Brice Lawson', 'b.lawson@nanya.test', ['Philosophie'], 'Maîtrise de philosophie', StaffPosition::Teacher],
            ['Akpéné Ahadji', 'a.ahadji@nanya.test', ['Mathématiques', 'Français', 'Éveil scientifique', 'Éducation civique et morale'], 'CEAP', StaffPosition::Teacher],
            ['Sitsofe Kpodo', 's.kpodo@nanya.test', ['Mathématiques', 'Français', 'Éveil scientifique'], 'CEAP', StaffPosition::Teacher],
            ['Délali Fiagan', 'd.fiagan@nanya.test', [], 'CAP petite enfance', StaffPosition::Educator],
        ] as $i => [$name, $email, $teaches, $diploma, $position]) {
            $teachers[$name] = $this->teacher($e, $name, $email, $teaches, $diploma, $position, $subjects, 'NY-AG-'.str_pad($i + 1, 3, '0', STR_PAD_LEFT));
        }

        // Who teaches what.
        $plan = [
            '4ème B' => 'secondary', '3ème A' => 'secondary', '1ère C' => 'secondary', 'Terminale D' => 'secondary',
            'CE1 A' => 'Sitsofe Kpodo', 'CM2 A' => 'Akpéné Ahadji',
        ];
        $bySubject = ['Mathématiques' => 'Kokou Amouzou', 'Français' => 'Abla Sossou', 'Anglais' => 'John Attoh', 'Histoire-Géographie' => 'Komla Tetteh',
            'Sciences de la vie et de la Terre' => 'Yawa Akakpo', 'Physique-Chimie' => 'Edem Kuevi', 'Éducation physique' => 'Folly Ayité', 'Philosophie' => 'Brice Lawson'];

        foreach ($plan as $className => $who) {
            $class = $classes[$className];
            foreach (CurriculumEntry::where('level_id', $class->level_id)->with('subject')->get() as $entry) {
                $teacherName = $who === 'secondary' ? $bySubject[$entry->subject->name] : ($entry->subject->name === 'Éducation physique' ? 'Folly Ayité' : $who);
                TeachingAssignment::create([
                    'school_class_id' => $class->id, 'subject_id' => $entry->subject_id,
                    'staff_profile_id' => $teachers[$teacherName]->id, 'weekly_hours' => $entry->weekly_hours,
                ]);
            }
            $this->timetable($class);
        }

        // Lesson log, assessments and grades for the first term.
        foreach ($plan as $className => $who) {
            $class = $classes[$className];
            foreach ($class->assignments()->with(['subject', 'teacher'])->get() as $assignment) {
                $this->lessonLog($assignment);
                $this->assessments($assignment, $t1);
            }
        }

        // Preschool follow-up.
        $this->skills($classes['MS A'], $t1);

        // Roll call over the last two weeks.
        foreach ($classes as $class) {
            $this->attendance($class);
        }

        // Fees, invoices and payments.
        $this->fees($year);
        $this->billing();

        // Applications for the current year.
        $this->admissions($year);

        // Portal accounts.
        $parent = User::create(['name' => 'Kodjo Mensah', 'email' => 'parent@nanya.test', 'password' => 'password']);
        Guardian::where('first_name', 'Kodjo')->where('last_name', 'Mensah')->update(['user_id' => $parent->id, 'email' => 'parent@nanya.test']);

        $pupil = User::create(['name' => 'Akossiwa Mensah', 'email' => 'eleve@nanya.test', 'password' => 'password']);
        Student::where('first_name', 'Akossiwa')->update(['user_id' => $pupil->id]);
    }

    // ------------------------------------------------------------------ Bujumbura
    private function university(Establishment $e): void
    {
        $year = AcademicYear::where('is_current', true)->first();
        $s1 = AcademicPeriod::where('academic_year_id', $year->id)->where('position', 1)->first();
        $l3 = SchoolClass::where('name', 'L3 Droit privé')->first();

        for ($i = 0; $i < 14; $i++) {
            $this->pupil($l3, 2003, 'Bujumbura', '+257 7', ['Aline', 'Belyse', 'Divine', 'Grâce', 'Nadège'], ['Arsène', 'Bosco', 'Eric', 'Fabrice', 'Olivier'],
                ['Nkurunziza', 'Hakizimana', 'Irakoze', 'Ndikumana', 'Niyongabo', 'Bigirimana', 'Ntahomvukiye', 'Kwizera']);
        }

        $teacher = $this->teacher($e, 'Pr Désiré Manirakiza', 'd.manirakiza@nanya.test', [], 'Doctorat en droit', StaffPosition::Teacher, collect(), 'NB-ENS-001');
        foreach ([['Droit des obligations', 'DOB', 6, 4], ['Droit commercial', 'DCO', 5, 3], ['Procédure civile', 'PCI', 4, 3], ['Anglais juridique', 'ANJ', 2, 2]] as [$name, $code, $credits, $hours]) {
            $subject = Subject::create(['name' => $name, 'code' => $code]);
            CurriculumEntry::create(['level_id' => $l3->level_id, 'subject_id' => $subject->id, 'coefficient' => $credits, 'credits' => $credits, 'weekly_hours' => $hours]);
            $teacher->subjects()->attach($subject);
            $assignment = TeachingAssignment::create(['school_class_id' => $l3->id, 'subject_id' => $subject->id, 'staff_profile_id' => $teacher->id, 'weekly_hours' => $hours]);
            $this->assessments($assignment->load('subject', 'teacher'), $s1, university: true);
        }
        $this->timetable($l3);

        $this->universityLife($e, $year, $l3);

        $student = User::create(['name' => 'Ange Niyonzima', 'email' => 'etudiant@nanya.test', 'password' => 'password']);
        Student::where('first_name', 'Ange')->update(['user_id' => $student->id]);
    }

    /** Faculties, fees per programme, bank slips, documents: what is specific to a university. */
    private function universityLife(Establishment $e, AcademicYear $year, SchoolClass $l3): void
    {
        $programmes = [];
        foreach ([
            ['Faculté de Droit', 'FD', false, ['Droit privé' => ['Droit privé', 'Droit des affaires'], 'Droit public' => ['Droit public']]],
            ['Faculté des Sciences économiques et de gestion', 'FSEG', false, ['Économie' => ['Économie politique'], 'Gestion' => ['Comptabilité et audit', 'Gestion des entreprises']]],
            ['Institut des Sciences de la santé', 'ISS', true, ['Soins infirmiers' => ['Soins infirmiers']]],
        ] as [$name, $code, $affiliated, $departments]) {
            $faculty = Faculty::create(['name' => $name, 'code' => $code, 'is_affiliated' => $affiliated]);
            foreach ($departments as $department => $names) {
                $d = $faculty->departments()->create(['name' => $department]);
                foreach ($names as $programme) {
                    $programmes[$programme] = $d->programmes()->create(['name' => $programme]);
                }
            }
        }
        $l3->update(['programme_id' => $programmes['Droit privé']->id]);
        $m1 = SchoolClass::where('name', 'M1 Économie')->first();
        $m1->update(['programme_id' => $programmes['Économie politique']->id]);

        foreach (['Droit privé' => [275000, 150000, 75000], 'Économie politique' => [300000, 200000, 100000]] as $programme => $amounts) {
            foreach ([['1re tranche', '2026-10-05'], ['2e tranche', '2027-01-15'], ['3e tranche', '2027-04-30']] as $i => [$label, $due]) {
                FeeItem::create(['academic_year_id' => $year->id, 'programme_id' => $programmes[$programme]->id, 'name' => "Minerval — {$label}",
                    'amount' => $amounts[$i], 'due_on' => $due, 'decision_ref' => 'Décision rectorale n° 12/2026']);
            }
        }

        foreach (Student::all() as $s) {
            $s->update(['phone' => '+257 7'.mt_rand(0, 9).' '.mt_rand(10, 99).' '.mt_rand(10, 99).' '.mt_rand(10, 99)]);
        }
        StaffProfile::first()->update(['contract_type' => 'part_time']);

        $billing = app(BillingService::class);
        $invoices = Enrolment::with('student')->get()->map(fn ($enrolment) => $billing->invoiceFor($enrolment));
        $ange = $invoices->first(fn ($i) => $i->student->first_name === 'Ange');
        [$one, $two, $three] = $invoices->reject(fn ($i) => $i->is($ange))->values()->all();

        // Two genuine slips, one with the wrong amount, one the bank never saw (see docs/exemples).
        foreach ([[$ange, 'BV-2026-10481', 300000, '2026-10-05'], [$one, 'BV 2026 10533', 200000, '2026-10-12'],
            [$two, 'BV-2026-11877', 150000, '2026-11-30'], [$three, 'BV-2026-99999', 275000, '2026-10-20']] as [$invoice, $reference, $amount, $date]) {
            BankSlip::create(['invoice_id' => $invoice->id, 'bank' => 'Banque A', 'reference' => $reference, 'amount' => $amount, 'paid_on' => $date]);
        }

        $cycle = Cycle::first();
        foreach (['Diplôme ou attestation de réussite', 'Extrait d’acte de naissance', 'Copie de la carte d’identité'] as $name) {
            RequiredDocument::create(['cycle_id' => $cycle->id, 'name' => $name]);
        }
        RequiredDocument::create(['cycle_id' => $cycle->id, 'name' => 'Photos d’identité', 'is_mandatory' => false]);
        AdmissionApplication::create(['academic_year_id' => $year->id, 'level_id' => $l3->level_id, 'first_name' => 'Diane', 'last_name' => 'Irakoze', 'gender' => 'F',
            'birth_date' => '2005-02-18', 'phone' => '+257 79 00 00 00', 'status' => AdmissionStatus::Accepted]);

        foreach ([['Comptabilité Bujumbura', 'comptabilite.bujumbura@nanya.test', Access::ACCOUNTANT], ['Caisse Bujumbura', 'caisse.bujumbura@nanya.test', Access::CASHIER]] as [$name, $email, $role]) {
            $user = User::create(['name' => $name, 'email' => $email, 'password' => 'password']);
            $user->establishments()->attach($e);
            $user->assignRole($role);
        }
    }

    // ------------------------------------------------------------------ helpers
    private function pupil(SchoolClass $class, int $born, string $city, string $phone, ?array $girls = null, ?array $boys = null, ?array $last = null): Student
    {
        $gender = mt_rand(0, 1) ? 'F' : 'M';
        $first = $gender === 'F' ? ($girls ?? self::FIRST['F']) : ($boys ?? self::FIRST['M']);
        $lastNames = $last ?? self::LAST;
        $lastName = $lastNames[mt_rand(0, count($lastNames) - 1)];

        $student = Student::create([
            'first_name' => $first[mt_rand(0, count($first) - 1)], 'last_name' => $lastName, 'gender' => Gender::from($gender),
            'birth_date' => Carbon::create($born, mt_rand(1, 12), mt_rand(1, 28)), 'birth_place' => $city, 'nationality' => $city === 'Lomé' ? 'TG' : 'BI',
        ]);
        $guardian = Guardian::create([
            'first_name' => self::FIRST[mt_rand(0, 1) ? 'F' : 'M'][mt_rand(0, 14)], 'last_name' => $lastName,
            'phone' => $phone.mt_rand(0, 9).' '.mt_rand(10, 99).' '.mt_rand(10, 99).' '.mt_rand(10, 99),
            'profession' => ['Enseignant', 'Commerçante', 'Fonctionnaire', 'Infirmière', 'Mécanicien', 'Couturière', 'Comptable'][mt_rand(0, 6)],
        ]);
        $student->guardians()->attach($guardian, ['relationship' => mt_rand(0, 1) ? GuardianRelationship::Father : GuardianRelationship::Mother, 'is_primary_contact' => true, 'is_payer' => true]);
        Enrolment::create(['student_id' => $student->id, 'school_class_id' => $class->id, 'enrolled_on' => Carbon::parse('2026-08-25')->addDays(mt_rand(0, 12))]);

        return $student;
    }

    private function teacher(Establishment $e, string $name, string $email, array $teaches, string $diploma, StaffPosition $position, $subjects, string $number): StaffProfile
    {
        $user = User::firstOrCreate(['email' => $email], ['name' => $name, 'password' => 'password', 'phone' => '+228 9'.mt_rand(0, 9).' '.mt_rand(10, 99).' '.mt_rand(10, 99).' '.mt_rand(10, 99)]);
        $user->establishments()->syncWithoutDetaching($e);
        if (! $user->hasRole(Access::TEACHER)) {
            $user->assignRole(Access::TEACHER);
        }

        $profile = StaffProfile::create([
            'user_id' => $user->id, 'position' => $position, 'employee_number' => $number, 'qualification' => $diploma,
            'hired_on' => Carbon::create(mt_rand(2012, 2024), 9, 1), 'max_weekly_hours' => $position === StaffPosition::Teacher ? 24 : null,
        ]);
        $profile->subjects()->attach(collect($teaches)->map(fn ($s) => $subjects[$s]->id)->all());

        return $profile;
    }

    /** Fills the class week hour by hour, never booking a teacher twice. */
    private function timetable(SchoolClass $class): void
    {
        $queue = [];
        $assignments = $class->assignments()->get();
        $max = (int) $assignments->max('weekly_hours');
        for ($round = 0; $round < $max; $round++) {
            foreach ($assignments as $a) {
                if ($round < (int) $a->weekly_hours) {
                    $queue[] = $a;
                }
            }
        }

        $cells = [];
        foreach ([1, 2, 3, 4, 5] as $day) {
            foreach (self::HOURS as $h => $hours) {
                if (! ($day === 3 && $h >= 5)) {
                    $cells[] = [$day, $hours];
                }
            }
        }
        // Spread the start so every class does not open with the same teacher.
        $offset = $class->id % 5;
        $cells = array_merge(array_slice($cells, $offset * 7), array_slice($cells, 0, $offset * 7));

        foreach ($cells as [$day, [$start, $end]]) {
            if (! $queue) {
                break;
            }
            foreach ($queue as $i => $a) {
                $key = "{$a->staff_profile_id}-{$day}-{$start}";
                if (! isset($this->teacherBusy[$key])) {
                    TimetableSlot::create(['teaching_assignment_id' => $a->id, 'room_id' => $class->room_id, 'weekday' => $day, 'starts_at' => $start, 'ends_at' => $end]);
                    $this->teacherBusy[$key] = true;
                    array_splice($queue, $i, 1);

                    break;
                }
            }
        }
    }

    private function lessonLog(TeachingAssignment $a): void
    {
        $topics = [
            'Mathématiques' => ['Théorème de Thalès', 'Équations du premier degré', 'Fractions et proportions', 'Statistiques : moyenne et médiane', 'Calcul littéral'],
            'Français' => ['Le récit au passé simple', 'Étude de texte : Le Pagne noir', 'Les propositions subordonnées', 'Rédaction : le portrait', 'L’argumentation'],
            'Anglais' => ['Present perfect', 'Reading: market day in Lomé', 'Describing people', 'Writing a letter'],
            'Histoire-Géographie' => ['Le Togo sous mandat', 'Les climats d’Afrique de l’Ouest', 'La décolonisation', 'Le port autonome de Lomé'],
            'Sciences de la vie et de la Terre' => ['La cellule', 'La digestion', 'Le paludisme et sa prévention', 'Les roches du Togo'],
            'Physique-Chimie' => ['Circuits électriques', 'Masse et volume', 'Les mélanges', 'Les forces'],
            'Éducation physique' => ['Endurance', 'Handball : passes', 'Saut en longueur'],
            'Philosophie' => ['Qu’est-ce que la conscience ?', 'Le travail', 'La liberté'],
        ];
        $list = $topics[$a->subject->name] ?? ['Leçon du jour', 'Exercices', 'Révision'];
        $author = $a->teacher?->user_id;

        foreach ([20, 13, 6, 1] as $k => $daysAgo) {
            $day = today()->subDays($daysAgo);
            if ($day->isWeekend()) {
                $day = $day->previousWeekday();
            }
            $homework = $k >= 2 && mt_rand(0, 1) ? ['Exercices 3 à 6 page 42', 'Apprendre la leçon', 'Rédiger un paragraphe de 10 lignes', 'Fiche d’exercices n°'.mt_rand(2, 9)][mt_rand(0, 3)] : null;
            LessonLog::create([
                'teaching_assignment_id' => $a->id, 'taught_on' => $day, 'title' => $list[$k % count($list)],
                'content' => 'Rappel du cours précédent, présentation de la notion, exemples au tableau et exercices d’application.',
                'homework' => $homework, 'homework_due_on' => $homework ? today()->addWeekdays(mt_rand(1, 5)) : null, 'author_id' => $author,
            ]);
        }
    }

    private function assessments(TeachingAssignment $a, AcademicPeriod $period, bool $university = false): void
    {
        $students = $a->schoolClass->students();
        $set = $university
            ? [['Contrôle continu', AssessmentType::Quiz, '2026-11-13', 1, true], ['Partiel', AssessmentType::Exam, '2026-12-04', 2, true]]
            : [['Devoir n°1', AssessmentType::Homework, '2026-10-09', 1, true], ['Interrogation', AssessmentType::Quiz, '2026-10-30', 1, true],
                ['Composition du 1er trimestre', AssessmentType::Exam, '2026-11-27', 2, true], ['Devoir n°2', AssessmentType::Homework, '2026-12-04', 1, false]];

        foreach ($set as [$title, $type, $date, $weight, $published]) {
            $assessment = Assessment::create([
                'teaching_assignment_id' => $a->id, 'academic_period_id' => $period->id, 'title' => $title, 'type' => $type,
                'held_on' => $date, 'max_score' => 20, 'weight' => $weight, 'published_at' => $published ? Carbon::parse($date)->addDays(6) : null,
            ]);

            foreach ($students as $i => $student) {
                // Last homework: about half corrected so far.
                if (! $published && $i % 2) {
                    continue;
                }
                $ability = 6 + (crc32($student->matricule) % 1100) / 100;  // stable per pupil, 6–17
                $absent = mt_rand(1, 40) === 1;
                $score = max(0, min(20, round(($ability + mt_rand(-30, 30) / 10) * 4) / 4));
                Grade::create(['assessment_id' => $assessment->id, 'student_id' => $student->id, 'score' => $absent ? null : $score, 'is_absent' => $absent]);
            }
        }
    }

    private function skills(SchoolClass $class, AcademicPeriod $period): void
    {
        $skills = [
            [SkillDomain::Language, 'S’exprime par des phrases complètes'], [SkillDomain::Language, 'Reconnaît son prénom écrit'],
            [SkillDomain::Motor, 'Tient correctement son crayon'], [SkillDomain::Motor, 'Découpe en suivant un trait'],
            [SkillDomain::Social, 'Partage le matériel avec ses camarades'], [SkillDomain::Discovery, 'Compte jusqu’à 10'],
            [SkillDomain::Arts, 'Chante une comptine en entier'],
        ];
        $levels = [SkillLevel::Acquired, SkillLevel::Acquired, SkillLevel::InProgress, SkillLevel::InProgress, SkillLevel::NotYet];

        foreach ($class->students() as $child) {
            foreach ($skills as [$domain, $skill]) {
                SkillRecord::create(['student_id' => $child->id, 'academic_period_id' => $period->id, 'domain' => $domain, 'skill' => $skill,
                    'level' => $levels[mt_rand(0, 4)], 'comment' => mt_rand(0, 4) ? null : 'Beaux progrès depuis la rentrée.']);
            }
        }
    }

    private function attendance(SchoolClass $class): void
    {
        $recorder = User::where('email', 'secretariat@nanya.test')->value('id');

        for ($d = 10; $d >= 1; $d--) {
            $date = today()->subDays($d);
            if ($date->isWeekend()) {
                continue;
            }
            foreach ($class->students() as $student) {
                $roll = mt_rand(1, 100);
                $status = $roll <= 3 ? AttendanceStatus::Absent : ($roll <= 6 ? AttendanceStatus::Late : AttendanceStatus::Present);
                $justified = $status === AttendanceStatus::Absent && mt_rand(0, 1);
                AttendanceRecord::create([
                    'student_id' => $student->id, 'school_class_id' => $class->id, 'date' => $date, 'status' => $justified ? AttendanceStatus::Excused : $status,
                    'minutes_late' => $status === AttendanceStatus::Late ? [5, 10, 15, 20, 30][mt_rand(0, 4)] : null,
                    'is_justified' => $justified, 'reason' => $justified ? ['Certificat médical', 'Décès dans la famille', 'Paludisme'][mt_rand(0, 2)] : null,
                    'recorded_by' => $recorder,
                ]);
            }
        }
    }

    private function fees(AcademicYear $year): void
    {
        FeeItem::create(['academic_year_id' => $year->id, 'name' => 'Frais d’inscription', 'amount' => 25000, 'due_on' => '2026-09-07']);
        FeeItem::create(['academic_year_id' => $year->id, 'name' => 'Assurance scolaire', 'amount' => 3500, 'due_on' => '2026-09-07']);
        FeeItem::create(['academic_year_id' => $year->id, 'name' => 'Tenue de sport', 'amount' => 7500, 'is_mandatory' => false]);

        $tranche = [CycleType::Preschool->value => 45000, CycleType::Primary->value => 50000, CycleType::LowerSecondary->value => 65000, CycleType::UpperSecondary->value => 75000];
        foreach (Level::with('cycle')->get() as $level) {
            foreach ([['1re tranche', '2026-10-05'], ['2e tranche', '2027-01-11'], ['3e tranche', '2027-04-12']] as [$label, $due]) {
                FeeItem::create(['academic_year_id' => $year->id, 'level_id' => $level->id, 'name' => "Scolarité — {$label}", 'amount' => $tranche[$level->cycle->type->value], 'due_on' => $due]);
            }
        }
    }

    private function billing(): void
    {
        $billing = app(BillingService::class);
        $enrolments = Enrolment::where('status', EnrolmentStatus::Active)->with('student.guardians')->get();

        foreach ($enrolments as $i => $enrolment) {
            $invoice = $billing->invoiceFor($enrolment);
            $payer = $enrolment->student->guardians->first()?->full_name;
            $profile = $i % 7;  // most families up to date, some behind, one paid in full

            $plan = match ($profile) {
                0 => [[$invoice->total, '2026-09-02']],
                1, 2 => [[28500, '2026-09-04']],
                3 => [[28500, '2026-09-05'], [20000, '2026-10-20']],
                default => [[28500, '2026-09-03'], [$invoice->lines->first(fn ($line) => str_starts_with($line->label, 'Scolarité'))?->amount ?? 0, '2026-10-0'.mt_rand(1, 9)]],
            };

            foreach ($plan as [$amount, $date]) {
                $amount = min($amount, $invoice->fresh()->balance);
                if ($amount <= 0) {
                    continue;
                }
                $method = [PaymentMethod::Cash, PaymentMethod::MobileMoney, PaymentMethod::MobileMoney, PaymentMethod::BankTransfer][mt_rand(0, 3)];
                $billing->recordPayment($invoice->fresh(), (float) $amount, $method,
                    $method === PaymentMethod::MobileMoney ? 'TMX'.mt_rand(100000000, 999999999) : ($method === PaymentMethod::BankTransfer ? 'VIR-'.mt_rand(10000, 99999) : null),
                    $payer, $date);
            }
        }
    }

    private function admissions(AcademicYear $year): void
    {
        $levels = Level::pluck('id', 'name');
        foreach ([
            ['Kafui', 'Amegah', 'F', '2014-02-11', 'CM2', 'École primaire publique de Bè', AdmissionStatus::Submitted, null],
            ['Senyo', 'Djossou', 'M', '2011-06-23', '3ème', 'CEG Tokoin', AdmissionStatus::UnderReview, null],
            ['Elom', 'Ayivi', 'F', '2008-12-30', 'Terminale', 'Lycée de Tokoin', AdmissionStatus::TestScheduled, null],
            ['Kwami', 'Tété', 'M', '2012-04-19', '4ème', 'Collège Saint-Joseph', AdmissionStatus::Accepted, 14.5],
            ['Dzifa', 'Klutsé', 'F', '2009-08-08', 'Première', 'Lycée d’Agoè', AdmissionStatus::Waitlisted, 11],
            ['Atsu', 'Gbadoé', 'M', '2011-01-27', '3ème', 'CEG Bè-Kpota', AdmissionStatus::Rejected, 6.5],
        ] as [$first, $last, $gender, $birth, $level, $school, $status, $score]) {
            AdmissionApplication::create([
                'academic_year_id' => $year->id, 'level_id' => $levels[$level], 'first_name' => $first, 'last_name' => $last, 'gender' => $gender,
                'birth_date' => $birth, 'previous_school' => $school, 'guardian_name' => self::FIRST['M'][mt_rand(0, 14)].' '.$last,
                'guardian_phone' => '+228 9'.mt_rand(0, 9).' '.mt_rand(10, 99).' '.mt_rand(10, 99).' '.mt_rand(10, 99),
                'guardian_relationship' => 'father', 'status' => $status,
                'test_on' => $score !== null || $status === AdmissionStatus::TestScheduled ? today()->addDays($status === AdmissionStatus::TestScheduled ? 5 : -12) : null,
                'test_score' => $score,
            ]);
        }
    }
}
