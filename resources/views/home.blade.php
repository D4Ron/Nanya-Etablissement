<!doctype html>
<html lang="fr">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Nanya Établissement</title>
    <link rel="icon" href="{{ asset('favicon.png') }}">
    <style>
        :root { --ink: #1f2b37; --paper: #f6f4ef; --gold: #b8883e; }
        * { box-sizing: border-box; }
        body { margin: 0; min-height: 100vh; display: grid; place-items: center; font-family: "Instrument Sans", system-ui, sans-serif; color: var(--ink); background: var(--paper); }
        main { width: min(56rem, 92vw); padding: 3rem 0; }
        .logo { height: 3.2rem; }
        h1 { font-size: clamp(1.6rem, 3vw, 2.3rem); margin: 1.6rem 0 .4rem; letter-spacing: -.01em; }
        p.lead { margin: 0 0 2.4rem; color: #5d6873; }
        svg.chalk { display: block; width: 11rem; height: 12px; margin: .2rem 0 1.4rem; fill: none; stroke: var(--gold); stroke-width: 2.5; stroke-linecap: round; stroke-dasharray: 200; stroke-dashoffset: 200; animation: draw 1s .2s ease-out forwards; }
        @keyframes draw { to { stroke-dashoffset: 0; } }
        .spaces { display: grid; grid-template-columns: repeat(auto-fit, minmax(min(21rem, 100%), 1fr)); gap: 1px; background: #ddd8cd; border: 1px solid #ddd8cd; }
        a.space { display: block; padding: 1.5rem 1.4rem 1.7rem; background: var(--paper); color: inherit; text-decoration: none; transition: background .2s; }
        a.space:hover { background: #fff; }
        a.space b { display: block; font-size: 1.1rem; margin-bottom: .35rem; }
        a.space span { color: #5d6873; font-size: .92rem; line-height: 1.45; }
        a.space i { display: block; font-style: normal; margin-top: 1rem; color: var(--gold); font-weight: 600; }
        footer { margin-top: 2rem; font-size: .8rem; color: #8b939b; }
        @media (prefers-reduced-motion: reduce) { svg.chalk { animation: none; stroke-dashoffset: 0; } }
    </style>
</head>
<body>
<main>
    <img class="logo" src="{{ asset('brand/nece-on-light.png') }}" alt="NECE">
    <h1>Nanya Établissement</h1>
    <svg class="chalk" viewBox="0 0 180 12" preserveAspectRatio="none" aria-hidden="true"><path d="M2 8 C 40 2, 90 11, 130 5 S 170 6, 178 4" /></svg>
    <p class="lead">Choisissez votre espace.</p>
    <div class="spaces">
        <a class="space" href="{{ url('/admin') }}"><b>Administration</b><span>Direction, secrétariat et comptabilité.</span><i>Entrer →</i></a>
        <a class="space" href="{{ url('/enseignant') }}"><b>Enseignants</b><span>Appel, notes, cahier de texte, emploi du temps.</span><i>Entrer →</i></a>
        <a class="space" href="{{ url('/parent') }}"><b>Parents</b><span>Notes, absences, devoirs et paiements de vos enfants.</span><i>Entrer →</i></a>
        <a class="space" href="{{ url('/eleve') }}"><b>Élèves et étudiants</b><span>Ton emploi du temps, tes devoirs et tes notes.</span><i>Entrer →</i></a>
    </div>
    <p style="margin-top:1.6rem">Parent ou étudiant sans accès ? <a href="{{ route('family-signup') }}" style="color:var(--gold);font-weight:600">Créez-le avec votre numéro de téléphone</a>.</p>
    <footer>© {{ date('Y') }} Groupe Nanya · <a href="{{ route('privacy') }}" style="color:inherit">Confidentialité</a></footer>
</main>
</body>
</html>
