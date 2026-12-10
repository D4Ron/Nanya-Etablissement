<?php

namespace App\Filament\Teacher\Resources\LessonLogs;

use App\Filament\Resources\LessonLogs\LessonLogResource as BackOffice;
use App\Filament\Teacher\Resources\LessonLogs\Pages\CreateLessonLog;
use App\Filament\Teacher\Resources\LessonLogs\Pages\EditLessonLog;
use App\Filament\Teacher\Resources\LessonLogs\Pages\ListLessonLogs;
use App\Support\Portal\CurrentTeacher;
use Filament\Schemas\Schema;
use Illuminate\Database\Eloquent\Builder;

/** The back-office screen, limited to the teacher's own classes and subjects. */
class LessonLogResource extends BackOffice
{
    protected static string|\UnitEnum|null $navigationGroup = null;
    protected static ?int $navigationSort = 2;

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
        return ['index' => ListLessonLogs::route('/'), 'create' => CreateLessonLog::route('/create'), 'edit' => EditLessonLog::route('/{record}/edit')];
    }
}
