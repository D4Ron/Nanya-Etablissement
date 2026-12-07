<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

/**
 * Organisation: countries (multi-country settings), groups, establishments
 * (the tenant), campuses, and which users belong to which establishment.
 */
return new class extends Migration
{
    public function up(): void
    {
        Schema::create('countries', function (Blueprint $table) {
            $table->id();
            $table->char('code', 2)->unique();          // ISO 3166-1 alpha-2: TG, BI
            $table->string('name');
            $table->char('currency_code', 3);           // XOF, BIF
            $table->string('currency_symbol', 8);       // FCFA, FBu
            $table->unsignedTinyInteger('currency_decimals')->default(0);
            $table->string('phone_prefix', 6);          // +228, +257
            $table->string('timezone');                 // Africa/Lome, Africa/Bujumbura
            $table->timestamps();
        });

        Schema::create('school_groups', function (Blueprint $table) {
            $table->id();
            $table->string('name');
            $table->string('slug')->unique();
            $table->timestamps();
        });

        Schema::create('establishments', function (Blueprint $table) {
            $table->id();
            $table->foreignId('school_group_id')->nullable()->constrained()->nullOnDelete();
            $table->foreignId('country_id')->constrained()->restrictOnDelete();
            $table->string('name');
            $table->string('slug')->unique();
            $table->string('short_name')->nullable();
            $table->string('matricule_prefix', 6);      // NY, NB…
            $table->string('city')->nullable();
            $table->string('address')->nullable();
            $table->string('phone', 32)->nullable();
            $table->string('email')->nullable();
            $table->string('logo_path')->nullable();
            $table->boolean('is_active')->default(true);
            $table->timestamps();
        });

        Schema::create('establishment_user', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('user_id')->constrained()->cascadeOnDelete();
            $table->timestamps();
            $table->unique(['establishment_id', 'user_id']);
        });

        Schema::create('campuses', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->string('name');
            $table->string('code', 16)->nullable();
            $table->string('city')->nullable();
            $table->string('address')->nullable();
            $table->string('phone', 32)->nullable();
            $table->boolean('is_main')->default(false);
            $table->timestamps();
            $table->unique(['establishment_id', 'name']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('campuses');
        Schema::dropIfExists('establishment_user');
        Schema::dropIfExists('establishments');
        Schema::dropIfExists('school_groups');
        Schema::dropIfExists('countries');
    }
};
