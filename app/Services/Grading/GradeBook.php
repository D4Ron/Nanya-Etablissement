<?php

namespace App\Services\Grading;

use App\Enums\YearDecisionType;
use App\Models\AcademicPeriod;
use App\Models\Assessment;
use App\Models\Grade;
use App\Models\Level;
use App\Models\SchoolClass;
use App\Models\Student;
use App\Models\TeachingAssignment;
use Illuminate\Support\Collection;

/**
 * Averages and ranks, the way report cards are computed in Togo and Burundi:
 *
 * - subject average for a period = weighted mean of the assessments, each score brought back to /20;
 * - general average = mean of the subject averages weighted by the level's coefficients;
 * - rank = position in the class by general average, ties share the rank ("2e ex aequo");
 * - annual average = mean of the period averages.
 *
 * Students absent from an assessment are left out of it rather than given 0;
 * the class council decides what to do with unjustified absences.
 */
class GradeBook
{
    public const PASS_MARK = 10.0;

    /**
     * @return array{
     *   subjects: array<int, array{assignment: TeachingAssignment, coefficient: float, min: ?float, max: ?float, mean: ?float}>,
     *   students: array<int, array{student: Student, subjects: array<int, ?float>, average: ?float, rank: ?int}>,
     *   class_mean: ?float
     * }
     */
    public function classReport(SchoolClass $class, AcademicPeriod $period, bool $publishedOnly = false): array
    {
        $assignments = $class->assignments()->with('subject')->get()
            ->sortBy(fn (TeachingAssignment $a) => $a->subject->name)->values();
        $students = $class->students();

        $grades = Grade::query()
            ->whereIn('student_id', $students->modelKeys())
            ->whereHas('assessment', fn ($query) => $query
                ->where('academic_period_id', $period->id)
                ->whereIn('teaching_assignment_id', $assignments->modelKeys())
                ->when($publishedOnly, fn ($q) => $q->whereNotNull('published_at')))
            ->with('assessment')
            ->get()
            ->groupBy(fn (Grade $g) => $g->assessment->teaching_assignment_id.'-'.$g->student_id);

        $subjects = [];
        foreach ($assignments as $assignment) {
            $subjects[$assignment->id] = ['assignment' => $assignment, 'coefficient' => $assignment->coefficient()];
        }

        $rows = [];
        foreach ($students as $student) {
            $averages = [];
            foreach ($assignments as $assignment) {
                $averages[$assignment->id] = $this->subjectAverage($grades->get($assignment->id.'-'.$student->id, collect()));
            }
            $rows[$student->id] = [
                'student' => $student,
                'subjects' => $averages,
                'average' => $this->weightedAverage($averages, $subjects),
                'rank' => null,
            ];
        }

        $this->rank($rows);

        foreach ($subjects as $id => &$subject) {
            $values = collect($rows)->pluck("subjects.{$id}")->filter(fn ($v) => $v !== null);
            $subject += [
                'min' => $values->isEmpty() ? null : round($values->min(), 2),
                'max' => $values->isEmpty() ? null : round($values->max(), 2),
                'mean' => $values->isEmpty() ? null : round($values->avg(), 2),
            ];
        }

        $means = collect($rows)->pluck('average')->filter(fn ($v) => $v !== null);

        return ['subjects' => $subjects, 'students' => $rows, 'class_mean' => $means->isEmpty() ? null : round($means->avg(), 2)];
    }

    /** @return array<int, array{student: Student, periods: array<int, ?float>, average: ?float, rank: ?int}> */
    public function yearReport(SchoolClass $class): array
    {
        $periods = AcademicPeriod::where('academic_year_id', $class->academic_year_id)->orderBy('position')->get();
        $reports = $periods->mapWithKeys(fn (AcademicPeriod $p) => [$p->id => $this->classReport($class, $p)]);

        $rows = [];
        foreach ($class->students() as $student) {
            $byPeriod = $reports->map(fn ($r) => $r['students'][$student->id]['average'] ?? null)->all();
            $known = array_filter($byPeriod, fn ($v) => $v !== null);
            $rows[$student->id] = [
                'student' => $student,
                'periods' => $byPeriod,
                'average' => $known ? round(array_sum($known) / count($known), 2) : null,
                'rank' => null,
            ];
        }

        $this->rank($rows);

        return $rows;
    }

    /** What the council would normally decide; staff can always override. */
    public function suggestDecision(?float $annualAverage, Level $level): YearDecisionType
    {
        return match (true) {
            $annualAverage === null => YearDecisionType::Pending,
            $annualAverage >= self::PASS_MARK => $level->isFinal() ? YearDecisionType::Graduated : YearDecisionType::Promoted,
            default => YearDecisionType::Repeat,
        };
    }

    /** @param Collection<int, Grade> $grades */
    public function subjectAverage(Collection $grades): ?float
    {
        $scored = $grades->filter(fn (Grade $g) => $g->score !== null);
        $weights = $scored->sum(fn (Grade $g) => $g->assessment->weight);

        if ($weights <= 0) {
            return null;
        }

        return round($scored->sum(fn (Grade $g) => $g->onTwenty() * $g->assessment->weight) / $weights, 2);
    }

    private function weightedAverage(array $averages, array $subjects): ?float
    {
        $sum = 0;
        $coefficients = 0;

        foreach ($averages as $assignmentId => $average) {
            if ($average === null) {
                continue;
            }
            $sum += $average * $subjects[$assignmentId]['coefficient'];
            $coefficients += $subjects[$assignmentId]['coefficient'];
        }

        return $coefficients > 0 ? round($sum / $coefficients, 2) : null;
    }

    /** Competition ranking: 1, 2, 2, 4… */
    private function rank(array &$rows): void
    {
        $sorted = collect($rows)->filter(fn ($r) => $r['average'] !== null)->sortByDesc('average');
        $position = 0;
        $previous = null;
        $rank = 0;

        foreach ($sorted as $id => $row) {
            $position++;
            if ($row['average'] !== $previous) {
                $rank = $position;
                $previous = $row['average'];
            }
            $rows[$id]['rank'] = $rank;
        }
    }

    /** French ordinal for report cards: 1er, 2e, 3e… with "ex aequo" handled by the caller. */
    public static function ordinal(?int $rank): string
    {
        return match (true) {
            $rank === null => '—',
            $rank === 1 => '1er',
            default => "{$rank}e",
        };
    }
}
