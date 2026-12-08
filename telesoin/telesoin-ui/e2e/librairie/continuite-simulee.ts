import { Page, Route } from '@playwright/test';

import donneesReferentiels from '../exigences/donnees/referentiels.json' with { type: 'json' };
import donneesDuSeuil from '../donnees/seuil-par-type-d-absence.json' with { type: 'json' };
import { identiteDuScenario } from './connexion';
import { EQUIPE_DE_PLANIFICATION, SANS_HORAIRE } from './planification-simulee';

/**
 * Doublure de la continuité des suivis (lot E3, critères 2.7, 5.5, 5.11 et 5.12, ADR-0044), avec un état
 * propre à la page que les écritures modifient et que les lectures relisent — comme le serveur. Elle précise la
 * doublure de la planification : enregistrée après elle, elle rend la main (« fallback ») pour toute autre
 * adresse.
 *
 * <p>Reprend les règles du serveur qui se voient à l'écran : seul le pilotage remplace, suspend et transfère;
 * un remplaçant hors horaire lève un avertissement à accepter avec un motif (409), une compétence manquante le
 * bloque; une suspension ne commence pas dans le passé et une reprise pas avant son début; un transfert va
 * d'un intervenant à un autre, et son aperçu n'écrit rien. Les absences d'un intervenant viennent avec la voie que
 * propose le seuil de leur type (US-584, `donnees/seuil-par-type-d-absence.json`); un transfert temporaire ne vise que
 * sa période, et se rend une fois. Un conflit bloquant ne se lève que par une dérogation demandée et motivée du
 * pilotage (US-585) : le refus 422 la dit possible (`derogeable`), l'aperçu l'offre, et la dérogation demandée fait
 * passer l'occurrence bloquée.
 */

export const USAGER_DE_LA_CONTINUITE = '9629ae7d-c43e-47d5-bb40-74b3af9d01a8';
const AUJOURD_HUI = '2026-11-24';
const SORTANT = 'inf.tremblay';

const MOTIFS_DE_TRANSFERT = [
  { id: 'e6000000-0000-4000-8000-000000000001', code: 'ABSENCE_DE_L_INTERVENANT', libelle: 'Absence de l\'intervenant', active: true },
  { id: 'e6000000-0000-4000-8000-000000000002', code: 'DEPART_DE_L_INTERVENANT', libelle: 'Départ de l\'intervenant', active: true },
];
const MOTIFS_DE_SUSPENSION = [
  { id: 'e6100000-0000-4000-8000-000000000001', code: 'HOSPITALISATION', libelle: 'Hospitalisation', active: true },
  { id: 'e6100000-0000-4000-8000-000000000002', code: 'ABSENCE_DE_L_USAGER', libelle: 'Absence de l\'usager', active: true },
];

type Valeur = { id: string; code: string; libelleFrancais: string };
const SERVICES = (donneesReferentiels.valeurs as unknown as Record<string, Valeur[]>)['service-offert'];

const choix = (valeur: { id: string; code: string; libelle: string }) =>
  ({ id: valeur.id, code: valeur.code, libelle: valeur.libelle });
const refus = (route: Route, statut: number, detail: string, extra: object = {}) =>
  route.fulfill({ status: statut, contentType: 'application/problem+json', json: { status: statut, detail, ...extra } });
const corps = (route: Route): Record<string, unknown> => {
  try {
    return JSON.parse(route.request().postData() ?? '{}') as Record<string, unknown>;
  } catch {
    return {};
  }
};

interface OccurrenceSimulee {
  identifiant: string;
  jour: string;
  debut: string;
  participants: string[];
}

const occurrence = (o: OccurrenceSimulee) => ({
  identifiant: o.identifiant, intervention: 'e6200000-0000-4000-8000-000000000001', jour: o.jour, debut: o.debut,
  fin: '09:45', debutLocal: `${o.jour}T${o.debut}`, dureeMinutes: 45,
  mode: { id: 'm1', code: 'VISITE_A_DOMICILE', libelle: 'Visite à domicile' },
  service: { id: 's1', code: 'SOINS_INFIRMIERS', libelle: 'Soins infirmiers' },
  priorite: { id: 'p1', code: 'REGULIERE', libelle: 'Régulière' }, lieu: '12, rue de la Mer, Gaspé',
  usager: { identifiant: USAGER_DE_LA_CONTINUITE, nom: 'Boucher, Sophie' },
  equipe: { id: EQUIPE_DE_PLANIFICATION, code: null, libelle: 'Soutien à domicile Est' },
  participants: o.participants.map((intervenant) => ({ intervenant, motifDAcceptation: null, avertissementsAcceptes: [] })),
  competencesRequises: [], statut: 'PREVUE', libelleStatut: 'Prévue', motifAnnulation: null,
  recurrence: 'Chaque semaine (mardi), 4 occurrence(s)',
});

const conflitsDe = (intervenant: string, o: OccurrenceSimulee) => {
  if (intervenant === SANS_HORAIRE) {
    return [{ intervenant, nature: 'INDISPONIBILITE', gravite: 'AVERTISSEMENT',
      libelle: 'Avertissement — Hors de sa disponibilité (horaire, pause ou absence)', detail: `${o.jour} ${o.debut}–09:45` }];
  }
  if (intervenant === 'pilote.clinique') {
    return [{ intervenant, nature: 'COMPETENCE_MANQUANTE', gravite: 'BLOCAGE',
      libelle: 'Bloquant — Compétence ou qualification manquante', detail: 'Soins de plaies' }];
  }
  return [];
};

export async function simulerLaContinuite(page: Page): Promise<void> {
  const occurrences: OccurrenceSimulee[] = [
    { identifiant: 'e6300000-0000-4000-8000-000000000001', jour: '2026-11-25', debut: '09:00', participants: [SORTANT] },
    { identifiant: 'e6300000-0000-4000-8000-000000000002', jour: '2026-12-02', debut: '09:00', participants: [SORTANT] },
  ];
  const suspensions: Record<string, unknown>[] = [];
  const transferts: Record<string, unknown>[] = [];
  let compteur = 0;
  const nouvelId = () => `e6900000-0000-4000-8000-${String(++compteur).padStart(12, '0')}`;
  const pilote = () => (identiteDuScenario()?.roles ?? []).includes('ROLE_TS_PILOTAGE');
  const moi = () => identiteDuScenario()?.identifiant ?? 'pilote.clinique';

  /** US-585 : un blocage ne se lève que demandé, motivé, et par qui peut déroger — le pilotage. */
  const bloque = (conflits: { gravite: string }[]) => conflits.some((c) => c.gravite === 'BLOCAGE');
  const refusDuBlocage = (route: Route, conflits: object[]) =>
    refus(route, 422, 'Assignation refusée : un conflit la bloque selon la règle de l\'établissement. Vous pouvez y '
      + 'déroger en donnant un motif; la dérogation est consignée.', { title: 'Conflit bloquant', conflits,
      derogeable: pilote() });

  const apercu = (saisie: Record<string, unknown>) => {
    const sortant = String(saisie['sortant'] ?? '');
    const entrant = String(saisie['entrant'] ?? '');
    const jusquAu = (saisie['jusquAu'] as string | null) ?? null;
    const derogation = saisie['derogation'] === true;
    const siennes = occurrences.filter((o) => o.participants.includes(sortant) && (!jusquAu || o.jour <= jusquAu));
    const bloquees = siennes.filter((o) => bloque(conflitsDe(entrant, o)));
    const elements = [
      ...siennes.map((o) => {
        const conflits = conflitsDe(entrant, o);
        const passe = derogation || !bloque(conflits);
        return { nature: 'OCCURRENCE', libelleNature: 'Intervention planifiée', identifiant: o.identifiant,
          usager: USAGER_DE_LA_CONTINUITE, libelle: `Visite à domicile — ${o.jour} à ${o.debut}`, transferable: passe,
          empechement: passe ? null : `${conflits[0].libelle} : ${conflits[0].detail}`,
          avertissements: passe ? conflits : [] };
      }),
      { nature: 'TACHE', libelleNature: 'Tâche', identifiant: 'e6400000-0000-4000-8000-000000000001',
        usager: USAGER_DE_LA_CONTINUITE, libelle: 'Rappeler la fille de l\'usagère', transferable: true,
        empechement: null, avertissements: [] },
      { nature: 'DEMANDE', libelleNature: 'Demande de services', identifiant: 'e6500000-0000-4000-8000-000000000001',
        usager: USAGER_DE_LA_CONTINUITE, libelle: 'Demande d\'aide à domicile', transferable: false,
        empechement: `${entrant} n'est pas membre de l'équipe qui traite cette demande.`, avertissements: [] },
      // ADR-0058 : le plan dont un élément actif est confié à l'intervenant qui part, et, pour le suivi d'un
      // usager, son épisode, qui passe à l'équipe de l'intervenant qui reçoit.
      { nature: 'PLAN', libelleNature: 'Plan d\'intervention', identifiant: 'e6600000-0000-4000-8000-000000000001',
        usager: USAGER_DE_LA_CONTINUITE, libelle: 'PTI de Mme Tremblay', transferable: true, empechement: null,
        avertissements: [] },
      ...(saisie['usager'] ? [{ nature: 'SUIVI', libelleNature: 'Épisode de suivi',
        identifiant: 'e6700000-0000-4000-8000-000000000001', usager: USAGER_DE_LA_CONTINUITE,
        libelle: 'Suivi de l\'usager, à l\'équipe Soins infirmiers Ouest', transferable: true, empechement: null,
        avertissements: [] }] : []),
    ];
    const passent = elements.filter((e) => e.transferable);
    return { sortant, entrant, usager: (saisie['usager'] as string | null) ?? null,
      dateDEffet: String(saisie['dateDEffet']), enBloc: !saisie['usager'], elements, transferables: passent.length,
      laissesEnPlace: elements.length - passent.length,
      avertissements: passent.reduce((total, e) => total + e.avertissements.length, 0), naturesNonOffertes: [],
      jusquAu, derogeable: bloquees.length > 0 && pilote() };
  };

  /** Le refus d'un transfert mal formé, en clair, ou rien s'il se tient. */
  const refusDuTransfert = (saisie: Record<string, unknown>): string | null => {
    if (!saisie['sortant'] || !saisie['entrant']) return 'Un transfert nomme l\'intervenant qui part et celui qui reçoit.';
    if (saisie['sortant'] === saisie['entrant']) return 'Un transfert va d\'un intervenant à un autre.';
    if (!saisie['dateDEffet'] || String(saisie['dateDEffet']) < AUJOURD_HUI) {
      return 'Un transfert prend effet aujourd\'hui ou plus tard, au calendrier de l\'établissement.';
    }
    if (saisie['jusquAu'] && String(saisie['jusquAu']) < String(saisie['dateDEffet'])) {
      return 'Un transfert temporaire finit au plus tôt le jour de sa date d\'effet.';
    }
    return MOTIFS_DE_TRANSFERT.some((m) => m.id === saisie['motif'])
      ? null : 'Une valeur de « Motifs de remplacement et de transfert » est obligatoire.';
  };

  await page.route('**/api/referentiels/motif-de-transfert', (route) => route.fulfill({ json: MOTIFS_DE_TRANSFERT }));
  await page.route('**/api/referentiels/motif-de-suspension', (route) => route.fulfill({ json: MOTIFS_DE_SUSPENSION }));

  await page.route('**/api/planification/**', async (route) => {
    const requete = route.request();
    const url = new URL(requete.url());
    const chemin = decodeURIComponent(url.pathname.replace(/^.*\/api\/planification/, ''));
    const methode = requete.method();
    const aRemplacer = /^\/intervenants\/([^/]+)\/occurrences-a-remplacer$/.exec(chemin);
    const remplacants = /^\/occurrences\/([^/]+)\/remplacants$/.exec(chemin);
    const remplacement = /^\/occurrences\/([^/]+)\/remplacement$/.exec(chemin);
    const suspensionsDe = /^\/usagers\/([^/]+)\/suspensions$/.exec(chemin);
    const reprise = /^\/suspensions\/([^/]+)\/reprise$/.exec(chemin);
    const propositions = /^\/intervenants\/([^/]+)\/propositions-de-continuite$/.exec(chemin);
    const retour = /^\/transferts\/([^/]+)\/retour$/.exec(chemin);
    const estDeLaContinuite = aRemplacer || remplacants || remplacement || suspensionsDe || reprise || propositions
      || chemin.startsWith('/transferts');
    if (!estDeLaContinuite) return route.fallback();
    if (!pilote()) return refus(route, 403, 'Permission requise absente : planification.continuite.gerer');
    if (propositions) {
      return route.fulfill({ json: donneesDuSeuil.propositions.filter((p) => p.intervenant === propositions[1]) });
    }
    if (retour && methode === 'POST') {
      const origine = transferts.find((t) => t['identifiant'] === retour[1]);
      if (!origine) return refus(route, 404, `Transfert introuvable : ${retour[1]}`);
      if (!origine['jusquAu'] || origine['retourDe']) {
        return refus(route, 422, 'Seul un transfert temporaire se rend à l\'intervenant de retour.');
      }
      if (origine['rendu']) return refus(route, 422, 'Ce transfert temporaire est déjà rendu.');
      const saisie = corps(route);
      const motif = MOTIFS_DE_TRANSFERT.find((m) => m.id === saisie['motif']);
      if (!motif) return refus(route, 422, 'Une valeur de « Motifs de remplacement et de transfert » est obligatoire.');
      // Les occurrences de la période restent à qui les a reçues : seuls les éléments des autres modules reviennent.
      const elements = (origine['elements'] as { nature: string; transferable: boolean }[])
        .filter((e) => e.transferable && e.nature !== 'OCCURRENCE');
      origine['rendu'] = true;
      const rendu = { ...origine, identifiant: nouvelId(), sortant: origine['entrant'], entrant: origine['sortant'],
        usager: origine['usager'], dateDEffet: AUJOURD_HUI, motif: choix(motif),
        precision: (saisie['precision'] as string | null) ?? null,
        motifDAcceptation: (saisie['motifDAcceptation'] as string | null) ?? null, par: moi(),
        transferes: elements.length, laissesEnPlace: 0, elements, jusquAu: null, retourDe: origine['identifiant'],
        rendu: false };
      transferts.unshift(rendu);
      return route.fulfill({ status: 201, json: rendu });
    }

    if (aRemplacer && methode === 'GET') {
      return route.fulfill({ json: occurrences.filter((o) => o.participants.includes(aRemplacer[1]))
        .map((o) => ({ occurrence: occurrence(o), indisponible: o.jour === '2026-11-25' })) });
    }
    if (remplacants && methode === 'GET') {
      const visee = occurrences.find((o) => o.identifiant === remplacants[1]);
      if (!visee) return refus(route, 404, `Occurrence introuvable : ${remplacants[1]}`);
      return route.fulfill({ json: ['inf.gagnon', 'pilote.clinique'].map((intervenant) => {
        const conflits = conflitsDe(intervenant, visee);
        return { intervenant, proposable: !conflits.some((c) => c.gravite === 'BLOCAGE'), conflits };
      }) });
    }
    if (remplacement && methode === 'POST') {
      const visee = occurrences.find((o) => o.identifiant === remplacement[1]);
      if (!visee) return refus(route, 404, `Occurrence introuvable : ${remplacement[1]}`);
      const saisie = corps(route);
      const entrant = String(saisie['entrant'] ?? '');
      if (!entrant) return refus(route, 422, 'Un remplacement nomme l\'intervenant qui part et celui qui le remplace.');
      if (!MOTIFS_DE_TRANSFERT.some((m) => m.id === saisie['motif'])) {
        return refus(route, 422, 'Une valeur de « Motifs de remplacement et de transfert » est obligatoire.');
      }
      const conflits = conflitsDe(entrant, visee);
      if (bloque(conflits) && !(saisie['derogation'] === true && saisie['motifDAcceptation'] && pilote())) {
        return refusDuBlocage(route, conflits);
      }
      if (conflits.length && !saisie['motifDAcceptation']) {
        return refus(route, 409, 'Assignation en attente : acceptez les avertissements en donnant un motif.',
          { title: 'Avertissements à accepter', conflits });
      }
      const touchees = saisie['toutesLesOccurrencesAVenir']
        ? occurrences.filter((o) => o.jour >= visee.jour && o.participants.includes(String(saisie['sortant'])))
        : [visee];
      touchees.forEach((o) => { o.participants = [entrant]; });
      return route.fulfill({ json: { occurrences: touchees.map(occurrence), avertissementsAcceptes: conflits } });
    }
    if (suspensionsDe && methode === 'GET') {
      return route.fulfill({ json: suspensions.filter((s) => s['usager'] === suspensionsDe[1])
        .slice().reverse() });
    }
    if (suspensionsDe && methode === 'POST') {
      const saisie = corps(route);
      const motif = MOTIFS_DE_SUSPENSION.find((m) => m.id === saisie['motif']);
      if (!motif) return refus(route, 422, 'Une valeur de « Motifs de suspension des services » est obligatoire.');
      const du = String(saisie['du'] ?? '');
      if (!du) return refus(route, 422, 'Une suspension dit à compter de quel jour.');
      if (du < AUJOURD_HUI) {
        return refus(route, 422, 'Une suspension ne commence pas dans le passé : ce qui a eu lieu ne se suspend pas.');
      }
      const au = (saisie['au'] as string | null) || null;
      if (au && au < du) return refus(route, 422, 'Le dernier jour suspendu ne précède pas le premier.');
      const vises = ((saisie['services'] ?? []) as string[]).map((id) => SERVICES.find((v) => v.id === id))
        .filter((v): v is Valeur => v !== undefined);
      const soins = !vises.length || vises.some((v) => v.code === 'SOINS_INFIRMIERS');
      const tenues = soins ? occurrences.filter((o) => o.jour >= du && (!au || o.jour <= au)) : [];
      const suspension = { identifiant: nouvelId(), usager: suspensionsDe[1], motif: choix(motif),
        precision: (saisie['precision'] as string | null) ?? null, du, au,
        services: vises.map((v) => ({ id: v.id, code: v.code, libelle: v.libelleFrancais })), par: moi(),
        le: `${AUJOURD_HUI}T15:00:00Z`, enCours: true, reprise: null, nombreSuspendues: tenues.length,
        nombreReprises: 0, occurrences: tenues.map(occurrence) };
      suspensions.push(suspension);
      return route.fulfill({ status: 201, json: suspension });
    }
    if (reprise && methode === 'POST') {
      const suspension = suspensions.find((s) => s['identifiant'] === reprise[1]);
      if (!suspension) return refus(route, 404, `Suspension introuvable : ${reprise[1]}`);
      if (!suspension['enCours']) return refus(route, 422, 'Ces services ont déjà repris.');
      const saisie = corps(route);
      const le = String(saisie['le'] ?? '');
      if (!le) return refus(route, 422, 'Une reprise dit à compter de quel jour les services reprennent.');
      if (le < String(suspension['du'])) {
        return refus(route, 422, 'Les services reprennent aujourd\'hui ou plus tard, et pas avant le début de la suspension.');
      }
      Object.assign(suspension, { enCours: false, nombreReprises: suspension['nombreSuspendues'],
        reprise: { le, note: (saisie['note'] as string | null) ?? null, par: moi(), enregistreeA: `${AUJOURD_HUI}T16:00:00Z` } });
      return route.fulfill({ json: suspension });
    }
    if (chemin === '/transferts/apercu' && methode === 'POST') {
      const saisie = corps(route);
      const refuse = refusDuTransfert(saisie);
      return refuse ? refus(route, 422, refuse) : route.fulfill({ json: apercu(saisie) });
    }
    if (chemin === '/transferts' && methode === 'POST') {
      const saisie = corps(route);
      const refuse = refusDuTransfert(saisie);
      if (refuse) return refus(route, 422, refuse);
      const vu = apercu(saisie);
      const conflits = vu.elements.flatMap((e) => (e.transferable ? e.avertissements : []));
      if (bloque(conflits) && !(saisie['motifDAcceptation'] && pilote())) return refusDuBlocage(route, conflits);
      if (conflits.length && !saisie['motifDAcceptation']) {
        return refus(route, 409, 'Assignation en attente : acceptez les avertissements en donnant un motif.',
          { title: 'Avertissements à accepter', conflits });
      }
      const passees = new Set(vu.elements.filter((e) => e.transferable).map((e) => e.identifiant));
      occurrences.filter((o) => passees.has(o.identifiant)).forEach((o) => { o.participants = [vu.entrant]; });
      const fait = { identifiant: nouvelId(), sortant: vu.sortant, entrant: vu.entrant, usager: vu.usager,
        dateDEffet: vu.dateDEffet, enBloc: vu.enBloc,
        motif: choix(MOTIFS_DE_TRANSFERT.find((m) => m.id === saisie['motif'])!),
        precision: (saisie['precision'] as string | null) ?? null,
        motifDAcceptation: (saisie['motifDAcceptation'] as string | null) ?? null, par: moi(),
        le: `${AUJOURD_HUI}T17:00:00Z`, transferes: vu.transferables, laissesEnPlace: vu.laissesEnPlace,
        elements: vu.elements, jusquAu: vu.jusquAu, retourDe: null, rendu: false };
      transferts.unshift(fait);
      return route.fulfill({ status: 201, json: fait });
    }
    if (chemin === '/transferts' && methode === 'GET') return route.fulfill({ json: transferts });
    return refus(route, 404, `Adresse inconnue : ${chemin}`);
  });
}
