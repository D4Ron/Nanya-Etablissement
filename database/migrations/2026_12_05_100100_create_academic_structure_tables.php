<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

/**
 * Module A — academic structure: years and their periods (trimesters or
 * semesters), cycles (préscolaire → université), levels, rooms and classes.
 */
return new class extends Migration
{
    public function up(): void
    {
        Schema::create('academic_years', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->string('name');                     // 2026 – 2027
            $table->date('starts_on');
            $table->date('ends_on');
            $table->boolean('is_current')->default(false);
            $table->timestamps();
            $table->unique(['establishment_id', 'name']);
        });

        Schema::create('academic_periods', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('academic_year_id')->constrained()->cascadeOnDelete();
            $table->string('type');                     // App\Enums\PeriodType
            $table->unsignedTinyInteger('position');    // 1, 2, 3
            $table->string('name');                     // Trimestre 1, Semestre 1
            $table->date('starts_on');
            $table->date('ends_on');
            $table->timestamps();
            $table->unique(['academic_year_id', 'position']);
        });

        Schema::create('cycles', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->string('type');                     // App\Enums\CycleType
            $table->string('name');
            $table->string('period_type');              // trimester | semester
            $table->unsignedTinyInteger('position')->default(0);
            $table->timestamps();
            $table->unique(['establishment_id', 'type']);
        });

        Schema::create('levels', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('cycle_id')->constrained()->cascadeOnDelete();
            $table->string('name');                     // CM2, 3ème, L2…
            $table->string('code', 16)->nullable();
            $table->unsignedTinyInteger('position')->default(0);
            $table->timestamps();
            $table->unique(['cycle_id', 'name']);
        });

        Schema::create('rooms', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('campus_id')->constrained()->cascadeOnDelete();
            $table->string('name');
            $table->string('type');                     // App\Enums\RoomType
            $table->unsignedSmallInteger('capacity')->nullable();
            $table->boolean('is_bookable')->default(true);
            $table->timestamps();
            $table->unique(['campus_id', 'name']);
        });

        Schema::create('school_classes', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('academic_year_id')->constrained()->cascadeOnDelete();
            $table->foreignId('level_id')->constrained()->restrictOnDelete();
            $table->foreignId('campus_id')->constrained()->restrictOnDelete();
            $table->foreignId('room_id')->nullable()->constrained()->nullOnDelete();
            $table->string('name');                     // 3ème A
            $table->unsignedSmallInteger('capacity')->nullable();
            $table->timestamps();
            $table->unique(['academic_year_id', 'campus_id', 'name']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('school_classes');
        Schema::dropIfExists('rooms');
        Schema::dropIfExists('levels');
        Schema::dropIfExists('cycles');
        Schema::dropIfExists('academic_periods');
        Schema::dropIfExists('academic_years');
    }
};
