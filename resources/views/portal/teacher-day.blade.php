<x-filament-panels::page>
    <div class="ny-day">
        <section class="ny-today">
            <h2 class="ny-h">Aujourd’hui</h2>
            @forelse ($today as $slot)
                <div class="ny-lesson" style="--hue: {{ crc32($slot->assignment->subject->name) % 360 }}">
                    <span class="ny-lesson-time">{{ $slot->hours }}</span>
                    <b>{{ $slot->assignment->schoolClass->name }}</b>
                    <span>{{ $slot->assignment->subject->name }}@if ($slot->room) · {{ $slot->room->name }}@endif</span>
                </div>
            @empty
                <p class="ny-muted">Pas de cours aujourd’hui.</p>
            @endforelse
        </section>
        <section class="ny-tograde">
            <h2 class="ny-h">À corriger ou publier</h2>
            @forelse ($toGrade as $a)
                <a class="ny-row" href="{{ \App\Filament\Teacher\Resources\Assessments\AssessmentResource::getUrl('index') }}">
                    <span><b>{{ $a->title }}</b><br><small>{{ $a->assignment->schoolClass->name }} · {{ $a->assignment->subject->name }} · {{ $a->held_on->format('d/m') }}</small></span>
                    <span class="ny-pill">{{ $a->grades_count }} / {{ $a->assignment->schoolClass->students()->count() }}</span>
                </a>
            @empty
                <p class="ny-muted">Tout est publié.</p>
            @endforelse
        </section>
    </div>

    {{ $this->table }}

    <x-filament::section heading="Ma semaine" collapsible>
        <x-week-grid :items="$week" show="class" compact />
    </x-filament::section>
</x-filament-panels::page>
