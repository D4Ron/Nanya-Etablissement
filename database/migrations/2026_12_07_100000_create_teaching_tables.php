<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

/**
 * Modules C and D — staff, subjects and curriculum, teaching assignments,
 * timetable, lesson log, attendance, assessments and grades, year-end
 * decisions and preschool skill tracking.
 */
return new class extends Migration
{
    public function up(): void
    {
        Schema::create('subjects', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->string('name');                     // Mathématiques
            $table->string('code', 16)->nullable();     // MATH
            $table->timestamps();
            $table->unique(['establishment_id', 'name']);
        });

        // Curriculum: which subjects a level studies, with coefficient (or LMD credits).
        Schema::create('level_subject', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('level_id')->constrained()->cascadeOnDelete();
            $table->foreignId('subject_id')->constrained()->cascadeOnDelete();
            $table->decimal('coefficient', 4, 1)->default(1);
            $table->unsignedTinyInteger('credits')->nullable();
            $table->decimal('weekly_hours', 4, 1)->nullable();
            $table->timestamps();
            $table->unique(['level_id', 'subject_id']);
        });

        Schema::create('staff_profiles', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->string('employee_number', 32)->nullable();
            $table->string('position')->default('teacher'); // App\Enums\StaffPosition
            $table->string('qualification')->nullable();
            $table->date('hired_on')->nullable();
            $table->unsignedTinyInteger('max_weekly_hours')->nullable();
            $table->timestamps();
            $table->unique(['establishment_id', 'user_id']);
        });

        Schema::create('staff_profile_subject', function (Blueprint $table) {
            $table->id();
            $table->foreignId('staff_profile_id')->constrained()->cascadeOnDelete();
            $table->foreignId('subject_id')->constrained()->cascadeOnDelete();
            $table->unique(['staff_profile_id', 'subject_id']);
        });

        Schema::create('teaching_assignments', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('school_class_id')->constrained()->cascadeOnDelete();
            $table->foreignId('subject_id')->constrained()->restrictOnDelete();
            $table->foreignId('staff_profile_id')->nullable()->constrained()->nullOnDelete();
            $table->decimal('weekly_hours', 4, 1)->nullable();
            $table->timestamps();
            $table->unique(['school_class_id', 'subject_id']);
        });

        Schema::create('timetable_slots', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('teaching_assignment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('room_id')->nullable()->constrained()->nullOnDelete();
            $table->unsignedTinyInteger('weekday');    // 1 = lundi … 6 = samedi
            $table->time('starts_at');
            $table->time('ends_at');
            $table->timestamps();
            $table->index(['establishment_id', 'weekday']);
        });

        Schema::create('lesson_logs', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('teaching_assignment_id')->constrained()->cascadeOnDelete();
            $table->date('taught_on');
            $table->string('title');
            $table->text('content')->nullable();
            $table->text('homework')->nullable();
            $table->date('homework_due_on')->nullable();
            $table->foreignId('author_id')->nullable()->constrained('users')->nullOnDelete();
            $table->timestamps();
        });

        Schema::create('attendance_records', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('student_id')->constrained()->cascadeOnDelete();
            $table->foreignId('school_class_id')->constrained()->cascadeOnDelete();
            $table->foreignId('timetable_slot_id')->nullable()->constrained()->nullOnDelete();
            $table->date('date');
            $table->string('status');                  // App\Enums\AttendanceStatus
            $table->unsignedSmallInteger('minutes_late')->nullable();
            $table->string('reason')->nullable();
            $table->boolean('is_justified')->default(false);
            $table->foreignId('recorded_by')->nullable()->constrained('users')->nullOnDelete();
            $table->timestamps();
            $table->unique(['student_id', 'date', 'timetable_slot_id']);
            $table->index(['establishment_id', 'date']);
        });

        Schema::create('assessments', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('teaching_assignment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('academic_period_id')->constrained()->cascadeOnDelete();
            $table->string('title');
            $table->string('type');                    // App\Enums\AssessmentType
            $table->date('held_on');
            $table->decimal('max_score', 5, 2)->default(20);
            $table->decimal('weight', 4, 2)->default(1);
            $table->timestamp('published_at')->nullable();
            $table->timestamps();
        });

        Schema::create('grades', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('assessment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('student_id')->constrained()->cascadeOnDelete();
            $table->decimal('score', 5, 2)->nullable();
            $table->boolean('is_absent')->default(false);
            $table->string('comment')->nullable();
            $table->timestamps();
            $table->unique(['assessment_id', 'student_id']);
        });

        Schema::create('year_decisions', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('enrolment_id')->unique()->constrained()->cascadeOnDelete();
            $table->decimal('annual_average', 5, 2)->nullable();
            $table->unsignedSmallInteger('rank')->nullable();
            $table->string('decision');                // App\Enums\YearDecisionType
            $table->string('notes')->nullable();
            $table->foreignId('decided_by')->nullable()->constrained('users')->nullOnDelete();
            $table->timestamps();
        });

        Schema::create('skill_records', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('student_id')->constrained()->cascadeOnDelete();
            $table->foreignId('academic_period_id')->constrained()->cascadeOnDelete();
            $table->string('domain');                  // App\Enums\SkillDomain
            $table->string('skill');
            $table->string('level');                   // App\Enums\SkillLevel
            $table->string('comment')->nullable();
            $table->timestamps();
        });

        Schema::create('admission_applications', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('academic_year_id')->constrained()->cascadeOnDelete();
            $table->foreignId('level_id')->constrained()->restrictOnDelete();
            $table->string('reference', 32);
            $table->string('first_name');
            $table->string('last_name');
            $table->string('gender', 1);
            $table->date('birth_date')->nullable();
            $table->string('previous_school')->nullable();
            $table->string('guardian_name');
            $table->string('guardian_phone', 32);
            $table->string('guardian_email')->nullable();
            $table->string('guardian_relationship')->default('father');
            $table->string('status');                  // App\Enums\AdmissionStatus
            $table->date('test_on')->nullable();
            $table->decimal('test_score', 5, 2)->nullable();
            $table->text('notes')->nullable();
            $table->foreignId('student_id')->nullable()->constrained()->nullOnDelete();
            $table->timestamps();
            $table->unique(['establishment_id', 'reference']);
        });

        // Module E — fees, invoices and payments.
        Schema::create('fee_items', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('academic_year_id')->constrained()->cascadeOnDelete();
            $table->foreignId('level_id')->nullable()->constrained()->cascadeOnDelete(); // null = every level
            $table->string('name');                    // Inscription, Scolarité 1re tranche…
            $table->decimal('amount', 12, 2);
            $table->date('due_on')->nullable();
            $table->boolean('is_mandatory')->default(true);
            $table->timestamps();
        });

        Schema::create('invoices', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('enrolment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('student_id')->constrained()->cascadeOnDelete();
            $table->string('number', 32);
            $table->date('issued_on');
            $table->decimal('total', 12, 2)->default(0);
            $table->decimal('paid', 12, 2)->default(0);
            $table->timestamps();
            $table->unique(['establishment_id', 'number']);
        });

        Schema::create('invoice_lines', function (Blueprint $table) {
            $table->id();
            $table->foreignId('invoice_id')->constrained()->cascadeOnDelete();
            $table->foreignId('fee_item_id')->nullable()->constrained()->nullOnDelete();
            $table->string('label');
            $table->decimal('amount', 12, 2);
            $table->date('due_on')->nullable();
            $table->timestamps();
        });

        Schema::create('payments', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('invoice_id')->constrained()->cascadeOnDelete();
            $table->string('receipt_number', 32);
            $table->decimal('amount', 12, 2);
            $table->date('paid_on');
            $table->string('method');                  // App\Enums\PaymentMethod
            $table->string('reference')->nullable();   // Mobile Money transaction id, cheque n°…
            $table->string('payer_name')->nullable();
            $table->foreignId('received_by')->nullable()->constrained('users')->nullOnDelete();
            $table->timestamps();
            $table->unique(['establishment_id', 'receipt_number']);
        });

        // Document numbering (invoices, receipts, admission references, certificates).
        Schema::create('document_sequences', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->string('type', 32);
            $table->unsignedSmallInteger('year');
            $table->unsignedInteger('last_number')->default(0);
            $table->unique(['establishment_id', 'type', 'year']);
        });

        Schema::create('audit_logs', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->nullable()->constrained()->nullOnDelete();
            $table->foreignId('user_id')->nullable()->constrained()->nullOnDelete();
            $table->string('event', 16);               // created, updated, deleted
            $table->string('auditable_type');
            $table->unsignedBigInteger('auditable_id');
            $table->json('changes')->nullable();
            $table->string('ip', 45)->nullable();
            $table->timestamp('created_at')->useCurrent();
            $table->index(['auditable_type', 'auditable_id']);
            $table->index(['establishment_id', 'created_at']);
        });
    }

    public function down(): void
    {
        foreach (['audit_logs', 'document_sequences', 'payments', 'invoice_lines', 'invoices', 'fee_items',
            'admission_applications', 'skill_records', 'year_decisions', 'grades', 'assessments',
            'attendance_records', 'lesson_logs', 'timetable_slots', 'teaching_assignments',
            'staff_profile_subject', 'staff_profiles', 'level_subject', 'subjects'] as $table) {
            Schema::dropIfExists($table);
        }
    }
};
