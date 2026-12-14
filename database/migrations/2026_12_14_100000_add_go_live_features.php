<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

/**
 * Going live: every SMS kept with its delivery status, online Mobile Money
 * payments, sign-up codes for families, two-step login for staff, and the
 * report card style of each establishment.
 */
return new class extends Migration
{
    public function up(): void
    {
        Schema::create('sms_messages', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->nullable()->constrained()->nullOnDelete();
            $table->string('to', 32);
            $table->text('body');
            $table->string('kind')->nullable();           // notification class, short name
            $table->string('status')->default('queued');  // queued, sent, failed
            $table->string('provider_id')->nullable();
            $table->string('error')->nullable();
            $table->unsignedTinyInteger('attempts')->default(0);
            $table->timestamp('sent_at')->nullable();
            $table->timestamps();
            $table->index(['establishment_id', 'created_at']);
        });

        Schema::create('online_payments', function (Blueprint $table) {
            $table->id();
            $table->foreignId('establishment_id')->constrained()->cascadeOnDelete();
            $table->foreignId('invoice_id')->constrained()->cascadeOnDelete();
            $table->foreignId('user_id')->nullable()->constrained()->nullOnDelete();
            $table->string('provider');                    // fedapay
            $table->string('provider_reference')->nullable();
            $table->decimal('amount', 14, 2);
            $table->string('phone', 32)->nullable();
            $table->string('status')->default('pending');  // pending, approved, declined, canceled, failed
            $table->foreignId('payment_id')->nullable()->constrained()->nullOnDelete();
            $table->timestamps();
            $table->unique(['provider', 'provider_reference']);
        });

        Schema::create('signup_codes', function (Blueprint $table) {
            $table->id();
            $table->string('phone', 32)->index();
            $table->string('code_hash');
            $table->unsignedTinyInteger('attempts')->default(0);
            $table->timestamp('expires_at');
            $table->timestamp('used_at')->nullable();
            $table->timestamps();
        });

        Schema::table('users', function (Blueprint $table) {
            $table->text('app_authentication_secret')->nullable();
            $table->text('app_authentication_recovery_codes')->nullable();
            $table->index('phone');
            // Families may sign up with a phone number only.
            $table->string('email')->nullable()->change();
        });

        Schema::table('establishments', function (Blueprint $table) {
            // "coefficients": averages out of 20 with coefficients and rank (Togo);
            // "percentages": points out of a maximum per course, with percentages (Burundi).
            $table->string('report_card_style')->default('coefficients');
            $table->boolean('show_rank')->default(true);
            $table->string('ministry_line')->nullable();   // printed at the top of report cards
        });

        Schema::table('students', fn (Blueprint $table) => $table->timestamp('anonymized_at')->nullable());

        // Numbers already on file, in the shape new ones are stored in.
        $countries = \Illuminate\Support\Facades\DB::table('establishments')->join('countries', 'countries.id', '=', 'establishments.country_id')
            ->pluck('countries.phone_prefix', 'establishments.id');
        foreach (['guardians' => ['phone', 'phone_alt'], 'students' => ['phone'], 'authorized_pickups' => ['phone'], 'users' => ['phone']] as $table => $columns) {
            foreach (\Illuminate\Support\Facades\DB::table($table)->get() as $row) {
                $prefix = isset($row->establishment_id) ? ($countries[$row->establishment_id] ?? null) : null;
                $country = $prefix ? new \App\Models\Country(['phone_prefix' => $prefix]) : null;
                $changes = [];
                foreach ($columns as $column) {
                    $normalized = \App\Support\Phone::normalize($row->{$column}, $country);
                    if ($row->{$column} && \App\Support\Phone::isPlausible($normalized) && $normalized !== $row->{$column}) {
                        $changes[$column] = $normalized;
                    }
                }
                if ($changes) {
                    \Illuminate\Support\Facades\DB::table($table)->where('id', $row->id)->update($changes);
                }
            }
        }
    }

    public function down(): void
    {
        Schema::table('students', fn (Blueprint $table) => $table->dropColumn('anonymized_at'));
        Schema::table('establishments', fn (Blueprint $table) => $table->dropColumn(['report_card_style', 'show_rank', 'ministry_line']));
        Schema::table('users', function (Blueprint $table) {
            $table->dropIndex(['phone']);
            $table->string('email')->nullable(false)->change();
            $table->dropColumn(['app_authentication_secret', 'app_authentication_recovery_codes']);
        });
        Schema::dropIfExists('signup_codes');
        Schema::dropIfExists('online_payments');
        Schema::dropIfExists('sms_messages');
    }
};
