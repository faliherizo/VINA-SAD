import { expect } from '@playwright/test';

import { Scene } from '../moteur/scene';

/**
 * L'autre côté de la liaison. Les systèmes simulés n'ont pas d'interface : le film montre donc leur journal réel, lu à
 * l'instant par leur API, dans une page servie au navigateur filmé. Rien n'y est inventé : une ligne sans échange
 * correspondant n'existe pas, et la page dit partout que le système est simulé.
 */
export interface Liaison {
  readonly cle: string;
  readonly nom: string;
  /** Ce dont le système simulé tient la place. */
  readonly remplace: string;
  readonly sens: 'envoi' | 'reception' | 'echange';
  readonly protocole: string;
  readonly faits: Readonly<Record<string, string>>;
}

export interface Echange {
  readonly heure: string;
  readonly quoi: string;
  readonly resultat: string;
  readonly contenu?: string;
}

const FLECHES: Readonly<Record<Liaison['sens'], string>> = { envoi: '→', reception: '←', echange: '⇄' };
const SENS: Readonly<Record<Liaison['sens'], string>> = {
  envoi: 'Télésoin envoie', reception: 'Télésoin reçoit', echange: 'Télésoin demande, le système répond',
};

const texte = (brut: string): string => brut.replace(/[&<>"]/g, (un) => `&#${un.charCodeAt(0)};`);

const STYLE = `
  * { box-sizing: border-box; } body { margin: 0; background: #f3f6f9; color: #14222c; font: 18px/1.5 system-ui, sans-serif; }
  header { background: #0b2f4a; color: #fff; padding: 24px 48px; } h1 { margin: 0; font-size: 32px; line-height: 1.25; }
  header p { margin: 4px 0 0; } main { padding: 24px 48px 48px; display: grid; gap: 24px; }
  h2 { font-size: 22px; margin: 0 0 12px; } section { background: #fff; border: 1px solid #7d919e; border-radius: 12px; padding: 20px 24px; }
  .schema { display: grid; grid-template-columns: 1fr 1.2fr 1fr; align-items: center; gap: 16px; text-align: center; }
  .boite { border: 3px solid #0b2f4a; border-radius: 12px; padding: 20px 12px; font-weight: 700; }
  .boite.simule { border-style: dashed; } .boite span, .lien span { display: block; font-weight: 400; font-size: 16px; }
  .lien { font-weight: 700; } .fleche { font-size: 48px; line-height: 1; color: #0b2f4a; }
  dl { display: grid; grid-template-columns: 240px 1fr; gap: 8px 16px; margin: 0; } dt { font-weight: 700; } dd { margin: 0; }
  table { width: 100%; border-collapse: collapse; } th, td { text-align: left; vertical-align: top; padding: 10px; border-bottom: 1px solid #c3cfd7; }
  pre { margin: 8px 0 0; white-space: pre-wrap; overflow-wrap: anywhere; font: 15px/1.45 ui-monospace, monospace; background: #eef2f5; padding: 12px; border-radius: 8px; }`;

function enLigne({ heure, quoi, resultat, contenu }: Echange): string {
  const detail = contenu ? `<pre>${texte(contenu)}</pre>` : '';
  return `<tr><td>${texte(heure)}</td><td>${texte(quoi)}${detail}</td><td>${texte(resultat)}</td></tr>`;
}

function enPage({ nom, remplace, sens, protocole, faits }: Liaison, echanges: readonly Echange[] | null): string {
  const reglages = Object.entries(faits).map(([intitule, valeur]) => `<dt>${texte(intitule)}</dt><dd>${texte(valeur)}</dd>`).join('');
  const journal = echanges === null ? '' : `<section aria-labelledby="journal"><h2 id="journal">Journal du système simulé</h2>
    <table><thead><tr><th scope="col">Heure</th><th scope="col">Échange</th><th scope="col">Résultat</th></tr></thead>
    <tbody>${echanges.map(enLigne).join('')}</tbody></table></section>`;
  return `<!doctype html><html lang="fr-CA"><head><meta charset="utf-8"><title>${texte(nom)} — système simulé</title><style>${STYLE}</style></head>
    <body><header><h1>${texte(nom)}</h1><p>Système simulé par VINA pour la démonstration. Il tient la place de : ${texte(remplace)}.</p></header>
    <main><section aria-labelledby="liaison"><h2 id="liaison">Comment Télésoin s’y connecte</h2>
      <div class="schema"><div class="boite">Télésoin<span>application réelle</span></div>
        <div class="lien">${texte(protocole)}<div class="fleche" aria-hidden="true">${FLECHES[sens]}</div><span>${SENS[sens]}</span></div>
        <div class="boite simule">${texte(nom)}<span>simulé</span></div></div></section>
    ${journal}<section aria-labelledby="reglages"><h2 id="reglages">Réglages de la connexion</h2><dl>${reglages}</dl></section></main></body></html>`;
}

async function ouvrir({ page }: Scene, liaison: Liaison, echanges: readonly Echange[] | null): Promise<void> {
  const adresse = `/film/systeme-simule/${liaison.cle}${echanges === null ? '' : '/journal'}`;
  await page.route(`**${adresse}`, (route) => route.fulfill({ contentType: 'text/html; charset=utf-8', body: enPage(liaison, echanges) }));
  await page.goto(adresse);
  await expect(page.getByRole('heading', { level: 1, name: liaison.nom })).toBeVisible();
}

/** Le schéma de la connexion : qui parle à qui, par quel protocole, avec quelle protection. */
export async function montrerLaLiaison(scene: Scene, liaison: Liaison): Promise<void> {
  await ouvrir(scene, liaison, null);
  await scene.montrer(scene.page.locator('.lien'), 2500);
  await scene.montrer(scene.page.locator('dl'), 2500);
}

/** Ce que le système simulé a lui-même consigné. Sans échange, la diapositive échoue : le film ne l'affirme pas. */
export async function montrerLeJournal(scene: Scene, liaison: Liaison, echanges: readonly Echange[]): Promise<void> {
  expect(echanges.length, `journal de ${liaison.nom}`).toBeGreaterThan(0);
  await ouvrir(scene, liaison, echanges);
  await scene.montrer(scene.page.locator('tbody tr').first(), 3000);
}

/** Retour à Télésoin depuis la page du système simulé : une autre fenêtre, dans la réalité. */
export async function revenirATelesoin(scene: Scene, route: string, titre: string | RegExp): Promise<void> {
  await scene.page.goto(route, { waitUntil: 'networkidle' });
  await expect(scene.titre(titre)).toBeVisible();
}

export const aLHeure = (instant: string): string => new Intl.DateTimeFormat('fr-CA', {
  timeZone: 'America/Montreal', hour: '2-digit', minute: '2-digit', second: '2-digit',
}).format(new Date(instant));
