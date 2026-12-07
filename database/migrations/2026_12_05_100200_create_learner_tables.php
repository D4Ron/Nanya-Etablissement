<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

/**
 * Module B — learners: students with matricules, guardians, the people
 * allowed to pick a child up, and yearly enrolments.
 */
return new class extends Migration
{
    public function up(): void
    {
        Schema::create('matricule_sequences', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->unsignedSmallInteger('year');       // 2026
            $table->unsignedInteger('last_number')->default(0);
            $table->timestamps();
            $table->unique(['establishment_id', 'year']);
        });

        Schema::create('students', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('user_id')->nullable()->constrained()->nullOnDelete();
            $table->string('matricule', 32);
            $table->string('first_name');
            $table->string('last_name');
            $table->string('gender', 1);                // App\Enums\Gender
            $table->date('birth_date')->nullable();
            $table->string('birth_place')->nullable();
            $table->string('nationality', 2)->nullable();
            $table->string('photo_path')->nullable();
            $table->string('status')->default('active'); // App\Enums\StudentStatus
            $table->text('medical_notes')->nullable();
            $table->timestamps();
            $table->softDeletes();
            $table->unique(['establishment_id', 'matricule']);
            $table->index(['establishment_id', 'last_name', 'first_name']);
        });

        Schema::create('guardians', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('user_id')->nullable()->constrained()->nullOnDelete();
            $table->string('first_name');
            $table->string('last_name');
            $table->string('phone', 32);
            $table->string('phone_alt', 32)->nullable();
            $table->string('email')->nullable();
            $table->string('profession')->nullable();
            $table->string('address')->nullable();
            $table->timestamps();
            $table->index(['establishment_id', 'phone']);
        });

        Schema::create('guardian_student', function (Blueprint $table) {
            $table->id();
            $table->foreignId('guardian_id')->constrained()->cascadeOnDelete();
            $table->foreignId('student_id')->constrained()->cascadeOnDelete();
            $table->string('relationship');             // App\Enums\GuardianRelationship
            $table->boolean('is_primary_contact')->default(false);
            $table->boolean('is_payer')->default(false);
            $table->boolean('can_pick_up')->default(true);
            $table->timestamps();
            $table->unique(['guardian_id', 'student_id']);
        });

        Schema::create('authorized_pickups', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('student_id')->constrained()->cascadeOnDelete();
            $table->string('full_name');
            $table->string('relationship');
            $table->string('phone', 32)->nullable();
            $table->string('id_document_type')->nullable();
            $table->string('id_document_number')->nullable();
            $table->timestamp('verified_at')->nullable();
            $table->foreignId('verified_by')->nullable()->constrained('users')->nullOnDelete();
            $table->date('valid_until')->nullable();
            $table->timestamps();
        });

        Schema::create('enrolments', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('student_id')->constrained()->cascadeOnDelete();
            $table->foreignId('academic_year_id')->constrained()->cascadeOnDelete();
            $table->foreignId('school_class_id')->constrained()->restrictOnDelete();
            $table->string('type');                     // App\Enums\EnrolmentType
            $table->string('status');                   // App\Enums\EnrolmentStatus
            $table->date('enrolled_on');
            $table->text('notes')->nullable();
            $table->timestamps();
            $table->unique(['student_id', 'academic_year_id']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('enrolments');
        Schema::dropIfExists('authorized_pickups');
        Schema::dropIfExists('guardian_student');
        Schema::dropIfExists('guardians');
        Schema::dropIfExists('students');
        Schema::dropIfExists('matricule_sequences');
    }
};
