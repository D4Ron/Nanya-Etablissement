@props(['items', 'show' => 'class', 'compact' => false])
@php($grid = \App\Support\Timetable\WeekGrid::build($items))
<div class="ny-week {{ $compact ? 'is-compact' : '' }}">
    @if (empty($grid['rows']))
        <p class="ny-week-empty">Aucun cours planifié.</p>
    @else
        <table>
            <thead><tr><th></th>@foreach ($grid['days'] as $day)<th>{{ $day }}</th>@endforeach</tr></thead>
            <tbody>
            @foreach ($grid['rows'] as $row)
                <tr>
                    <th class="ny-week-time">{{ $row['time'] }}</th>
                    @foreach ($row['cells'] as $cell)
                        <td>
                            @foreach ($cell as $slot)
                                <div class="ny-week-slot" style="--hue: {{ crc32($slot->assignment->subject->name) % 360 }}">
                                    <b>{{ $slot->assignment->subject->name }}</b>
                                    <span>
                                        @if ($show === 'class'){{ $slot->assignment->schoolClass->name }}@else{{ $slot->assignment->teacher?->name ?? 'À pourvoir' }}@endif
                                        @if ($slot->room) · {{ $slot->room->name }}@endif
                                    </span>
                                </div>
                            @endforeach
                        </td>
                    @endforeach
                </tr>
            @endforeach
            </tbody>
        </table>
    @endif
</div>
<style>
    .ny-week{overflow-x:auto}
    .ny-week table{width:100%;border-collapse:collapse;font-size:.85rem;min-width:640px}
    .ny-week th{font-weight:600;text-align:left;padding:.5rem;border-bottom:1px solid rgba(127,127,127,.25);font-size:.75rem;text-transform:uppercase;letter-spacing:.06em;opacity:.75}
    .ny-week td{vertical-align:top;padding:.35rem;border-bottom:1px solid rgba(127,127,127,.12);width:18%}
    .ny-week .ny-week-time{font-family:ui-monospace,monospace;font-size:.75rem;white-space:nowrap;text-transform:none;letter-spacing:0;border-bottom:1px solid rgba(127,127,127,.12)}
    .ny-week-slot{border-radius:4px;padding:.45rem .55rem;background:hsl(var(--hue) 32% 55% / .14);border:1px solid hsl(var(--hue) 30% 50% / .25)}
    .ny-week-slot b{display:block;font-weight:600}
    .ny-week-slot span{display:block;font-size:.75rem;opacity:.75}
    .ny-week.is-compact table{min-width:0}
    .ny-week-empty{opacity:.6;padding:1rem 0}
</style>
