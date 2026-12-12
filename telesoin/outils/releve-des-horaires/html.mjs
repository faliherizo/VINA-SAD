// Le relevé en une page HTML autonome : lisible hors ligne, sans la solution, sans script ni ressource externe.
// Conforme WCAG 2.2 AA / SGQRI 008 3.0 : structure de titres, listes de définitions, statut écrit (jamais la seule
// couleur), contrastes calculés pour le thème clair et le thème sombre, mise en page en cartes sans défilement latéral.

const ECHAPPEMENTS = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' };

export function echapper(texte) {
  return String(texte ?? '').replace(/[&<>"']/g, (c) => ECHAPPEMENTS[c]);
}

/* Contrastes calculés (formule WCAG 2.x), texte et limites de composants (1.4.3, 1.4.11) :
   clair  — texte #1b1b1b sur #ffffff 17,22:1 et sur carte #f4f6f8 15,90:1; lien #005a87 sur #ffffff 7,47:1;
            secondaire #4a4a4a sur #ffffff 8,86:1; bordure #6b6b6b sur #ffffff 5,33:1 et sur #f4f6f8 4,92:1.
   sombre — texte #f2f2f2 sur #141414 16,46:1 et sur carte #1f1f1f 14,72:1; lien #9fd3ff sur #141414 11,61:1;
            secondaire #d0d0d0 sur #141414 11,94:1; bordure #9a9a9a sur #141414 6,55:1 et sur #1f1f1f 5,86:1. */
const STYLE = `
:root{color-scheme:light dark;--fond:#fff;--texte:#1b1b1b;--lien:#005a87;--bord:#6b6b6b;--carte:#f4f6f8;--second:#4a4a4a}
@media (prefers-color-scheme:dark){:root{--fond:#141414;--texte:#f2f2f2;--lien:#9fd3ff;--bord:#9a9a9a;--carte:#1f1f1f;--second:#d0d0d0}}
*{box-sizing:border-box}
body{margin:0;background:var(--fond);color:var(--texte);font:1rem/1.5 system-ui,-apple-system,"Segoe UI",Roboto,sans-serif}
main{max-width:72rem;margin:0 auto;padding:1rem}
a{color:var(--lien)}
a:focus-visible{outline:3px solid var(--lien);outline-offset:2px}
h1{font-size:1.6rem;margin:.5rem 0}
h2{font-size:1.3rem;margin:2rem 0 .75rem;border-bottom:1px solid var(--bord);padding-bottom:.25rem}
h3{font-size:1.1rem;margin:0 0 .5rem}
.resume{color:var(--second)}
.jours{display:flex;flex-wrap:wrap;gap:.5rem;list-style:none;padding:0;margin:0}
.jours a{display:inline-block;min-height:44px;min-width:44px;padding:.6rem .75rem;border:1px solid var(--bord);border-radius:.375rem}
.cartes{display:grid;grid-template-columns:repeat(auto-fill,minmax(min(100%,20rem),1fr));gap:1rem;list-style:none;padding:0;margin:0}
.carte{border:1px solid var(--bord);border-radius:.5rem;background:var(--carte);padding:1rem;overflow-wrap:anywhere}
dl{display:grid;grid-template-columns:minmax(6.5rem,auto) 1fr;gap:.25rem .75rem;margin:0}
dt{font-weight:600}
dd{margin:0}
ul.taches{margin:0;padding-left:1.25rem}
.vide{font-style:italic}
@media print{.jours{display:none}.carte{break-inside:avoid}}
`;

function ligne(terme, valeur) {
  return valeur ? `<dt>${echapper(terme)}</dt><dd>${valeur}</dd>` : '';
}

function adresse(usager) {
  const lieu = usager?.adresse;
  if (!lieu) return '';
  const indications = lieu.indications ? `<br>${echapper(lieu.indications)}` : '';
  return `${echapper(lieu.enClair)}${indications}`;
}

function taches(liste) {
  if (!liste.length) return '';
  const elements = liste.map((t) => `<li>${echapper(t.libelle)}${t.echeance
    ? ` — échéance ${echapper(t.echeance.slice(0, 10))}` : ''}</li>`);
  return `<ul class="taches">${elements.join('')}</ul>`;
}

function intervenants(affectations) {
  return affectations.map((a) => echapper(a.nom ?? a.intervenant)).join(', ');
}

function carte(rendezVous) {
  const usager = rendezVous.usager;
  const qui = usager ? `${usager.prenom ?? ''} ${usager.nom ?? ''}`.trim() : 'Rencontre sans usager';
  return `<li class="carte"><article aria-labelledby="rv-${echapper(rendezVous.identifiant)}">
<h3 id="rv-${echapper(rendezVous.identifiant)}">${echapper(rendezVous.debut)}–${echapper(rendezVous.fin)} · ${echapper(qui)}</h3>
<dl>${ligne('Statut', echapper(rendezVous.libelleStatut))}${ligne('Équipe', echapper(rendezVous.equipe?.libelle))}${
  ligne('Intervenants', intervenants(rendezVous.affectations) || '<span class="vide">aucun</span>')}${
  ligne('Adresse', adresse(usager))}${ligne('Lieu', echapper(rendezVous.lieu))}${
  ligne('Service', echapper(rendezVous.service?.libelle ?? rendezVous.service?.code))}${
  ligne('Mode', echapper(rendezVous.mode?.libelle ?? rendezVous.mode?.code))}${
  ligne('Durée', `${echapper(rendezVous.dureeMinutes)} min`)}${ligne('Tâches', taches(rendezVous.taches ?? []))}</dl>
</article></li>`;
}

function parJour(rendezVous) {
  const jours = new Map();
  for (const rv of rendezVous) {
    if (!jours.has(rv.date)) jours.set(rv.date, []);
    jours.get(rv.date).push(rv);
  }
  return [...jours.entries()].sort(([a], [b]) => a.localeCompare(b));
}

function jourEnClair(date) {
  const [annee, mois, jour] = date.split('-').map(Number);
  return new Intl.DateTimeFormat('fr-CA', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric',
    timeZone: 'UTC' }).format(new Date(Date.UTC(annee, mois - 1, jour)));
}

/** La page HTML du relevé complet. */
export function rendreLeHtml(releve) {
  const jours = parJour(releve.rendezVous);
  const sommaire = jours.map(([date, liste]) => `<li><a href="#j-${date}">${echapper(jourEnClair(date))} (${
    liste.length})</a></li>`).join('');
  const sections = jours.map(([date, liste]) => `<section aria-labelledby="j-${date}">
<h2 id="j-${date}">${echapper(jourEnClair(date))}</h2>
<ul class="cartes">${liste.map(carte).join('\n')}</ul>
</section>`).join('\n');
  const total = releve.rendezVous.length;
  return `<!DOCTYPE html>
<html lang="fr">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Relevé des horaires — ${echapper(releve.etablissement)} — du ${echapper(releve.fenetre.du)} au ${echapper(releve.fenetre.au)}</title>
<style>${STYLE}</style>
</head>
<body>
<main>
<h1>Relevé des horaires de l'établissement ${echapper(releve.etablissement)}</h1>
<p class="resume">Du ${echapper(releve.fenetre.du)} au ${echapper(releve.fenetre.au)} · ${total} rendez-vous · produit le ${
  echapper(releve.produitLe)} (heures au fuseau ${echapper(releve.fuseau)}) · format ${echapper(releve.format)} ${
  echapper(releve.version)}</p>
${jours.length ? `<nav aria-label="Jours du relevé"><ul class="jours">${sommaire}</ul></nav>\n${sections}`
    : '<p class="vide">Aucun rendez-vous dans la fenêtre relevée.</p>'}
</main>
</body>
</html>
`;
}
