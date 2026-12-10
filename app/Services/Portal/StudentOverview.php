<?php

namespace App\Services\Portal;

use App\Enums\AttendanceStatus;
use App\Models\AcademicPeriod;
use App\Models\AttendanceRecord;
use App\Models\Grade;
use App\Models\LessonLog;
use App\Models\SkillRecord;
use App\Models\Student;
use App\Models\TimetableSlot;
use App\Services\Grading\GradeBook;
use App\Support\Tenancy\TenantContext;

/**
 * Everything a family or a pupil sees about one child, computed inside the
 * child's establishment. Only published grades are shown.
 */
class StudentOverview
{
    public function __construct(private GradeBook $grades, private TenantContext $tenant) {}

    public function for(Student $student): array
    {
        return $this->tenant->run($student->establishment, fn () => $this->build($student->fresh()));
    }

    private function build(Student $student): array
    {
        $enrolment = $student->currentEnrolment()->with('schoolClass.level.cycle', 'academicYear')->first();
        $class = $enrolment?->schoolClass;
        $money = fn ($v) => $student->establishment->country->formatMoney((float) $v);

        $periods = $enrolment ? AcademicPeriod::where('academic_year_id', $enrolment->academic_year_id)->orderBy('position')->get() : collect();
        $period = $periods->first(fn ($p) => today()->between($p->starts_on, $p->ends_on)) ?? $periods->last();

        $report = $class && $period ? $this->grades->classReport($class, $period, publishedOnly: true) : null;
        $row = $report['students'][$student->id] ?? null;

        $slots = $class ? TimetableSlot::with(['assignment.subject', 'assignment.teacher.user', 'assignment.schoolClass', 'room'])
            ->whereHas('assignment', fn ($query) => $query->where('school_class_id', $class->id))->get() : collect();

        $attendance = AttendanceRecord::where('student_id', $student->id)
            ->when($enrolment, fn ($query) => $query->whereBetween('date', [$enrolment->academicYear->starts_on, $enrolment->academicYear->ends_on]))
            ->where('status', '!=', AttendanceStatus::Present)->orderByDesc('date')->get();

        $invoice = $enrolment?->invoice()->with(['lines', 'payments'])->first();

        return [
            'student' => $student,
            'class' => $class,
            'period' => $period,
            'periods' => $periods,
            'isPreschool' => $class?->level?->cycle?->type === \App\Enums\CycleType::Preschool,
            'today' => $slots->where('weekday', now()->dayOfWeekIso)->sortBy('starts_at')->values(),
            'slots' => $slots,
            'average' => $row['average'] ?? null,
            'rank' => $row['rank'] ?? null,
            'size' => $report ? count($report['students']) : 0,
            'classMean' => $report['class_mean'] ?? null,
            'subjects' => $report ? collect($report['subjects'])->map(fn ($s, $id) => [
                'name' => $s['assignment']->subject->name,
                'teacher' => $s['assignment']->teacher?->name,
                'coefficient' => $s['coefficient'],
                'average' => $row['subjects'][$id] ?? null,
                'mean' => $s['mean'],
            ])->values() : collect(),
            'latestGrades' => Grade::with('assessment.assignment.subject')->where('student_id', $student->id)
                ->whereHas('assessment', fn ($query) => $query->whereNotNull('published_at'))
                ->latest('updated_at')->limit(6)->get(),
            'homework' => $class ? LessonLog::with('assignment.subject')->whereNotNull('homework')
                ->whereDate('homework_due_on', '>=', today())
                ->whereHas('assignment', fn ($query) => $query->where('school_class_id', $class->id))
                ->orderBy('homework_due_on')->get() : collect(),
            'lessons' => $class ? LessonLog::with('assignment.subject')
                ->whereHas('assignment', fn ($query) => $query->where('school_class_id', $class->id))
                ->latest('taught_on')->limit(5)->get() : collect(),
            'absences' => $attendance->where('status', AttendanceStatus::Absent)->count(),
            'unjustified' => $attendance->where('status', AttendanceStatus::Absent)->where('is_justified', false)->count(),
            'lates' => $attendance->where('status', AttendanceStatus::Late)->count(),
            'attendance' => $attendance->take(5),
            'invoice' => $invoice,
            'overdue' => $invoice?->overdueAt() ?? 0,
            'nextDue' => $invoice?->lines->first(fn ($line) => $line->due_on && $line->due_on->isFuture()),
            'money' => $money,
            'skills' => SkillRecord::with('period')->where('student_id', $student->id)->latest()->limit(8)->get(),
        ];
    }
}
