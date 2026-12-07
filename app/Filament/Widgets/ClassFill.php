<?php

namespace App\Filament\Widgets;

use App\Models\SchoolClass;
use App\Models\Student;
use App\Support\Ui\Palette;
use Filament\Facades\Filament;
use Filament\Widgets\ChartWidget;

/** How full each class of the current year is, against its capacity. */
class ClassFill extends ChartWidget
{
    protected static ?int $sort = 3;
    protected ?string $heading = 'Remplissage des classes';
    protected ?string $description = 'Inscrits et places restantes';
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

        $classes = $year
            ? SchoolClass::where('academic_year_id', $year->id)->with('level.cycle')->withCount('activeEnrolments')->get()
                ->sortBy(fn (SchoolClass $c) => sprintf('%03d-%03d-%s', $c->level->cycle->position, $c->level->position, $c->name))
                ->values()
            : collect();

        return [
            'labels' => $classes->pluck('name')->all(),
            'datasets' => [
                ['label' => 'Inscrits', 'data' => $classes->pluck('active_enrolments_count')->all(), 'backgroundColor' => Palette::at(2), 'borderRadius' => 3, 'borderWidth' => 0],
                ['label' => 'Places libres', 'data' => $classes->map(fn (SchoolClass $c) => max(0, (int) $c->capacity - $c->active_enrolments_count))->all(), 'backgroundColor' => 'rgba(168,181,178,.28)', 'borderRadius' => 3, 'borderWidth' => 0],
            ],
        ];
    }

    protected function getOptions(): array
    {
        return [
            'indexAxis' => 'y',
            'scales' => [
                'x' => ['stacked' => true, 'beginAtZero' => true, 'ticks' => ['precision' => 0], 'grid' => ['color' => 'rgba(140,140,140,.12)']],
                'y' => ['stacked' => true, 'grid' => ['display' => false]],
            ],
            'plugins' => ['legend' => ['position' => 'bottom', 'labels' => ['boxWidth' => 10, 'boxHeight' => 10]]],
        ];
    }
}
