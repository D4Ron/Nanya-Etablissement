<?php

namespace App\Filament\Widgets;

use App\Enums\EnrolmentStatus;
use App\Models\Cycle;
use App\Models\Enrolment;
use App\Models\Student;
use App\Support\Ui\Palette;
use Filament\Facades\Filament;
use Filament\Widgets\ChartWidget;

/** Girls and boys enrolled this year, per cycle. */
class HeadcountByCycle extends ChartWidget
{
    protected static ?int $sort = 2;
    protected ?string $heading = 'Effectifs par cycle';
    protected ?string $description = 'Année en cours, inscriptions actives';
    protected ?string $maxHeight = '260px';

    public static function canView(): bool
    {
        return auth()->user()?->can('viewAny', Student::class) ?? false;
    }

    protected function getType(): string
    {
        return 'bar';
    }

    protected function getData(): array
    {
        $year = Filament::getTenant()?->currentAcademicYear();
        $cycles = Cycle::orderBy('position')->get();

        $counts = $year
            ? Enrolment::query()
                ->where('enrolments.academic_year_id', $year->id)
                ->where('enrolments.status', EnrolmentStatus::Active)
                ->join('school_classes', 'school_classes.id', '=', 'enrolments.school_class_id')
                ->join('levels', 'levels.id', '=', 'school_classes.level_id')
                ->join('students', 'students.id', '=', 'enrolments.student_id')
                ->selectRaw('levels.cycle_id, students.gender, count(*) as total')
                ->groupBy('levels.cycle_id', 'students.gender')
                ->get()
            : collect();

        $series = fn (string $gender) => $cycles->map(fn (Cycle $c) => (int) $counts
            ->where('cycle_id', $c->id)->where('gender', $gender)->sum('total'))->all();

        return [
            'labels' => $cycles->pluck('name')->all(),
            'datasets' => [
                ['label' => 'Filles', 'data' => $series('F'), 'backgroundColor' => Palette::at(3), 'borderRadius' => 3, 'borderWidth' => 0, 'maxBarThickness' => 34],
                ['label' => 'Garçons', 'data' => $series('M'), 'backgroundColor' => Palette::at(0), 'borderRadius' => 3, 'borderWidth' => 0, 'maxBarThickness' => 34],
            ],
        ];
    }

    protected function getOptions(): array
    {
        return [
            'scales' => [
                'x' => ['stacked' => true, 'grid' => ['display' => false]],
                'y' => ['stacked' => true, 'beginAtZero' => true, 'ticks' => ['precision' => 0], 'grid' => ['color' => 'rgba(140,140,140,.12)']],
            ],
            'plugins' => ['legend' => ['position' => 'bottom', 'labels' => ['boxWidth' => 10, 'boxHeight' => 10]]],
        ];
    }
}
