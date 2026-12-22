/* "Installer l'application": the web app as an app on phones, tablets and computers. */
'use strict';

const Install = {
  prompt: null,
  get installed(){ return matchMedia('(display-mode: standalone)').matches || navigator.standalone === true; },
  get ios(){ return /iphone|ipad|ipod/i.test(navigator.userAgent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1); },
  get android(){ return /android/i.test(navigator.userAgent); },
  /** Empty once the app runs installed. */
  button(cls = 'btn-line'){ return this.installed ? '' : btn('Installer l’application', cls + ' js-install', 'type="button" data-act="install"', 'dl'); },
  refresh(){ document.querySelectorAll('.js-install').forEach(b => { b.hidden = this.installed; }); },
  /** When the browser has no install prompt (Safari, Firefox...), say how to do it by hand. */
  steps(){
    if (this.ios) return ['Ouvrez cette page dans <b>Safari</b>.', 'Touchez le bouton <b>Partager</b> (le carré avec une flèche vers le haut).', 'Choisissez <b>Sur l’écran d’accueil</b>, puis <b>Ajouter</b>.'];
    if (this.android) return ['Ouvrez le menu du navigateur (<b>⋮</b> en haut à droite).', 'Choisissez <b>Installer l’application</b> ou <b>Ajouter à l’écran d’accueil</b>.', 'Si ces mots n’apparaissent pas, ouvrez la page dans <b>Chrome</b>.'];
    return ['Dans <b>Chrome</b> ou <b>Edge</b> : cliquez sur l’icône d’installation à droite de la barre d’adresse, ou menu <b>⋮</b> › <b>Installer Nanya Établissement</b>.',
      'Dans <b>Safari</b> (Mac) : menu <b>Fichier</b> › <b>Ajouter au Dock</b>.',
      'Firefox ne sait pas installer d’application : utilisez Chrome ou Edge.'];
  },
};

window.addEventListener('beforeinstallprompt', e => { e.preventDefault(); Install.prompt = e; });
window.addEventListener('appinstalled', () => { Install.prompt = null; Install.refresh(); toast('Application installée'); });

ACT.install = async () => {
  if (Install.prompt) {
    const p = Install.prompt; Install.prompt = null;
    p.prompt();
    const r = await p.userChoice;
    if (r.outcome === 'accepted') Install.refresh();
    return;
  }
  sheet(`<div class="paysheet"><div style="display:flex;justify-content:space-between"><h3>Installer l’application</h3><button class="ibtn" data-close>${ic('x')}</button></div>
    <p>Nanya s’ouvre alors comme une application, avec son icône, sans barre d’adresse.</p>
    <ol class="steps">${Install.steps().map(s => `<li>${s}</li>`).join('')}</ol>
    ${btn('Compris', 'btn-ink btn-lg', 'data-close')}</div>`);
};

// The top-bar buttons are in the page from the start; show them unless the app is already installed.
Install.refresh();
matchMedia('(display-mode: standalone)').addEventListener?.('change', () => Install.refresh());

if ('serviceWorker' in navigator && location.protocol !== 'file:') {
  window.addEventListener('load', () => navigator.serviceWorker.register('/sw.js')
    .then(r => setInterval(() => { if (navigator.onLine) r.update().catch(() => {}); }, 3600000)).catch(() => {}));
}
