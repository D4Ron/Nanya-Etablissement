<?php

namespace App\Filament\Resources\Teachers;

use App\Enums\StaffPosition;
use App\Filament\Resources\Teachers\Pages\CreateTeacher;
use App\Filament\Resources\Teachers\Pages\EditTeacher;
use App\Filament\Resources\Teachers\Pages\ListTeachers;
use App\Models\StaffProfile;
use BackedEnum;
use Filament\Actions\EditAction;
use Filament\Facades\Filament;
use Filament\Forms\Components\DatePicker;
use Filament\Forms\Components\Select;
use Filament\Forms\Components\TextInput;
use Filament\Resources\Resource;
use Filament\Schemas\Components\Section;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Filters\SelectFilter;
use Filament\Tables\Table;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Validation\Rules\Unique;

/** Module C: teachers and agents, their subjects and their teaching load. */
class TeacherResource extends Resource
{
    protected static ?string $model = StaffProfile::class;
    protected static ?string $slug = 'enseignants';
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedBriefcase;
    protected static string|\UnitEnum|null $navigationGroup = 'Pédagogie';
    protected static ?int $navigationSort = 2;
    protected static ?string $modelLabel = 'enseignant ou agent';
    protected static ?string $pluralModelLabel = 'Enseignants et agents';
    protected static bool $hasTitleCaseModelLabel = false;

    public static function getRecordTitle(?Model $record): string
    {
        return $record?->name ?? static::getModelLabel();
    }

    public static function form(Schema $schema): Schema
    {
        return $schema->components([
            Section::make('Fiche')->columns(2)->columnSpanFull()->schema([
                Select::make('user_id')->label('Compte (membre du personnel)')->required()->searchable()
                    ->options(fn () => Filament::getTenant()->users()->orderBy('name')->pluck('name', 'users.id'))
                    ->unique(ignoreRecord: true, modifyRuleUsing: fn (Unique $rule) => $rule->where('establishment_id', Filament::getTenant()->getKey()))
                    ->helperText('Ajoutez d’abord la personne dans « Personnel » pour lui créer un accès.'),
                Select::make('position')->label('Poste')->options(StaffPosition::class)->default(StaffPosition::Teacher)->required(),
                Select::make('contract_type')->label('Contrat')->options(StaffProfile::CONTRACTS)->default('full_time')->required(),
                TextInput::make('employee_number')->label('N° matricule agent'),
                TextInput::make('qualification')->label('Diplôme / qualification'),
                DatePicker::make('hired_on')->label('Date d’embauche'),
                TextInput::make('max_weekly_hours')->label('Volume horaire max. (h / sem.)')->numeric()->minValue(1)->maxValue(40),
                Select::make('subjects')->label('Matières enseignées')->relationship('subjects', 'name')->multiple()->preload()->columnSpanFull(),
            ]),
        ]);
    }

    public static function table(Table $table): Table
    {
        return $table
            ->modifyQueryUsing(fn (Builder $query) => $query->with(['user', 'subjects'])->withSum('assignments', 'weekly_hours'))
            ->columns([
                TextColumn::make('user.name')->label('Nom')->searchable()->sortable()->weight('medium'),
                TextColumn::make('position')->label('Poste'),
                TextColumn::make('contract_type')->label('Contrat')->formatStateUsing(fn ($state) => StaffProfile::CONTRACTS[$state] ?? $state),
                TextColumn::make('subjects.name')->label('Matières')->badge()->color('gray'),
                TextColumn::make('assignments_sum_weekly_hours')->label('Charge (h / sem.)')->alignEnd()
                    ->formatStateUsing(fn ($state, StaffProfile $record) => (float) $state.($record->max_weekly_hours ? " / {$record->max_weekly_hours}" : '')),
                TextColumn::make('user.phone')->label('Téléphone')->placeholder('—')->toggleable(),
            ])
            ->filters([SelectFilter::make('contract_type')->label('Contrat')->options(StaffProfile::CONTRACTS), SelectFilter::make('position')->label('Poste')->options(StaffPosition::class)])
            ->recordActions([EditAction::make()]);
    }

    public static function getPages(): array
    {
        return ['index' => ListTeachers::route('/'), 'create' => CreateTeacher::route('/create'), 'edit' => EditTeacher::route('/{record}/edit')];
    }
}
