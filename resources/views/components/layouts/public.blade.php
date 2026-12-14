@props(['title' => null, 'wide' => false])
<!doctype html>
<html lang="fr">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>{{ $title ?? 'Nanya Établissement' }}</title>
    <link rel="icon" href="{{ asset('favicon.png') }}">
    <style>
        :root { --ink: #1f2b37; --paper: #f6f4ef; --gold: #b8883e; --green: #4f7a5a; --muted: #5d6873; --rule: #ddd8cd; }
        * { box-sizing: border-box; }
        body { margin: 0; min-height: 100vh; font-family: "Instrument Sans", system-ui, sans-serif; color: var(--ink); background: var(--paper); font-size: 17px; line-height: 1.55; }
        main { width: min(34rem, 92vw); margin: 0 auto; padding: 3rem 0 4rem; }
        main.wide { width: min(46rem, 92vw); }
        .logo { height: 2.8rem; }
        h1 { font-size: clamp(1.5rem, 3vw, 2rem); margin: 1.4rem 0 .5rem; letter-spacing: -.01em; }
        h2 { font-size: 1.15rem; margin: 2rem 0 .4rem; }
        p, li { color: #36424d; }
        .muted { color: var(--muted); font-size: .92rem; }
        .card { background: #fffefb; border: 1px solid var(--rule); border-radius: 12px; padding: 1.4rem 1.4rem 1.5rem; margin-top: 1.4rem; }
        label { display: block; font-weight: 600; font-size: .92rem; margin: 1rem 0 .35rem; }
        input { width: 100%; height: 3rem; border: 1px solid #cfc8ba; border-radius: 8px; padding: 0 .8rem; font: inherit; background: #fff; }
        input:focus { outline: 2px solid var(--green); outline-offset: 1px; }
        button, .btn { display: inline-flex; align-items: center; justify-content: center; height: 3rem; padding: 0 1.4rem; margin-top: 1.3rem; border: 0; border-radius: 8px; background: var(--green); color: #fff; font: inherit; font-weight: 600; cursor: pointer; text-decoration: none; }
        .btn.line { background: transparent; color: var(--ink); border: 1px solid #cfc8ba; }
        .err { color: #b42318; font-size: .92rem; margin-top: .4rem; }
        .ok { color: var(--green); }
        .status { font-size: 1.6rem; font-weight: 600; margin: .3rem 0; }
        a { color: var(--green); }
        footer { margin-top: 2.5rem; font-size: .85rem; color: #8b939b; }
    </style>
</head>
<body>
<main class="{{ $wide ?? false ? 'wide' : '' }}">
    <a href="{{ url('/') }}"><img class="logo" src="{{ asset('brand/nece-on-light.png') }}" alt="NECE — accueil"></a>
    {{ $slot }}
    <footer>© {{ date('Y') }} Groupe Nanya · <a href="{{ route('privacy') }}">Confidentialité</a></footer>
</main>
</body>
</html>
