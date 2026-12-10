<?php

namespace App\Services\Documents;

use App\Models\AcademicPeriod;
use App\Models\Payment;
use App\Models\SchoolClass;
use App\Models\Student;
use App\Services\DocumentNumber;
use App\Services\Grading\GradeBook;
use App\Support\Tenancy\TenantContext;
use Barryvdh\DomPDF\Facade\Pdf;
use Symfony\Component\HttpFoundation\StreamedResponse;

/** Report cards, receipts and school certificates, as PDF. */
class PdfDocuments
{
    public function __construct(private GradeBook $grades, private DocumentNumber $numbers) {}

    /** Report cards of a whole class (one page per student), or of one student. */
    public function reportCards(SchoolClass $class, AcademicPeriod $period, ?Student $only = null, bool $publishedOnly = false): string
    {
        $report = $this->grades->classReport($class, $period, $publishedOnly);
        $rows = $only ? array_intersect_key($report['students'], [$only->id => true]) : $report['students'];
        $class->loadMissing('level.cycle', 'academicYear', 'establishment.country');

        return $this->render('pdf.report-cards', [
            'class' => $class, 'period' => $period, 'report' => $report, 'rows' => $rows,
            'establishment' => $class->establishment, 'size' => count($report['students']),
        ]);
    }

    public function receipt(Payment $payment): string
    {
        $payment->loadMissing('invoice.student', 'invoice.establishment.country', 'invoice.enrolment.schoolClass', 'receiver');

        return $this->render('pdf.receipt', ['payment' => $payment, 'invoice' => $payment->invoice, 'establishment' => $payment->invoice->establishment]);
    }

    public function certificate(Student $student): string
    {
        $student->loadMissing('establishment.country', 'currentEnrolment.schoolClass.level', 'currentEnrolment.academicYear');

        return $this->render('pdf.certificate', [
            'student' => $student,
            'establishment' => $student->establishment,
            'number' => $this->numbers->next($student->establishment, 'certificate', 'ATT'),
        ]);
    }

    public function download(string $pdf, string $filename): StreamedResponse
    {
        return response()->streamDownload(fn () => print($pdf), $filename, ['Content-Type' => 'application/pdf']);
    }

    private function render(string $view, array $data): string
    {
        $data['logo'] = public_path('brand/nece-on-light.png');

        return Pdf::loadView($view, $data)->setPaper('a4')->output();
    }
}
