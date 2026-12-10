<table class="head"><tr>
    <td style="width:62px"><img class="logo" src="{{ $logo }}"></td>
    <td>
        <h1>{{ $establishment->name }}</h1>
        <small>{{ $establishment->city }}{{ $establishment->country ? ' · '.$establishment->country->name : '' }}{{ $establishment->phone ? ' · '.$establishment->phone : '' }}</small>
        @isset($sub)<small>{{ $sub }}</small>@endisset
    </td>
    <td class="doc"><b>{{ $title }}</b>@isset($right)<small>{{ $right }}</small>@endisset</td>
</tr></table>
