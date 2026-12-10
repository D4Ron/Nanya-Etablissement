<?php

namespace Database\Seeders;

use App\Enums\CycleType;
use App\Enums\Gender;
use App\Enums\GuardianRelationship;
use App\Enums\PeriodType;
use App\Enums\RoomType;
use App\Models\AcademicYear;
use App\Models\Campus;
use App\Models\Country;
use App\Models\Cycle;
use App\Models\Enrolment;
use App\Models\Establishment;
use App\Models\Guardian;
use App\Models\Room;
use App\Models\SchoolClass;
use App\Models\SchoolGroup;
use App\Models\Student;
use App\Models\User;
use App\Support\Permissions\Access;
use App\Support\Tenancy\TenantContext;
use Illuminate\Database\Seeder;
use Illuminate\Support\Carbon;

/**
 * Demo data — entirely fictitious. Accounts all use the password "password".
 */
class DatabaseSeeder extends Seeder
{
    public function run(): void
    {
        $this->call(RolesAndPermissionsSeeder::class);

        $togo = Country::create(['code' => 'TG', 'name' => 'Togo', 'currency_code' => 'XOF', 'currency_symbol' => 'FCFA', 'phone_prefix' => '+228', 'timezone' => 'Africa/Lome']);
        $burundi = Country::create(['code' => 'BI', 'name' => 'Burundi', 'currency_code' => 'BIF', 'currency_symbol' => 'FBu', 'phone_prefix' => '+257', 'timezone' => 'Africa/Bujumbura']);
        $group = SchoolGroup::create(['name' => 'Groupe Nanya', 'slug' => 'groupe-nanya']);

        $tokoin = Establishment::create(['school_group_id' => $group->id, 'country_id' => $togo->id, 'name' => 'Groupe Scolaire Nanya — Tokoin', 'short_name' => 'Nanya Tokoin', 'slug' => 'tokoin', 'matricule_prefix' => 'NY', 'city' => 'Lomé']);
        $bujumbura = Establishment::create(['school_group_id' => $group->id, 'country_id' => $burundi->id, 'name' => 'Université Nanya — Bujumbura', 'short_name' => 'Université Nanya', 'slug' => 'bujumbura', 'matricule_prefix' => 'NB', 'city' => 'Bujumbura']);

        $this->school($tokoin);
        $this->university($bujumbura);

        // Accounts
        User::create(['name' => 'Administrateur du groupe', 'email' => 'admin@nanya.test', 'password' => 'password'])
            ->forceFill(['is_super_admin' => true])->save();

        $this->staff($tokoin, 'Afi Dogbé', 'direction@nanya.test', Access::DIRECTOR);
        $this->staff($tokoin, 'Rachid Tcha-Gnim', 'secretariat@nanya.test', Access::SECRETARY);
        $this->staff($tokoin, 'Mawuena Amouzou', 'comptabilite@nanya.test', Access::ACCOUNTANT);
        $this->staff($tokoin, 'Kokou Amouzou', 'k.amouzou@nanya.test', Access::TEACHER);
        $this->staff($bujumbura, 'Jean-Paul Bizimana', 'direction.bujumbura@nanya.test', Access::DIRECTOR);

        $this->call(SchoolLifeSeeder::class);
    }

    private function staff(Establishment $e, string $name, string $email, string $role): void
    {
        $user = User::firstOrCreate(['email' => $email], ['name' => $name, 'password' => 'password']);
        $user->establishments()->syncWithoutDetaching($e);

        app(TenantContext::class)->run($e, fn () => $user->assignRole($role));
    }

    private function school(Establishment $e): void
    {
        app(TenantContext::class)->run($e, function () {
            $campus = Campus::create(['name' => 'Tokoin', 'code' => 'TOK', 'city' => 'Lomé', 'is_main' => true]);
            Campus::create(['name' => 'Agoè-Nyivé', 'code' => 'AGO', 'city' => 'Lomé']);

            $year = AcademicYear::create(['name' => '2026 – 2027', 'starts_on' => '2026-09-07', 'ends_on' => '2027-07-03', 'is_current' => true]);
            foreach ([['Trimestre 1', '2026-09-07', '2026-12-18'], ['Trimestre 2', '2027-01-04', '2027-03-26'], ['Trimestre 3', '2027-04-12', '2027-07-03']] as $i => [$n, $s, $f]) {
                $year->periods()->create(['type' => PeriodType::Trimester, 'position' => $i + 1, 'name' => $n, 'starts_on' => $s, 'ends_on' => $f]);
            }

            $structure = [
                [CycleType::Preschool, ['Petite Section', 'Moyenne Section', 'Grande Section']],
                [CycleType::Primary, ['CP1', 'CP2', 'CE1', 'CE2', 'CM1', 'CM2']],
                [CycleType::LowerSecondary, ['6ème', '5ème', '4ème', '3ème']],
                [CycleType::UpperSecondary, ['Seconde', 'Première', 'Terminale']],
            ];
            $levels = [];
            foreach ($structure as $pos => [$type, $names]) {
                $cycle = Cycle::create(['type' => $type, 'position' => $pos]);
                foreach ($names as $i => $n) {
                    $levels[$n] = $cycle->levels()->create(['name' => $n, 'position' => $i]);
                }
            }

            for ($i = 1; $i <= 12; $i++) {
                Room::create(['campus_id' => $campus->id, 'name' => "Salle {$i}", 'type' => RoomType::Classroom, 'capacity' => 45]);
            }
            Room::create(['campus_id' => $campus->id, 'name' => 'Labo SVT', 'type' => RoomType::Laboratory, 'capacity' => 30]);
            Room::create(['campus_id' => $campus->id, 'name' => 'Labo PC', 'type' => RoomType::Laboratory, 'capacity' => 30]);

            $classes = [];
            foreach ([['CE1', 'CE1 A'], ['CM2', 'CM2 A'], ['4ème', '4ème B'], ['3ème', '3ème A'], ['Première', '1ère C'], ['Terminale', 'Terminale D'], ['Moyenne Section', 'MS A']] as $k => [$lvl, $name]) {
                $classes[$name] = SchoolClass::create([
                    'academic_year_id' => $year->id, 'level_id' => $levels[$lvl]->id, 'campus_id' => $campus->id,
                    'room_id' => Room::where('name', 'Salle '.($k + 1))->value('id'), 'name' => $name, 'capacity' => 45,
                ]);
            }

            $pupils = [
                ['Akossiwa', 'Mensah', 'F', '2012-03-14', '3ème A', 'Kodjo'], ['Sena', 'Mensah', 'F', '2019-05-02', 'CE1 A', 'Kodjo'],
                ['Yao', 'Kpodar', 'M', '2011-11-20', '3ème A', 'Komi'], ['Ama', 'Lawson', 'F', '2015-01-09', 'CM2 A', 'Edoh'],
                ['Afi', 'Dogbé', 'F', '2009-07-30', '1ère C', 'Kossi'], ['Kossi', 'Agbéko', 'M', '2008-02-17', 'Terminale D', 'Mensah'],
                ['Mawuli', 'Gbeassor', 'M', '2013-09-05', '4ème B', 'Folly'], ['Essi', 'Adjovi', 'F', '2022-04-11', 'MS A', 'Yawo'],
            ];
            $guardians = [];
            foreach ($pupils as [$first, $last, $g, $birth, $class, $parent]) {
                $student = Student::create(['first_name' => $first, 'last_name' => $last, 'gender' => Gender::from($g), 'birth_date' => $birth, 'birth_place' => 'Lomé', 'nationality' => 'TG']);
                $guardians[$last] ??= Guardian::create(['first_name' => $parent, 'last_name' => $last, 'phone' => '+228 90 '.random_int(10, 99).' '.random_int(10, 99).' '.random_int(10, 99), 'profession' => 'Commerçant']);
                $student->guardians()->attach($guardians[$last], ['relationship' => GuardianRelationship::Father, 'is_primary_contact' => true, 'is_payer' => true]);
                Enrolment::create(['student_id' => $student->id, 'school_class_id' => $classes[$class]->id, 'enrolled_on' => Carbon::parse('2026-08-28')]);
            }

            Student::where('first_name', 'Sena')->first()->authorizedPickups()->create([
                'full_name' => 'Esso Tagba', 'relationship' => 'Oncle', 'phone' => '+228 91 22 33 44',
                'id_document_type' => 'CNI', 'id_document_number' => 'TG-0457812', 'verified_at' => now(),
            ]);
        });
    }

    private function university(Establishment $e): void
    {
        app(TenantContext::class)->run($e, function () {
            $campus = Campus::create(['name' => 'Rohero', 'code' => 'ROH', 'city' => 'Bujumbura', 'is_main' => true]);
            $year = AcademicYear::create(['name' => '2026 – 2027', 'starts_on' => '2026-10-05', 'ends_on' => '2027-07-16', 'is_current' => true]);
            $year->periods()->create(['type' => PeriodType::Semester, 'position' => 1, 'name' => 'Semestre impair', 'starts_on' => '2026-10-05', 'ends_on' => '2027-02-12']);
            $year->periods()->create(['type' => PeriodType::Semester, 'position' => 2, 'name' => 'Semestre pair', 'starts_on' => '2027-02-22', 'ends_on' => '2027-07-16']);

            $cycle = Cycle::create(['type' => CycleType::University, 'name' => 'Licence et Master']);
            $levels = collect(['L1', 'L2', 'L3', 'M1', 'M2'])->mapWithKeys(fn ($n, $i) => [$n => $cycle->levels()->create(['name' => $n, 'position' => $i])]);

            $amphi = Room::create(['campus_id' => $campus->id, 'name' => 'Amphithéâtre A', 'type' => RoomType::Amphitheatre, 'capacity' => 250]);
            Room::create(['campus_id' => $campus->id, 'name' => 'Salle informatique 1', 'type' => RoomType::ComputerRoom, 'capacity' => 40]);

            $l3 = SchoolClass::create(['academic_year_id' => $year->id, 'level_id' => $levels['L3']->id, 'campus_id' => $campus->id, 'room_id' => $amphi->id, 'name' => 'L3 Droit privé', 'capacity' => 120]);
            $m1 = SchoolClass::create(['academic_year_id' => $year->id, 'level_id' => $levels['M1']->id, 'campus_id' => $campus->id, 'name' => 'M1 Économie', 'capacity' => 60]);

            foreach ([['Ange', 'Niyonzima', 'F', '2004-06-12', $l3], ['Claude', 'Ndayishimiye', 'M', '2002-10-01', $m1]] as [$first, $last, $g, $birth, $class]) {
                $s = Student::create(['first_name' => $first, 'last_name' => $last, 'gender' => Gender::from($g), 'birth_date' => $birth, 'birth_place' => 'Bujumbura', 'nationality' => 'BI']);
                Enrolment::create(['student_id' => $s->id, 'school_class_id' => $class->id, 'enrolled_on' => Carbon::parse('2026-09-21')]);
            }
        });
    }
}
