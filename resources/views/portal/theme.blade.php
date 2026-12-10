{{-- Shared portal look, tuned per audience: teachers get a dense desk, parents large calm type, pupils a livelier page. --}}
<style>
    .ny-h { font-size: .8rem; text-transform: uppercase; letter-spacing: .08em; opacity: .65; margin: 0 0 .6rem; font-weight: 600; }
    .ny-muted { opacity: .6; }
    .ny-row { display: flex; justify-content: space-between; gap: 1rem; align-items: center; padding: .6rem 0; border-bottom: 1px dashed rgba(127,127,127,.22); }
    .ny-row:last-child { border-bottom: 0; }
    .ny-row small { opacity: .65; }
    .ny-row.is-paid { color: rgb(var(--primary-700, 60 90 70)); }
    .ny-pill { white-space: nowrap; font-variant-numeric: tabular-nums; padding: .15rem .6rem; border-radius: 99px; border: 1px solid rgba(127,127,127,.3); font-size: .85em; }
    .ny-link { text-decoration: underline; margin-left: .4rem; color: var(--primary-600); }
    .ny-lesson { display: grid; grid-template-columns: 7.5rem 1fr; column-gap: 1rem; padding: .55rem .2rem; border-bottom: 1px solid rgba(127,127,127,.15); }
    .ny-lesson > span:last-child { grid-column: 2; opacity: .7; font-size: .9em; }
    .ny-lesson-time { grid-row: span 2; font-variant-numeric: tabular-nums; color: hsl(var(--hue) 35% 42%); font-weight: 600; }
    .ny-day { display: grid; grid-template-columns: 1.2fr 1fr; gap: 2rem; }
    @media (max-width: 900px) { .ny-day, .ny-cols { grid-template-columns: 1fr !important; } }
    .ny-cols { display: grid; grid-template-columns: 1fr 1fr; gap: 1.5rem; }

    .ny-kids { display: flex; gap: .75rem; flex-wrap: wrap; }
    .ny-kid { display: flex; align-items: center; gap: .7rem; padding: .55rem 1rem .55rem .55rem; border-radius: 99px; border: 1.5px solid rgba(127,127,127,.25); background: transparent; text-align: left; }
    .ny-kid small { display: block; opacity: .65; font-size: .8em; }
    .ny-kid.is-on { border-color: var(--primary-600); background: color-mix(in srgb, var(--primary-500) 10%, transparent); }
    .ny-kid-initial { width: 2.3rem; height: 2.3rem; display: grid; place-items: center; border-radius: 50%; background: var(--primary-600); color: white; font-weight: 700; }

    .ny-who { position: relative; padding-bottom: .9rem; }
    .ny-who h2 { font-size: 1.6rem; font-weight: 700; letter-spacing: -.01em; }
    .ny-who p { opacity: .7; }
    .ny-chalk { position: absolute; left: 0; bottom: 0; width: 15rem; height: 14px; fill: none; stroke: var(--primary-500); stroke-width: 2.5; stroke-linecap: round;
        stroke-dasharray: 260; stroke-dashoffset: 260; animation: ny-draw 1.1s .25s ease-out forwards; }
    @keyframes ny-draw { to { stroke-dashoffset: 0; } }
    @media (prefers-reduced-motion: reduce) { .ny-chalk { animation: none; stroke-dashoffset: 0; } }

    .ny-facts { display: grid; grid-template-columns: repeat(auto-fit, minmax(14rem, 1fr)); gap: 1rem; }
    .ny-fact { padding: 1rem 1.2rem; border-radius: .9rem; border: 1px solid rgba(127,127,127,.2); background: rgba(255,255,255,.55); }
    .ny-fact small { display: block; opacity: .65; }
    .ny-fact b { display: block; font-size: 2rem; line-height: 1.2; font-variant-numeric: tabular-nums; }
    .ny-fact b i { font-style: normal; font-size: .5em; opacity: .55; margin-left: .15rem; }
    .ny-fact span { font-size: .9em; opacity: .75; }
    .ny-fact.is-alert b { color: #b4533d; }

    .ny-bars { display: grid; gap: .55rem; }
    .ny-bar { display: grid; grid-template-columns: minmax(8rem, 13rem) 1fr 3.5rem; gap: 1rem; align-items: center; }
    .ny-bar-name small { opacity: .55; }
    .ny-bar-track { position: relative; height: .7rem; border-radius: 99px; background: rgba(127,127,127,.14); }
    .ny-bar-track i { position: absolute; inset: 0 auto 0 0; border-radius: 99px; background: color-mix(in srgb, var(--primary-500) 70%, white); transform-origin: left; animation: ny-grow .9s ease-out both; }
    .ny-bar-track i.is-low { background: #d9a48f; }
    .ny-bar-track em, .ny-legend em { position: absolute; top: -.25rem; width: 2px; height: 1.2rem; background: currentColor; opacity: .55; }
    .ny-legend em { position: relative; display: inline-block; top: .2rem; height: .9rem; margin-right: .3rem; }
    .ny-bar b { text-align: right; font-variant-numeric: tabular-nums; }
    .ny-legend { margin-top: .8rem; font-size: .85em; }
    @keyframes ny-grow { from { transform: scaleX(0); } }

    @if ($audience === 'parent')
        /* Parents: larger type, roomy rows, plain wording. */
        html { font-size: 17.5px; }
        .fi-header-heading { font-size: 1.6rem; }
        .ny-row { padding: .85rem 0; }
        .fi-section { border-radius: 1rem; }
    @elseif ($audience === 'student')
        /* Pupils and students: rounder, warmer, a little more movement. */
        .fi-section, .ny-fact { border-radius: 1.25rem; }
        .ny-fact { background: color-mix(in srgb, var(--primary-500) 7%, transparent); border-color: color-mix(in srgb, var(--primary-500) 25%, transparent); }
        .ny-fact b { font-size: 2.3rem; }
        .ny-bar-track { height: .95rem; }
        .ny-who h2 { font-size: 1.9rem; }
        .fi-header-heading { font-family: 'Nunito', sans-serif; }
    @else
        /* Teachers: a dense desk. */
        .ny-fact b { font-size: 1.6rem; }
    @endif
</style>
