import { Page, Route } from '@playwright/test';

/** Un changement de situation simulé; son annulation par la source, s'il en est une (US-465). */
export interface ChangementSimule {
  identifiant: string; usager: string; nomUsager: string; nature: string; libelleNature: string;
  proposeUneSuspension: boolean; survenue: string; source: string; signaleLe: string; aDecider: boolean;
  issue: string | null; suspension: string | null; motif: string | null; decidePar: string | null;
  decideLe: string | null;
  annulation: { source: string; le: string; motif: string | null; par: string | null; priseLe: string | null } | null;
}

/**
 * Interfaces HL7 v2 et changements de situation (lot J1, ADR-0063), simulés : un flux qui a reçu un message traité,
 * un en erreur (usager inconnu) et un rejeté, un flux silencieux; une hospitalisation et un retour à domicile reçus,
 * à décider. La reprise traite le message en erreur; la décision retire le changement de la liste à décider.
 */
export async function simulerLesInterfaces(page: Page, supplement: readonly ChangementSimule[] = []): Promise<void> {
  const messages = [
    { identifiant: 'm9000000-0000-4000-8000-000000000001', flux: 'adt-chu', source: 'DCI_CHU', type: 'ADT^A01',
      identifiantDeMessage: 'MSG-0001', version: '2.5', recuLe: '2026-11-24T12:59:00Z', statut: 'TRAITE',
      libelleStatut: 'Traité', accuse: 'AA', codeDErreur: null,
      description: 'Changement de situation signalé à l\'équipe : Hospitalisation.', doublons: 1, reprises: 0,
      delaiMs: 60000, peutEtreRepris: false },
    { identifiant: 'm9000000-0000-4000-8000-000000000002', flux: 'adt-chu', source: 'DCI_CHU', type: 'ADT^A03',
      identifiantDeMessage: 'MSG-0002', version: '2.5', recuLe: '2026-11-24T13:01:00Z', statut: 'EN_ERREUR',
      libelleStatut: 'En erreur — à reprendre', accuse: 'AE', codeDErreur: '204',
      description: 'Aucun usager de l\'établissement ne porte l\'un des identifiants reçus en PID-3 : portez-le à la '
        + 'fiche, puis reprenez le message.', doublons: 0, reprises: 0, delaiMs: 850, peutEtreRepris: true },
    { identifiant: 'm9000000-0000-4000-8000-000000000003', flux: 'adt-chu', source: 'AUTRE', type: 'ADT^A01',
      identifiantDeMessage: 'MSG-0003', version: '2.5', recuLe: '2026-11-24T13:02:00Z', statut: 'REJETE',
      libelleStatut: 'Rejeté', accuse: 'AR', codeDErreur: '207',
      description: 'Application émettrice « AUTRE » non autorisée sur ce flux (MSH-3).', doublons: 0, reprises: 0,
      delaiMs: null, peutEtreRepris: true },
  ];
  const changements: ChangementSimule[] = [...supplement,
    { identifiant: 'c9000000-0000-4000-8000-000000000001', usager: 'u0000000-0000-4000-8000-000000000001',
      nomUsager: 'Tremblay, Louise', nature: 'HOSPITALISATION', libelleNature: 'Hospitalisation',
      proposeUneSuspension: true, survenue: '2026-11-24T12:15:00Z', source: 'DCI_CHU', signaleLe: '2026-11-24T12:59:00Z',
      aDecider: true, issue: null as string | null, suspension: null as string | null, motif: null as string | null,
      decidePar: null as string | null, decideLe: null as string | null, annulation: null },
    { identifiant: 'c9000000-0000-4000-8000-000000000002', usager: 'u0000000-0000-4000-8000-000000000002',
      nomUsager: 'Gagnon, Paul', nature: 'RETOUR_A_DOMICILE', libelleNature: 'Retour à domicile',
      proposeUneSuspension: false, survenue: '2026-11-24T10:00:00Z', source: 'DCI_CHU', signaleLe: '2026-11-24T13:05:00Z',
      aDecider: true, issue: null as string | null, suspension: null as string | null, motif: null as string | null,
      decidePar: null as string | null, decideLe: null as string | null, annulation: null },
  ];
  const compte = (statut: string) => messages.filter((message) => message.statut === statut).length;
  const tableau = () => ({
    du: '2026-11-17T13:10:00Z', au: '2026-11-24T13:10:00Z',
    flux: [
      { code: 'adt-chu', direction: 'ENTRANT', sources: ['DCI_CHU'], recus: messages.length, traites: compte('TRAITE'),
        enErreur: compte('EN_ERREUR'), rejetes: compte('REJETE'), doublons: 1,
        reprises: messages.filter((message) => message.reprises > 0).length, delaiMoyenMs: 30425,
        delaiMaximalMs: 60000, dernierRecu: '2026-11-24T13:02:00Z' },
      { code: 'adt-hebergement', direction: 'ENTRANT', sources: ['RLS_HEB'], recus: 0, traites: 0, enErreur: 0,
        rejetes: 0, doublons: 0, reprises: 0, delaiMoyenMs: null, delaiMaximalMs: null, dernierRecu: null },
      { code: 'iclsc', direction: 'SORTANT', sources: ['TELESOIN'], recus: 1, traites: 1, enErreur: 0, rejetes: 0,
        doublons: 0, reprises: 0, delaiMoyenMs: 0, delaiMaximalMs: 0, dernierRecu: '2026-11-24T07:30:00Z' },
    ],
    alertes: [
      ...(compte('EN_ERREUR') > 0 ? [{ flux: 'adt-chu', nature: 'ERREURS',
        texte: `${compte('EN_ERREUR')} message(s) en erreur : corrigez la cause indiquée, puis reprenez-les.` }] : []),
      ...(compte('REJETE') > 0 ? [{ flux: 'adt-chu', nature: 'REJETS',
        texte: `${compte('REJETE')} message(s) rejeté(s) : vérifiez avec l'émetteur la source, le type ou la version.` }]
        : []),
      { flux: 'adt-hebergement', nature: 'SILENCE',
        texte: 'Aucun message reçu depuis 24 h ou plus : vérifiez que l\'émetteur est en marche et joint le bon port.' },
    ],
  });
  const traitements = (message: (typeof messages)[number]) => [
    { statut: message.reprises > 0 ? 'EN_ERREUR' : message.statut, libelleStatut: 'Reçu', accuse: message.reprises > 0
      ? 'AE' : message.accuse, codeDErreur: message.reprises > 0 ? '204' : message.codeDErreur,
      libelleDErreur: message.codeDErreur || message.reprises > 0 ? 'Unknown key identifier' : null,
      segment: message.codeDErreur || message.reprises > 0 ? 'PID' : '', description: message.reprises > 0
        ? 'Aucun usager ne porte l\'identifiant reçu.' : message.description, par: 'systeme', le: message.recuLe },
    ...(message.reprises > 0 ? [{ statut: 'TRAITE', libelleStatut: 'Traité', accuse: 'AA', codeDErreur: null,
      libelleDErreur: null, segment: '', description: message.description, par: 'pilote.clinique',
      le: '2026-11-24T13:20:00Z' }] : []),
  ];
  const parIdentifiant = (route: Route) => messages.find((message) => route.request().url().includes(message.identifiant));

  await page.route('**/api/interfaces/suivi?**', (route) => route.fulfill({ json: tableau() }));
  await page.route('**/api/interfaces/messages?**', (route) => {
    const parametres = new URL(route.request().url()).searchParams;
    const flux = parametres.get('flux');
    const statut = parametres.get('statut');
    return route.fulfill({ json: messages.filter((message) => (!flux || message.flux === flux)
      && (!statut || message.statut === statut)) });
  });
  await page.route('**/api/interfaces/messages/*', (route) => {
    const message = parIdentifiant(route)!;
    return route.fulfill({ json: { message, traitements: traitements(message) } });
  });
  await page.route('**/api/interfaces/messages/*/contenu', (route) => route.fulfill({ json: {
    identifiant: parIdentifiant(route)!.identifiant, segments: ['MSH|^~\\&|DCI_CHU|CHU|TELESOIN|CN|20261124080100||'
      + 'ADT^A03|MSG-0002|P|2.5', 'PID|1||R-99^^^ICLSC^MR||Gagnon^Paul', 'PV1|1|I'] } }));
  await page.route('**/api/interfaces/messages/*/reprise', (route) => {
    const message = parIdentifiant(route)!;
    if (message.statut === 'REJETE') {
      return route.fulfill({ json: { message, traitements: traitements(message) } });
    }
    Object.assign(message, { statut: 'TRAITE', libelleStatut: 'Traité', accuse: 'AA', codeDErreur: null,
      description: 'Changement de situation signalé à l\'équipe : Retour à domicile.', reprises: 1,
      peutEtreRepris: false });
    return route.fulfill({ json: { message, traitements: traitements(message) } });
  });
  await page.route('**/api/interfaces/changements-de-situation?**', (route) => {
    const aDecider = new URL(route.request().url()).searchParams.get('aDecider') !== 'false';
    return route.fulfill({ json: changements.filter((changement) => !aDecider || changement.aDecider) });
  });
  await page.route('**/api/interfaces/changements-de-situation/*/prise-en-acte', (route) => {
    const changement = changements.find((connu) => route.request().url().includes(connu.identifiant))!;
    const { motif } = route.request().postDataJSON() as { motif: string };
    Object.assign(changement, { aDecider: false, annulation: { ...changement.annulation, motif, par: 'pilote.clinique',
      priseLe: '2026-11-24T14:20:00Z' } });
    return route.fulfill({ json: changement });
  });
  const decider = (route: Route, issue: 'SUSPENDU' | 'ECARTE') => {
    const changement = changements.find((connu) => route.request().url().includes(connu.identifiant))!;
    const corps = route.request().postDataJSON() as { motif?: string; precision?: string | null };
    if (issue === 'ECARTE' && !corps.motif?.trim()) {
      return route.fulfill({ status: 422, json: { detail: 'Écarter un changement de situation exige un motif.' } });
    }
    Object.assign(changement, { aDecider: false, issue, decidePar: 'pilote.clinique', decideLe: '2026-11-24T13:30:00Z',
      suspension: issue === 'SUSPENDU' ? 's9000000-0000-4000-8000-000000000001' : null,
      motif: issue === 'SUSPENDU' ? corps.precision ?? null : corps.motif });
    return route.fulfill({ json: changement });
  };
  await page.route('**/api/interfaces/changements-de-situation/*/suspension', (route) => decider(route, 'SUSPENDU'));
  await page.route('**/api/interfaces/changements-de-situation/*/ecart', (route) => decider(route, 'ECARTE'));
}
