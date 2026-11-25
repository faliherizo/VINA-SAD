import { Page } from '@playwright/test';

import { EESAD } from './partenaires-simules';

/**
 * Facturation des prestataires (lot G2, ADR-0067), simulée : un tarif horaire pour l'EÉSAD; une facture importée dont
 * une ligne concorde et l'autre n'a pas été réalisée; sa décision. Les formats d'import (ADR-0110) reprennent les règles
 * visibles à l'écran : pas d'activation sans essai réussi, historique du plus récent au plus ancien.
 */
export async function simulerLaFacturation(page: Page): Promise<void> {
  const tarifs = [{ identifiant: 't9000000-0000-4000-8000-000000000001', entente: 'n0000001-0000-4000-8000-000000000001',
    service: 'SOINS_INFIRMIERS', unite: 'HEURE', prixEnCents: 4000, du: '2026-10-01', au: null }];
  const factures: Record<string, unknown>[] = [];

  await page.route(`**/api/facturation/partenaires/${EESAD}/tarifs`, (route) => {
    if (route.request().method() === 'POST') {
      const tarif = { identifiant: `t9000000-0000-4000-8000-00000000000${tarifs.length + 1}`,
        ...(route.request().postDataJSON() as object) } as (typeof tarifs)[number];
      tarifs.push(tarif);
      return route.fulfill({ status: 201, json: tarif });
    }
    return route.fulfill({ json: tarifs });
  });
  await page.route('**/api/facturation/factures**', (route) => {
    const url = new URL(route.request().url());
    const identifiant = url.pathname.split('/').find((partie) => partie.startsWith('f9'));
    if (route.request().method() === 'POST' && url.pathname.endsWith('/decision')) {
      const corps = route.request().postDataJSON() as { issue: string; motif: string | null };
      const facture = factures.find((connue) => connue['identifiant'] === identifiant)!;
      Object.assign(facture, { decision: corps.issue, motif: corps.motif, decideePar: 'pilote.clinique' });
      return route.fulfill({ json: facture });
    }
    if (route.request().method() === 'POST') {
      const corps = route.request().postDataJSON() as { numero: string; du: string; au: string };
      const facture = { identifiant: `f9000000-0000-4000-8000-00000000000${factures.length + 1}`, partenaire: EESAD,
        numero: corps.numero, du: corps.du, au: corps.au, recueLe: '2026-11-24T15:00:00Z', montantEnCents: 14000,
        montantEnEcartEnCents: 8000, lignesEnEcart: 1, lignes: 2, decision: null, motif: null, decideePar: null,
        detail: [
          { rang: 1, nam: 'TREL48531216', jour: '2026-11-18', service: 'SOINS_INFIRMIERS', quantite: '1.5',
            montantEnCents: 6000, montantAttenduEnCents: 6000, ecarts: [], libellesDEcarts: [] },
          { rang: 2, nam: 'TREL48531216', jour: '2026-11-19', service: 'SOINS_INFIRMIERS', quantite: '2',
            montantEnCents: 8000, montantAttenduEnCents: 8000, ecarts: ['NON_REALISE'],
            libellesDEcarts: ['Aucun service réalisé pour cet usager, ce service et ce jour'] }] };
      factures.unshift(facture);
      return route.fulfill({ status: 201, json: facture });
    }
    if (identifiant) {
      return route.fulfill({ json: factures.find((connue) => connue['identifiant'] === identifiant) });
    }
    return route.fulfill({ json: factures });
  });

  await page.route(`**/api/facturation/partenaires/${EESAD}/format`, (route) =>
    route.fulfill({ json: { nom: 'TFP1' } }));
  await simulerLesFormats(page);
}

const colonne = (champ: string, nom: string) => ({ champ, nom });

/** Le format livré, tel que le serveur le rend. */
const TFP1 = { encodage: 'UTF_8', separateur: 'POINT_VIRGULE', guillemets: false, entete: true, ignoreesDebut: 0,
  ignoreesFin: 0, ignoreesPrefixe: '', colonnes: [colonne('NAM', 'nam'), colonne('DATE', 'date'),
    colonne('SERVICE', 'service'), colonne('QUANTITE', 'quantite'), colonne('MONTANT', 'montant')], date: 'AAAA-MM-JJ',
  decimale: 'POINT_OU_VIRGULE', milliers: 'AUCUN', dollarTolere: false, montant: 'DOLLARS', quantite: 'CELLE_DU_TARIF',
  unites: {}, services: {}, prestataires: {} };

async function simulerLesFormats(page: Page): Promise<void> {
  const versions: Record<string, unknown>[] = [];
  const historique: Record<string, unknown>[] = [];
  const etat = () => ({ livre: TFP1, versions, historique });
  const changement = (version: Record<string, unknown> | null, prestataire: unknown, motif: unknown) =>
    historique.unshift({ ...(prestataire ? { prestataire } : {}), ...(version ? { nom: version['nom'], numero: version['numero'] } : {}),
      motif, par: 'pilote.clinique', le: '2026-11-24T15:00:00Z' });

  await page.route('**/api/facturation/formats**', (route) => {
    const parties = new URL(route.request().url()).pathname.split('/formats')[1].split('/').filter((partie) => partie);
    if (route.request().method() === 'GET') {
      return route.fulfill({ json: etat() });
    }
    const corps = route.request().postDataJSON() as Record<string, unknown>;
    const version = versions.find((connue) => connue['identifiant'] === parties[0]);
    if (parties.length === 0) {
      const nouvelle = { identifiant: `v9000000-0000-4000-8000-00000000000${versions.length + 1}`, numero: versions.length + 1,
        ...corps, creePar: 'pilote.clinique', creeLe: '2026-11-24T15:00:00Z', essayee: false, enVigueur: false };
      versions.unshift(nouvelle);
      return route.fulfill({ status: 201, json: nouvelle });
    }
    if (parties[1] === 'essais') {
      const fautif = Buffer.from(String(corps['fichier']), 'base64').toString('utf8').includes('30/02');
      version!['essayee'] = version!['essayee'] || !fautif;
      return route.fulfill({ status: 201, json: { reussi: !fautif, lignesLues: fautif ? 0 : 1,
        montantEnCents: fautif ? 0 : 6000, servicesInconnus: [], erreurs: fautif ? ['Ligne 1 : date illisible (JJ/MM/AAAA attendu).'] : [],
        apercu: fautif ? [] : [{ numero: 1, nam: 'TREL48531216', jour: '2026-11-18', service: 'SOINS_INFIRMIERS',
          quantite: '1.5', montantEnCents: 6000 }] } });
    }
    if (parties[1] === 'activation') {
      if (!version!['essayee']) {
        return route.fulfill({ status: 422, contentType: 'application/problem+json', json: { status: 422,
          detail: "Une version ne s'active qu'après un essai à blanc réussi sur un fichier." } });
      }
      versions.forEach((connue) => { connue['enVigueur'] = connue === version; });
      changement(version!, version!['prestataire'], corps['motif']);
      return route.fulfill({ json: etat() });
    }
    versions.forEach((connue) => { connue['enVigueur'] = false; });
    changement(null, corps['prestataire'], corps['motif']);
    return route.fulfill({ json: etat() });
  });
}
