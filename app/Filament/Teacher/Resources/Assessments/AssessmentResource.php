<?php

namespace App\Filament\Teacher\Resources\Assessments;

use App\Filament\Resources\Assessments\AssessmentResource as BackOffice;
use App\Filament\Teacher\Resources\Assessments\Pages\CreateAssessment;
use App\Filament\Teacher\Resources\Assessments\Pages\EditAssessment;
use App\Filament\Teacher\Resources\Assessments\Pages\ListAssessments;
use App\Support\Portal\CurrentTeacher;
use Filament\Schemas\Schema;
use Illuminate\Database\Eloquent\Builder;

/** The back-office screen, limited to the teacher's own classes and subjects. */
class AssessmentResource extends BackOffice
{
    protected static string|\UnitEnum|null $navigationGroup = null;
    protected static ?int $navigationSort = 1;

    public static function getEloquentQuery(): Builder
    {
        return parent::getEloquentQuery()->whereHas('assignment', fn ($query) => $query->where('staff_profile_id', CurrentTeacher::id()));
    }

    public static function form(Schema $schema): Schema
    {
        return $schema->components(static::formSchema(CurrentTeacher::id()));
    }

    public static function getPages(): array
    {
        return ['index' => ListAssessments::route('/'), 'create' => CreateAssessment::route('/create'), 'edit' => EditAssessment::route('/{record}/edit')];
    }
}
