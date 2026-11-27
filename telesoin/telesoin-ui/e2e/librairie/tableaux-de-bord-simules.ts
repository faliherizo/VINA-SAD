import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import { Page, Route } from '@playwright/test';

/**
 * Doublure des tableaux de bord graphiques (critère 11.3, ADR-0139), avec un état propre à la page. Le catalogue des
 * vues est celui de la doublure du constructeur de rapports (même liste blanche).
 *
 * <p>Reprend les règles du serveur qui se voient à l'écran : un graphique se lit par type et colonne regroupée
 * (réponses de `e2e/donnees/tableaux-de-bord.json`), un anneau sur les pseudonymes d'usagers est refusé (plus de
 * 1000 groupes), un nom de tableau se prend une fois par auteur, seul l'auteur supprime son tableau.
 */
interface Tuile { readonly titre: string; readonly graphique: { readonly type: string; readonly regroupement: { readonly colonne: string } | null } }
interface Tableau { identifiant: string; nom: string; partage: string; mien: boolean; modifieA: string; tuiles: Tuile[] }

export const DONNEES_DES_TABLEAUX = JSON.parse(
  readFileSync(join(process.cwd(), 'e2e', 'donnees', 'tableaux-de-bord.json'), 'utf8'),
) as { graphiques: Record<string, unknown>; refus: Record<string, string>; tableauPartage: Tableau };

function probleme(route: Route, statut: number, detail: string) {
  return route.fulfill({ status: statut, contentType: 'application/problem+json', json: { status: statut, detail } });
}

export async function simulerLesTableauxDeBord(page: Page): Promise<void> {
  const tableaux: Tableau[] = [structuredClone(DONNEES_DES_TABLEAUX.tableauPartage)];
  let sequence = 1;

  await page.route('**/api/rapports/analytique/graphique', async (route) => {
    const graphique = route.request().postDataJSON() as Tuile['graphique'];
    const cle = `${graphique.type}:${graphique.regroupement?.colonne ?? ''}`;
    const refus = DONNEES_DES_TABLEAUX.refus[cle];
    if (refus) {
      await probleme(route, 422, refus);
      return;
    }
    const donnees = DONNEES_DES_TABLEAUX.graphiques[cle] ?? { type: graphique.type, points: [], tronque: false };
    await route.fulfill({ json: donnees });
  });

  await page.route('**/api/rapports/analytique/tableaux-de-bord**', async (route) => {
    const requete = route.request();
    const identifiant = new URL(requete.url()).pathname.split('/tableaux-de-bord/')[1];
    if (requete.method() === 'GET') {
      await route.fulfill({ json: tableaux });
      return;
    }
    if (requete.method() === 'DELETE') {
      const rang = tableaux.findIndex((tableau) => tableau.identifiant === identifiant && tableau.mien);
      if (rang < 0) {
        await probleme(route, 404, `Tableau de bord introuvable : ${identifiant}`);
        return;
      }
      tableaux.splice(rang, 1);
      await route.fulfill({ status: 204 });
      return;
    }
    const saisie = requete.postDataJSON() as { nom: string; partage: string; tuiles: Tuile[] };
    const nom = saisie.nom.trim();
    if (tableaux.some((tableau) => tableau.mien && tableau.nom === nom && tableau.identifiant !== identifiant)) {
      await probleme(route, 422, `Vous avez déjà un tableau de bord nommé « ${nom} ».`);
      return;
    }
    const enregistre: Tableau = { identifiant: identifiant ?? `t-${sequence++}`, nom, partage: saisie.partage, mien: true,
      modifieA: '2026-11-26T14:00:00Z', tuiles: saisie.tuiles };
    const rang = tableaux.findIndex((tableau) => tableau.identifiant === enregistre.identifiant);
    if (rang >= 0) {
      tableaux[rang] = enregistre;
    } else {
      tableaux.unshift(enregistre);
    }
    await route.fulfill({ status: identifiant ? 200 : 201, json: enregistre });
  });
}
