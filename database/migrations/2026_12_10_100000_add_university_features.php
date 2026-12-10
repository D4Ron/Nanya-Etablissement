<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        // Faculty > department > programme ("filière").
        Schema::create('faculties', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->string('name');
            $table->string('code', 16)->nullable();
            $table->boolean('is_affiliated')->default(false);
            $table->timestamps();
            $table->unique(['establishment_id', 'name']);
        });

        Schema::create('departments', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('faculty_id')->constrained()->restrictOnDelete();
            $table->string('name');
            $table->timestamps();
            $table->unique(['faculty_id', 'name']);
        });

        Schema::create('programmes', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('department_id')->constrained()->restrictOnDelete();
            $table->string('name');
            $table->string('code', 16)->nullable();
            $table->timestamps();
            $table->unique(['department_id', 'name']);
        });

        Schema::table('school_classes', fn (Blueprint $table) => $table->foreignId('programme_id')->nullable()->constrained()->nullOnDelete());
        Schema::table('fee_items', function (Blueprint $table) {
            // Deleting a programme must not turn its fees into fees for everybody.
            $table->foreignId('programme_id')->nullable()->constrained()->cascadeOnDelete();
            $table->string('decision_ref')->nullable();    // decision that fixed the fee
        });

        Schema::table('staff_profiles', fn (Blueprint $table) => $table->string('contract_type')->default('full_time'));

        // Adult students are contacted directly.
        Schema::table('students', function (Blueprint $table) {
            $table->string('phone', 32)->nullable();
            $table->string('email')->nullable();
        });
        Schema::table('admission_applications', function (Blueprint $table) {
            $table->string('phone', 32)->nullable();
            $table->string('email')->nullable();
            $table->string('guardian_name')->nullable()->change();
            $table->string('guardian_phone', 32)->nullable()->change();
        });

        // Paper file: which documents are asked for, which were handed in.
        Schema::create('required_documents', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('cycle_id')->nullable()->constrained()->cascadeOnDelete(); // null = every cycle
            $table->string('name');
            $table->boolean('is_mandatory')->default(true);
            $table->timestamps();
        });
        Schema::create('admission_application_required_document', function (Blueprint $table) {
            $table->foreignId('admission_application_id')->constrained(indexName: 'aard_application_fk')->cascadeOnDelete();
            $table->foreignId('required_document_id')->constrained(indexName: 'aard_document_fk')->cascadeOnDelete();
            $table->timestamps();
            $table->primary(['admission_application_id', 'required_document_id'], 'aard_primary');
        });

        // Bank slips brought by students, checked against the bank's own statement.
        Schema::create('bank_statement_lines', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->string('bank');
            $table->date('booked_on');
            $table->string('reference')->nullable();
            $table->string('reference_key')->nullable();   // letters and digits only, for matching
            $table->decimal('amount', 12, 2);
            $table->string('description')->nullable();
            $table->string('fingerprint', 64);             // importing the same file twice adds nothing
            $table->foreignId('payment_id')->nullable()->constrained()->nullOnDelete();
            $table->timestamps();
            $table->unique(['establishment_id', 'fingerprint']);
            $table->index(['establishment_id', 'reference_key']);
        });
        Schema::create('bank_slips', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('invoice_id')->constrained()->cascadeOnDelete();
            $table->string('bank');
            $table->string('reference');
            $table->string('reference_key');
            $table->decimal('amount', 12, 2);
            $table->date('paid_on');
            $table->string('payer_name')->nullable();
            $table->string('status')->default('pending'); // App\Enums\BankSlipStatus
            $table->string('issue')->nullable();          // why it could not be confirmed
            $table->foreignId('payment_id')->nullable()->constrained()->nullOnDelete();
            $table->foreignId('recorded_by')->nullable()->constrained('users')->nullOnDelete();
            $table->timestamps();
            // The same slip cannot be handed in twice.
            $table->unique(['establishment_id', 'bank', 'reference_key']);
        });

        // Did the lecturer come? One row per lesson and date.
        Schema::create('lecture_checks', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('timetable_slot_id')->constrained()->cascadeOnDelete();
            $table->foreignId('staff_profile_id')->nullable()->constrained()->nullOnDelete();
            $table->date('date');
            $table->string('status');                     // present | late | absent
            $table->foreignId('recorded_by')->nullable()->constrained('users')->nullOnDelete();
            $table->timestamps();
            $table->unique(['timetable_slot_id', 'date']);
        });
    }

    public function down(): void
    {
        foreach (['lecture_checks', 'bank_slips', 'bank_statement_lines', 'admission_application_required_document', 'required_documents'] as $table) {
            Schema::dropIfExists($table);
        }
        Schema::table('admission_applications', fn (Blueprint $table) => $table->dropColumn(['phone', 'email']));
        Schema::table('students', fn (Blueprint $table) => $table->dropColumn(['phone', 'email']));
        Schema::table('staff_profiles', fn (Blueprint $table) => $table->dropColumn('contract_type'));
        Schema::table('fee_items', function (Blueprint $table) {
            $table->dropConstrainedForeignId('programme_id');
            $table->dropColumn('decision_ref');
        });
        Schema::table('school_classes', fn (Blueprint $table) => $table->dropConstrainedForeignId('programme_id'));
        foreach (['programmes', 'departments', 'faculties'] as $table) {
            Schema::dropIfExists($table);
        }
    }
};
