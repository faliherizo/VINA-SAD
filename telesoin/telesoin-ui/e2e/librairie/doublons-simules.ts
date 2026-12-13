import { Page, Route } from '@playwright/test';

/**
 * Doublons d'usagers (lot J3, ADR-0065), simulés : un doublon proposé par l'index (A40) et une fusion décidée, avec
 * l'effet de chacun sur les accès de la personne (US-647). Les avis du compte de l'usager sont vides par défaut; le
 * scénario du compte à la fusion déclare les siens après, qui remplacent ceux-ci.
 */
export async function simulerLesDoublons(page: Page): Promise<void> {
  const louise = { identifiant: 'u0000000-0000-4000-8000-000000000001', nom: 'Tremblay, Louise',
    nam: 'TREL 4853 1216', dateDeNaissance: '1948-03-12' };
  const louiseBis = { identifiant: 'u0000000-0000-4000-8000-000000000011', nom: 'Tremblay, Louise M.',
    nam: 'TREL 4853 1217', dateDeNaissance: '1948-03-12' };
  const paul = { identifiant: 'u0000000-0000-4000-8000-000000000002', nom: 'Gagnon, Paul', nam: 'GAGP 4853 1216',
    dateDeNaissance: '1948-03-12' };
  const doublons = [
    { identifiant: 'd9000000-0000-4000-8000-000000000001', conserve: louise, verse: louiseBis, origine: 'FUSION_A40',
      libelleOrigine: 'Fusion reçue de l\'index patient (A40)', etat: 'PROPOSE', libelleEtat: 'À décider',
      signaleLe: '2026-11-24T13:00:00Z', decisions: [] as Record<string, string>[],
      effet: { surLesComptes: 'AUCUN', consentementsReportes: 0, courrielsRemis: 0 } },
    { identifiant: 'd9000000-0000-4000-8000-000000000002', conserve: louise, verse: paul, origine: 'LIEN_A24',
      libelleOrigine: 'Lien reçu de l\'index patient (A24)', etat: 'FUSIONNE', libelleEtat: 'Fusionné',
      signaleLe: '2026-11-23T13:00:00Z', decisions: [{ etat: 'FUSIONNE', libelle: 'Fusionné', motif: 'Même NAM au DCI',
        par: 'commis.inscription', le: '2026-11-23T14:00:00Z' }],
      effet: { surLesComptes: 'SUSPENDU', consentementsReportes: 1, courrielsRemis: 1 } },
  ];
  const effets: Record<string, string> = { fusion: 'REDIRIGE', ecart: 'AUCUN', annulation: 'RETABLI' };
  const libelles: Record<string, [string, string]> = { fusion: ['FUSIONNE', 'Fusionné'],
    ecart: ['ECARTE', 'Écarté : personnes distinctes'], annulation: ['ANNULE', 'Fusion annulée'] };

  await page.route('**/api/registre-usagers/doublons?**', (route) => {
    const aDecider = new URL(route.request().url()).searchParams.get('aDecider') !== 'false';
    return route.fulfill({ json: doublons.filter((doublon) => !aDecider || doublon.etat === 'PROPOSE') });
  });
  const decider = (route: Route) => {
    const geste = route.request().url().split('/').at(-1)!;
    const doublon = doublons.find((connu) => route.request().url().includes(connu.identifiant))!;
    const [etat, libelle] = libelles[geste];
    const motif = (route.request().postDataJSON() as { motif: string }).motif;
    Object.assign(doublon, { etat, libelleEtat: libelle,
      effet: { ...doublon.effet, surLesComptes: effets[geste], courrielsRemis: 0 },
      decisions: [...doublon.decisions, { etat, libelle, motif, par: 'commis.inscription', le: '2026-11-24T15:00:00Z' }] });
    return route.fulfill({ json: doublon });
  };
  // Lot J4 (critère 19.10, ADR-0066) : appel contextuel depuis le DCI, par le NAM.
  await page.route('**/api/registre-usagers/contexte?**', (route) => {
    const nam = new URL(route.request().url()).searchParams.get('nam');
    return nam === 'TREL48531216' ? route.fulfill({ json: { identifiant: '44444444-4444-4444-8444-444444444444' } })
      : route.fulfill({ status: 404, json: { detail: 'Aucun dossier de l\'établissement pour ce NAM.' } });
  });
  await page.route('**/api/mes-avis-de-compte', (route) => route.fulfill({ json: [] }));
  for (const geste of ['fusion', 'ecart', 'annulation']) {
    await page.route(`**/api/registre-usagers/doublons/*/${geste}`, decider);
  }
}
