<?php

namespace App\Filament\Resources\BankSlips;

use App\Enums\BankSlipStatus;
use App\Filament\Resources\BankSlips\Pages\CreateBankSlip;
use App\Filament\Resources\BankSlips\Pages\EditBankSlip;
use App\Filament\Resources\BankSlips\Pages\ListBankSlips;
use App\Models\BankSlip;
use App\Models\BankStatementLine;
use App\Models\Invoice;
use BackedEnum;
use Filament\Actions\Action;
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
use Filament\Tables\Filters\Filter;
use Filament\Tables\Filters\SelectFilter;
use Filament\Tables\Table;
use Illuminate\Database\Eloquent\Builder;

/** Bank slips brought by students. They count only once the bank statement confirms them. */
class BankSlipResource extends Resource
{
    protected static ?string $model = BankSlip::class;

    protected static ?string $slug = 'bordereaux';

    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedDocumentMagnifyingGlass;

    protected static string|\UnitEnum|null $navigationGroup = 'Finances';

    protected static ?int $navigationSort = 2;

    protected static ?string $modelLabel = 'bordereau';

    protected static ?string $pluralModelLabel = 'Bordereaux bancaires';

    protected static bool $hasTitleCaseModelLabel = false;

    protected static ?string $recordTitleAttribute = 'reference';

    private static function invoiceLabel(Invoice $invoice): string
    {
        return "{$invoice->student->full_name} — {$invoice->student->matricule} (reste ".$invoice->establishment->country->formatMoney($invoice->balance).')';
    }

    public static function getNavigationBadge(): ?string
    {
        return (string) BankSlip::where('status', BankSlipStatus::Pending)->count() ?: null;
    }

    /** A confirmed slip is an accounting record: no more editing. */
    public static function canEdit($record): bool
    {
        return $record->status === BankSlipStatus::Pending && parent::canEdit($record);
    }

    public static function form(Schema $schema): Schema
    {
        return $schema->components([
            Section::make()->columns(2)->columnSpanFull()->schema([
                Select::make('invoice_id')->label('Étudiant')->required()->searchable()
                    ->getSearchResultsUsing(fn (string $search) => Invoice::with('student')
                        ->whereHas('student', fn ($query) => $query->whereLike('last_name', "%{$search}%")->orWhereLike('first_name', "%{$search}%")->orWhereLike('matricule', "%{$search}%"))
                        ->limit(30)->get()->mapWithKeys(fn (Invoice $i) => [$i->id => self::invoiceLabel($i)])->all())
                    ->getOptionLabelUsing(fn ($value) => ($i = Invoice::with('student')->find($value)) ? self::invoiceLabel($i) : null),
                TextInput::make('bank')->label('Banque')->required()->datalist(fn () => BankSlip::distinct()->pluck('bank')->merge(BankStatementLine::distinct()->pluck('bank'))->unique()->values()->all()),
                TextInput::make('reference')->label('N° du bordereau')->required()
                    ->rule(fn ($get, ?BankSlip $record) => function (string $attribute, $value, \Closure $fail) use ($get, $record) {
                        $key = BankSlip::key($value);
                        if ($key === null) {
                            $fail('Numéro de bordereau invalide.');
                        } elseif ($known = BankSlip::with('invoice.student')->where('bank', $get('bank'))->where('reference_key', $key)->when($record, fn ($query) => $query->whereKeyNot($record->id))->first()) {
                            $fail('Ce bordereau a déjà été présenté par '.$known->invoice->student->full_name.'.');
                        }
                    }),
                TextInput::make('amount')->label('Montant')->numeric()->minValue(1)->required()->suffix(fn () => Filament::getTenant()->country->currency_symbol),
                DatePicker::make('paid_on')->label('Date du versement')->maxDate(today())->required(),
                TextInput::make('payer_name')->label('Versé par'),
            ]),
        ]);
    }

    public static function table(Table $table): Table
    {
        return $table
            ->columns([
                TextColumn::make('paid_on')->label('Versé le')->date('d/m/Y')->sortable(),
                TextColumn::make('invoice.student.full_name')->label('Étudiant')->weight('medium'),
                TextColumn::make('bank')->label('Banque'),
                TextColumn::make('reference')->label('N°')->fontFamily('mono')->searchable(),
                TextColumn::make('amount')->label('Montant')->alignEnd()->formatStateUsing(fn ($state) => Filament::getTenant()->country->formatMoney((float) $state)),
                TextColumn::make('status')->label('Statut')->badge(),
                TextColumn::make('issue')->label('À noter')->wrap()->color('danger')->placeholder('—'),
                TextColumn::make('recorder.name')->label('Saisi par')->toggleable(isToggledHiddenByDefault: true),
            ])
            ->modifyQueryUsing(fn (Builder $query) => $query->with(['invoice.student', 'recorder']))
            ->defaultSort('created_at', 'desc')
            ->filters([
                SelectFilter::make('status')->label('Statut')->options(BankSlipStatus::class),
                Filter::make('issue')->label('Avec un problème')->query(fn (Builder $query) => $query->whereNotNull('issue')),
            ])
            ->recordActions([
                Action::make('reject')->label('Rejeter')->color('danger')->icon(Heroicon::OutlinedXCircle)
                    ->visible(fn (BankSlip $record) => $record->status === BankSlipStatus::Pending)
                    ->authorize('update')
                    ->schema([TextInput::make('reason')->label('Motif')->required()])
                    ->action(fn (BankSlip $record, array $data) => $record->update(['status' => BankSlipStatus::Rejected, 'issue' => $data['reason']])),
                EditAction::make(),
            ]);
    }

    public static function getPages(): array
    {
        return ['index' => ListBankSlips::route('/'), 'create' => CreateBankSlip::route('/create'), 'edit' => EditBankSlip::route('/{record}/edit')];
    }
}
