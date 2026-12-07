<?php

namespace App\Models;

use App\Models\Concerns\BelongsToEstablishment;
use Illuminate\Database\Eloquent\Casts\Attribute;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;
use Illuminate\Database\Eloquent\Relations\HasMany;

/** What a family owes for one enrolment; paid by one or more payments. */
class Invoice extends Model
{
    use BelongsToEstablishment;

    protected $guarded = ['id', 'establishment_id'];

    protected function casts(): array
    {
        return ['issued_on' => 'date', 'total' => 'float', 'paid' => 'float'];
    }

    protected function inferEstablishmentId(): ?int { return $this->enrolment?->establishment_id; }

    protected function establishmentReferences(): array
    {
        return ['enrolment_id' => Enrolment::class, 'student_id' => Student::class];
    }

    protected function balance(): Attribute
    {
        return Attribute::get(fn () => round($this->total - $this->paid, 2));
    }

    public function enrolment(): BelongsTo { return $this->belongsTo(Enrolment::class); }
    public function student(): BelongsTo { return $this->belongsTo(Student::class)->withTrashed(); }
    public function lines(): HasMany { return $this->hasMany(InvoiceLine::class)->orderBy('due_on'); }
    public function payments(): HasMany { return $this->hasMany(Payment::class)->latest('paid_on'); }

    /** Amount that should have been paid by $date and is not (instalments are paid in due order). */
    public function overdueAt(?\DateTimeInterface $date = null): float
    {
        $date ??= now();
        $due = $this->lines->filter(fn (InvoiceLine $l) => $l->due_on === null || $l->due_on->lte($date))->sum('amount');

        return round(max(0, $due - $this->paid), 2);
    }
}
