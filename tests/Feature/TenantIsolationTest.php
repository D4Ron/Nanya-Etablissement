<?php

namespace Tests\Feature;

use App\Models\Campus;
use App\Models\Enrolment;
use App\Models\SchoolClass;
use App\Models\Student;
use App\Support\Tenancy\TenantContext;
use LogicException;

class TenantIsolationTest extends SchoolTestCase
{
    public function test_queries_only_see_the_current_establishment(): void
    {
        $this->enter('tokoin');
        $this->assertSame(79, Student::count());
        $this->assertTrue(Student::pluck('matricule')->every(fn ($m) => str_starts_with($m, 'NY-')));

        $this->enter('bujumbura');
        $this->assertSame(16, Student::count());
        $this->assertSame(['L3 Droit privé', 'M1 Économie'], SchoolClass::orderBy('name')->pluck('name')->all());
    }

    public function test_a_record_of_another_establishment_cannot_be_found_by_id(): void
    {
        $this->enter('bujumbura');
        $foreignId = Student::value('id');

        $this->enter('tokoin');
        $this->assertNull(Student::find($foreignId));
    }

    public function test_new_records_are_stamped_with_the_current_establishment(): void
    {
        $tokoin = $this->enter('tokoin');
        $campus = Campus::create(['name' => 'Bè']);

        $this->assertSame($tokoin->id, $campus->establishment_id);
    }

    public function test_cannot_save_into_another_establishment(): void
    {
        $bujumbura = $this->establishment('bujumbura');
        $this->enter('tokoin');

        $this->expectException(LogicException::class);
        $campus = new Campus(['name' => 'Intrus']);
        $campus->establishment_id = $bujumbura->id;
        $campus->save();
    }

    public function test_cannot_move_a_record_to_another_establishment(): void
    {
        $bujumbura = $this->establishment('bujumbura');
        $campus = $this->enter('tokoin')->campuses()->first();
        app(TenantContext::class)->clear();

        $this->expectException(LogicException::class);
        $campus->establishment_id = $bujumbura->id;
        $campus->save();
    }

    public function test_cannot_create_without_an_establishment(): void
    {
        app(TenantContext::class)->clear();

        $this->expectException(LogicException::class);
        Campus::create(['name' => 'Orphelin']);
    }

    public function test_cannot_link_to_another_establishments_class(): void
    {
        $this->enter('bujumbura');
        $foreignClass = SchoolClass::first();

        $student = $this->enter('tokoin')->students()->first();

        $this->expectException(LogicException::class);
        Enrolment::create(['student_id' => $student->id, 'school_class_id' => $foreignClass->id]);
    }

    public function test_cannot_attach_a_guardian_from_another_establishment(): void
    {
        $this->enter('bujumbura');
        $foreignGuardian = \App\Models\Guardian::create(['first_name' => 'Jean', 'last_name' => 'NDAYISHIMIYE', 'phone' => '+257 79 00 00 00']);

        $student = $this->enter('tokoin')->students()->first();

        $this->expectException(LogicException::class);
        $student->guardians()->attach($foreignGuardian->id, ['relationship' => 'father']);
    }
}
