# Nanya — demo

Static, French-language demo with fictitious data, live at
https://nanya-etablissement.vercel.app. Plain HTML, CSS and JavaScript: no build step.

It simulates the platform in use. Nine school spaces (direction, secretariat, accounting,
cashier, teacher, parent, primary pupil, lycée pupil, university student) share one data
store kept in the browser (localStorage); random activity keeps arriving, and seven guided
tours walk through real situations across spaces. Direction › Réglages › "Modules et abonnement"
shows how each establishment switches modules on. "Réinitialiser" in the top bar resets everything.

The demo does not call the API: it mirrors what `nanya-etablissement` does (same flows, same
rules), so changes to the platform don't reach it by themselves.

- Run locally: `python -m http.server 5517 -d demo`
- Deploy: `vercel deploy --prod` from this folder (Vercel project `nanya-etablissement`)
- Code: `js/data.js` (generated school and every action), `js/admin.js` (staff screens),
  `js/portals.js` (teacher and family spaces), `js/main.js` (roles, routing, forms, live
  activity, tours), `js/modules.js` (modules screen), `demo.css` (light
  theme and demo additions over `styles.css`)
