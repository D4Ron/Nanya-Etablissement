<?php

namespace App\Filament\Shared;

use App\Models\AcademicPeriod;
use App\Models\Payment;
use App\Models\Student;
use App\Services\Documents\PdfDocuments;
use App\Services\Portal\StudentOverview;
use App\Support\Tenancy\TenantContext;
use Filament\Actions\Action;
use Filament\Forms\Components\Select;
use Filament\Pages\Page;
use Filament\Panel;
use Filament\Support\Icons\Heroicon;
use Illuminate\Support\Collection;
use Symfony\Component\HttpFoundation\StreamedResponse;

/**
 * Home page of the parent and student spaces. The child shown is always
 * resolved again from the signed-in user's own links, never trusted from
 * the browser.
 */
abstract class FamilyHome extends Page
{
    protected string $view = 'portal.family-home';
    protected static string|\BackedEnum|null $navigationIcon = Heroicon::OutlinedHome;

    public ?int $childId = null;

    /** Children this user may see. */
    abstract protected function children(): Collection;

    abstract public function audience(): string;

    public static function getRoutePath(Panel $panel): string
    {
        return '/';
    }

    public function mount(): void
    {
        $this->childId = $this->children()->first()?->id;
    }

    public function child(): ?Student
    {
        $children = $this->children();

        return $children->firstWhere('id', $this->childId) ?? $children->first();
    }

    public function selectChild(int $id): void
    {
        $this->childId = $id;
    }

    protected function getViewData(): array
    {
        $child = $this->child();

        return [
            'children' => $this->children(),
            'data' => $child ? app(StudentOverview::class)->for($child) : null,
            'audience' => $this->audience(),
        ];
    }

    protected function getHeaderActions(): array
    {
        return [
            Action::make('reportCard')->label('Bulletin (PDF)')->icon(Heroicon::OutlinedDocumentArrowDown)->color('gray')
                ->visible(fn () => $this->child()?->currentEnrolment !== null)
                ->schema(fn () => [Select::make('period')->label('Période')->required()
                    ->options(fn () => app(TenantContext::class)->run($this->child()->establishment,
                        fn () => AcademicPeriod::where('academic_year_id', $this->child()->currentEnrolment->academic_year_id)->orderBy('position')->pluck('name', 'id')))])
                ->modalSubmitActionLabel('Télécharger')
                ->action(function (array $data, PdfDocuments $pdf) {
                    $child = $this->child();

                    return app(TenantContext::class)->run($child->establishment, function () use ($child, $data, $pdf) {
                        $period = AcademicPeriod::findOrFail($data['period']);

                        return $pdf->download($pdf->reportCards($child->currentEnrolment->schoolClass, $period, $child, publishedOnly: true),
                            "bulletin-{$child->matricule}-{$period->name}.pdf");
                    });
                }),
        ];
    }

    public function downloadReceipt(int $paymentId): StreamedResponse
    {
        $child = $this->child();

        return app(TenantContext::class)->run($child->establishment, function () use ($child, $paymentId) {
            $payment = Payment::whereKey($paymentId)->whereHas('invoice', fn ($query) => $query->where('student_id', $child->id))->firstOrFail();
            $pdf = app(PdfDocuments::class);

            return $pdf->download($pdf->receipt($payment), "recu-{$payment->receipt_number}.pdf");
        });
    }
}
