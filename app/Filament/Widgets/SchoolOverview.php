<?php

namespace App\Filament\Widgets;

use App\Enums\EnrolmentStatus;
use App\Models\Enrolment;
use App\Models\Guardian;
use App\Models\SchoolClass;
use App\Models\Student;
use Filament\Facades\Filament;
use Filament\Widgets\StatsOverviewWidget;
use Filament\Widgets\StatsOverviewWidget\Stat;

/** Headline figures of the current school year. */
class SchoolOverview extends StatsOverviewWidget
{
    protected static ?int $sort = 1;

    public static function canView(): bool
    {
        return auth()->user()?->can('viewAny', Student::class) ?? false;
    }

    protected function getStats(): array
    {
        $year = Filament::getTenant()?->currentAcademicYear();

        if (! $year) {
            return [Stat::make('Année scolaire', 'Aucune année en cours')
                ->description('Créez une année et marquez-la « en cours ».')];
        }

        $enrolled = Enrolment::where('academic_year_id', $year->id)->where('status', EnrolmentStatus::Active)->count();
        $classes = SchoolClass::where('academic_year_id', $year->id)->count();
        $capacity = (int) SchoolClass::where('academic_year_id', $year->id)->sum('capacity');
        $girls = Enrolment::where('academic_year_id', $year->id)->where('status', EnrolmentStatus::Active)
            ->whereHas('student', fn ($query) => $query->where('gender', 'F'))->count();
        $notEnrolled = Student::where('status', 'active')->whereDoesntHave('enrolments', fn ($query) => $query->where('academic_year_id', $year->id))->count();

        return [
            Stat::make('Inscrits '.$year->name, number_format($enrolled, 0, ',', ' '))
                ->description($enrolled ? round($girls / $enrolled * 100).' % de filles' : '—'),
            Stat::make('Classes ouvertes', $classes)
                ->description($capacity ? 'Remplissage '.round($enrolled / $capacity * 100).' %' : 'Capacités non renseignées'),
            Stat::make('À réinscrire', $notEnrolled)
                ->description($notEnrolled ? 'Dossiers actifs sans classe cette année' : 'Tout le monde a une classe'),
            Stat::make('Parents et tuteurs', Guardian::count())
                ->description('Contacts enregistrés'),
        ];
    }
}
