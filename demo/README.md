# Nanya Établissement — demo

Static, French-language demo of the app, with fictitious data, live at
https://nanya-etablissement.vercel.app. Plain HTML, CSS and JavaScript: no build step.

It simulates the school group in use: nine spaces (direction, secretariat, accounting,
cashier, teacher, parent, primary pupil, lycée pupil, university student) share one data
store kept in the browser (localStorage), random activity keeps arriving, and seven guided
tours walk through real situations across spaces. "Réinitialiser" in the top bar resets it.

It does not share code with the Laravel app: changes to the app don't reach it by themselves.

- Run locally: `python -m http.server 5517 -d demo`
- Deploy: `vercel deploy --prod` from this folder (Vercel project `nanya-etablissement`)
- Code: `js/data.js` (generated school and every action), `js/admin.js` (staff screens),
  `js/portals.js` (teacher and family spaces), `js/main.js` (roles, routing, forms, live
  activity, tours), `demo.css` (light theme and demo additions over `styles.css`)
