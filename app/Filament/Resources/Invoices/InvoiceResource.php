<?php

namespace App\Filament\Resources\Invoices;

use App\Filament\Resources\Invoices\Pages\ListInvoices;
use App\Filament\Resources\Invoices\Pages\ViewInvoice;
use App\Filament\Resources\Invoices\RelationManagers\PaymentsRelationManager;
use App\Filament\Shared\Options;
use App\Filament\Shared\PaymentAction;
use App\Models\Invoice;
use BackedEnum;
use Filament\Actions\ViewAction;
use Filament\Facades\Filament;
use Filament\Infolists\Components\RepeatableEntry;
use Filament\Infolists\Components\TextEntry;
use Filament\Resources\Resource;
use Filament\Schemas\Components\Section;
use Filament\Schemas\Schema;
use Filament\Support\Icons\Heroicon;
use Filament\Tables\Columns\TextColumn;
use Filament\Tables\Filters\Filter;
use Filament\Tables\Filters\SelectFilter;
use Filament\Tables\Table;
use Illuminate\Database\Eloquent\Builder;

/** E2–E4: invoices, balances and collections. */
class InvoiceResource extends Resource
{
    protected static ?string $model = Invoice::class;
    protected static ?string $slug = 'factures';
    protected static string|BackedEnum|null $navigationIcon = Heroicon::OutlinedDocumentCurrencyDollar;
    protected static string|\UnitEnum|null $navigationGroup = 'Finances';
    protected static ?int $navigationSort = 1;
    protected static ?string $modelLabel = 'facture';
    protected static ?string $pluralModelLabel = 'Factures et paiements';
    protected static bool $hasTitleCaseModelLabel = false;
    protected static ?string $recordTitleAttribute = 'number';

    public static function canCreate(): bool { return false; }

    public static function money(float $amount): string
    {
        return Filament::getTenant()->country->formatMoney($amount);
    }

    public static function infolist(Schema $schema): Schema
    {
        return $schema->components([
            Section::make('Facture')->columns(4)->columnSpanFull()->schema([
                TextEntry::make('number')->label('N°'),
                TextEntry::make('student.full_name')->label('Élève'),
                TextEntry::make('enrolment.schoolClass.name')->label('Classe'),
                TextEntry::make('issued_on')->label('Émise le')->date('d/m/Y'),
                TextEntry::make('total')->label('Total')->formatStateUsing(fn ($state) => static::money((float) $state)),
                TextEntry::make('paid')->label('Payé')->formatStateUsing(fn ($state) => static::money((float) $state)),
                TextEntry::make('balance')->label('Reste à payer')->weight('bold')->formatStateUsing(fn ($state) => static::money((float) $state)),
                TextEntry::make('overdue')->label('En retard aujourd’hui')->getStateUsing(fn (Invoice $record) => $record->overdueAt())
                    ->formatStateUsing(fn ($state) => static::money((float) $state))->color(fn ($state) => $state > 0 ? 'danger' : null),
            ]),
            Section::make('Échéancier')->columnSpanFull()->schema([
                RepeatableEntry::make('lines')->hiddenLabel()->columns(3)->schema([
                    TextEntry::make('label')->hiddenLabel(),
                    TextEntry::make('due_on')->hiddenLabel()->date('d/m/Y')->placeholder('—'),
                    TextEntry::make('amount')->hiddenLabel()->alignEnd()->formatStateUsing(fn ($state) => static::money((float) $state)),
                ]),
            ]),
        ]);
    }

    public static function table(Table $table): Table
    {
        return $table
            ->modifyQueryUsing(fn (Builder $query) => $query->with(['student', 'enrolment.schoolClass', 'lines', 'establishment.country']))
            ->defaultSort('number', 'desc')
            ->columns([
                TextColumn::make('number')->label('N°')->fontFamily('mono')->searchable(),
                TextColumn::make('student.full_name')->label('Élève')->weight('medium')
                    ->searchable(query: fn (Builder $query, string $search) => $query->whereHas('student', fn ($s) => $s->whereLike('last_name', "%{$search}%")->orWhereLike('first_name', "%{$search}%")->orWhereLike('matricule', "%{$search}%"))),
                TextColumn::make('enrolment.schoolClass.name')->label('Classe'),
                TextColumn::make('total')->label('Total')->alignEnd()->formatStateUsing(fn ($state) => static::money((float) $state)),
                TextColumn::make('paid')->label('Payé')->alignEnd()->formatStateUsing(fn ($state) => static::money((float) $state)),
                TextColumn::make('balance')->label('Reste')->alignEnd()->weight('medium')
                    ->formatStateUsing(fn ($state) => static::money((float) $state))
                    ->color(fn (Invoice $record) => $record->overdueAt() > 0 ? 'danger' : ($record->balance > 0 ? null : 'success'))
                    ->description(fn (Invoice $record) => $record->overdueAt() > 0 ? 'dont '.static::money($record->overdueAt()).' en retard' : null),
            ])
            ->filters([
                SelectFilter::make('class')->label('Classe')->options(fn () => Options::currentClasses())
                    ->query(fn (Builder $query, array $data) => $query->when($data['value'] ?? null,
                        fn ($query, $id) => $query->whereHas('enrolment', fn ($e) => $e->where('school_class_id', $id)))),
                Filter::make('unpaid')->label('Reste à payer')->query(fn (Builder $query) => $query->whereColumn('paid', '<', 'total')),
                Filter::make('overdue')->label('En retard')->query(fn (Builder $query) => $query->whereColumn('paid', '<', 'total')
                    ->whereRaw('paid < (select coalesce(sum(amount), 0) from invoice_lines where invoice_lines.invoice_id = invoices.id and due_on <= ?)', [today()->toDateString()])),
            ])
            ->recordActions([PaymentAction::make(), ViewAction::make()]);
    }

    public static function getRelations(): array
    {
        return [PaymentsRelationManager::class];
    }

    public static function getPages(): array
    {
        return ['index' => ListInvoices::route('/'), 'view' => ViewInvoice::route('/{record}')];
    }
}
