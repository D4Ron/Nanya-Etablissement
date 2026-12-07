<?php

namespace App\Notifications;

use App\Models\Assessment;
use App\Models\Grade;

class GradesPublished extends FamilyNotification
{
    public function __construct(public Assessment $assessment, public ?Grade $grade = null) {}

    protected function title(): string
    {
        return "Nouvelle note en {$this->assessment->assignment->subject->name}";
    }

    protected function body(): string
    {
        $score = match (true) {
            $this->grade === null => '',
            $this->grade->is_absent => ' — absent(e)',
            default => ' — '.rtrim(rtrim(number_format($this->grade->score, 2, ',', ''), '0'), ',')."/{$this->assessment->max_score}",
        };

        return "{$this->assessment->title} du {$this->assessment->held_on->format('d/m/Y')}{$score}.";
    }
}
