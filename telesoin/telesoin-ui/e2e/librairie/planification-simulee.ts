import { Page, Route } from '@playwright/test';

import donneesReferentiels from '../exigences/donnees/referentiels.json' with { type: 'json' };
import { identiteDuScenario } from './connexion';
import { USAGER_DE_LA_FICHE } from './fiche-usager-simulee';

/**
 * Doublure de la planification et de l'agenda (lot E2, critères 5.2, 5.3 et 5.8, ADR-0040), avec un état
 * propre à la page que les écritures modifient et que les lectures relisent — comme le serveur.
 *
 * <p>Reprend les règles du serveur qui se voient à l'écran : une compétence requise et non reconnue
 * bloque l'assignation (422); un intervenant sans horaire saisi (« inf.gagnon ») lève un avertissement
 * d'indisponibilité qu'un motif accepte (409, puis 200); motif d'annulation exigé. Chez un usager dont une
 * consigne exige deux intervenants — sa catégorie porte l'attribut « exigeDeuxIntervenants » au référentiel —,
 * une assignation qui laisserait un intervenant seul est bloquée (422, critère 3.5, ADR-0055). Une occurrence se
 * lit aussi par son identifiant (US-575, Q-E01-2). Un blocage se lève par une dérogation motivée du pilotage
 * (US-585, ADR-0184), consignée sur le participant avec sa gravité. Les compétences portent leur date de validité;
 * échue au jour de l'occurrence, l'une d'elles avertit, et le relevé des échéances la nomme (US-582, ADR-0185).
 */

export const EQUIPE_DE_PLANIFICATION = 'e2000000-0000-4000-8000-000000000001';
export const SANS_HORAIRE = 'inf.gagnon';
const LUNDI = '2026-11-23';
const JOURS = ['Lundi', 'Mardi', 'Mercredi', 'Jeudi', 'Vendredi', 'Samedi', 'Dimanche'];
const MOIS = ['janvier', 'février', 'mars', 'avril', 'mai', 'juin', 'juillet', 'août', 'septembre', 'octobre',
  'novembre', 'décembre'];

type Statut = 'PREVUE' | 'DEPLACEE' | 'ANNULEE';

interface Participant {
  intervenant: string;
  motifDAcceptation: string | null;
  avertissementsAcceptes: string[];
}

interface OccurrenceSimulee {
  identifiant: string;
  intervention: string;
  jour: string;
  debut: string;
  fin: string;
  dureeMinutes: number;
  mode: { id: string; code: string; libelle: string };
  service: { id: string; code: string; libelle: string };
  priorite: { id: string; code: string; libelle: string };
  lieu: string;
  usager: { identifiant: string; nom: string } | null;
  participants: Participant[];
  competencesRequises: string[];
  statut: Statut;
  motifAnnulation: string | null;
  recurrence: string;
}

type Valeur = { id: string; code: string; libelleFrancais: string };
const valeurs = donneesReferentiels.valeurs as unknown as Record<string, Valeur[]>;

function choix(type: string, cle: string) {
  const valeur = valeurs[type].find((candidate) => candidate.id === cle || candidate.code === cle);
  return valeur ? { id: valeur.id, code: valeur.code, libelle: valeur.libelleFrancais } : null;
}

const refus = (route: Route, statut: number, detail: string, extra: object = {}) =>
  route.fulfill({ status: statut, contentType: 'application/problem+json', json: { status: statut, detail, ...extra } });
const corps = (route: Route) => (route.request().postDataJSON() ?? {}) as Record<string, unknown>;

function plus(jour: string, jours: number): string {
  const date = new Date(`${jour}T12:00:00Z`);
  date.setUTCDate(date.getUTCDate() + jours);
  return date.toISOString().slice(0, 10);
}

function ecart(du: string, au: string): number {
  return Math.round((Date.parse(`${au}T12:00:00Z`) - Date.parse(`${du}T12:00:00Z`)) / 86_400_000);
}

interface CompetenceSimulee {
  id: string;
  code: string;
  libelle: string;
  attribueePar: string;
  attribueeA: string;
  valideJusquau: string | null;
}

function reconnue(code: string, valideJusquau: string | null): CompetenceSimulee {
  return { ...choix('competence', code)!, attribueePar: 'pilote.clinique', attribueeA: '2026-01-05T15:00:00Z',
    valideJusquau };
}

function lundiDe(jour: string): string {
  const rang = (new Date(`${jour}T12:00:00Z`).getUTCDay() + 6) % 7;
  return plus(jour, -rang);
}

function enClair(jour: string): string {
  const date = new Date(`${jour}T12:00:00Z`);
  return `${JOURS[(date.getUTCDay() + 6) % 7]} ${date.getUTCDate()} ${MOIS[date.getUTCMonth()]} ${date.getUTCFullYear()}`;
}

function heurePlus(heure: string, minutes: number): string {
  const [h, m] = heure.split(':').map(Number);
  const total = h * 60 + m + minutes;
  return `${String(Math.floor(total / 60) % 24).padStart(2, '0')}:${String(total % 60).padStart(2, '0')}`;
}

/**
 * Consignes de sécurité en vigueur de l'usager simulé (critère 3.5, ADR-0051), que le serveur joint à chaque
 * occurrence de l'agenda par le port de la fiche usager.
 */
export const CONSIGNES_DE_L_USAGER_SIMULE = [
  { categorie: 'Risque au domicile', texte: 'Chien à attacher avant d\'entrer' },
];

/** L'usager simulé dont la consigne exige deux intervenants (critère 3.5, ADR-0055). */
export const USAGER_A_DEUX = { identifiant: 'e3300000-0000-4000-8000-000000000001', nom: 'Côté, Gilles' };

export const CONSIGNE_A_DEUX = {
  categorie: 'Intervention à deux', texte: 'Usager au comportement imprévisible : toujours entrer à deux',
};

/** Les catégories de consigne qui exigent deux intervenants : lues de l'attribut du référentiel, non du code. */
const CATEGORIES_A_DEUX = (valeurs['categorie-de-consigne-de-securite'] as unknown as
  { libelleFrancais: string; attributs: Record<string, string> }[])
  .filter((categorie) => categorie.attributs['exigeDeuxIntervenants'] === 'true')
  .map((categorie) => categorie.libelleFrancais);

function consignesDe(usager: OccurrenceSimulee['usager']) {
  if (!usager) return [];
  return usager.identifiant === USAGER_A_DEUX.identifiant ? [CONSIGNE_A_DEUX] : CONSIGNES_DE_L_USAGER_SIMULE;
}

function vue(occurrence: OccurrenceSimulee) {
  const libelles: Record<Statut, string> = { PREVUE: 'Prévue', DEPLACEE: 'Déplacée', ANNULEE: 'Annulée' };
  return {
    ...occurrence, debutLocal: `${occurrence.jour}T${occurrence.debut}`,
    equipe: { id: EQUIPE_DE_PLANIFICATION, code: null, libelle: 'Soutien à domicile Est' },
    libelleStatut: libelles[occurrence.statut],
    consignes: consignesDe(occurrence.usager),
  };
}

export async function simulerLaPlanification(page: Page): Promise<void> {
  let compteur = 0;
  const nouvelId = () => `e3000000-0000-4000-8000-${String(++compteur).padStart(12, '0')}`;
  // US-582 : des compétences à échéance, au jour simulé du lundi 23 novembre 2026 — une échue, deux à échoir.
  const competences = new Map<string, CompetenceSimulee[]>([
    ['pilote.clinique', [reconnue('PERMIS_DE_CONDUIRE', '2026-11-20'), reconnue('INTERVENTION_EN_ANGLAIS', '2027-01-15')]],
    ['inf.tremblay', [reconnue('INTERVENTION_EN_ANGLAIS', '2026-12-10')]],
  ]);
  const vueDesCompetences = (intervenant: string) => ({ intervenant, competences: (competences.get(intervenant) ?? [])
    .map((c) => ({ ...c, echue: c.valideJusquau !== null && c.valideJusquau < LUNDI })) });
  const releve = (jours: number) => {
    const limite = plus(LUNDI, jours);
    const echeances = [...competences.entries()].flatMap(([intervenant, siennes]) => siennes
      .filter((c) => c.valideJusquau !== null && c.valideJusquau <= limite)
      .map((c) => ({ intervenant, competence: c.id, code: c.code, libelle: c.libelle, valideJusquau: c.valideJusquau!,
        etat: c.valideJusquau! < LUNDI ? 'ECHUE' : 'A_ECHOIR', jours: ecart(LUNDI, c.valideJusquau!) })))
      .sort((a, b) => a.jours - b.jours || a.intervenant.localeCompare(b.intervenant));
    return { aujourdHui: LUNDI, horizon: jours, echeances };
  };
  // ADR-0184 : comme le serveur, chaque déplacement se consigne — périodes, auteur, instant et motif —, en ajout seul.
  const deplacements = new Map<string, { quitte: string; nouvelle: string; par: string; le: string;
    motif: string | null; derogation: boolean; conflits: [] }[]>();
  const occurrences: OccurrenceSimulee[] = [
    {
      identifiant: 'e3100000-0000-4000-8000-000000000001', intervention: 'e3200000-0000-4000-8000-000000000001',
      jour: '2026-11-24', debut: '09:00', fin: '09:45', dureeMinutes: 45,
      mode: choix('mode-d-intervention', 'VISITE_A_DOMICILE')!, service: choix('service-offert', 'SOINS_INFIRMIERS')!,
      priorite: choix('priorite-d-intervention', 'REGULIERE')!, lieu: '1200, rue des Érables, Québec',
      usager: { identifiant: '9629ae7d-c43e-47d5-bb40-74b3af9d01a8', nom: 'Boucher, Sophie' },
      participants: [{ intervenant: 'inf.tremblay', motifDAcceptation: null, avertissementsAcceptes: [] }],
      competencesRequises: [], statut: 'PREVUE', motifAnnulation: null,
      recurrence: 'Chaque semaine (mardi), 4 occurrence(s)',
    },
    {
      identifiant: 'e3100000-0000-4000-8000-000000000002', intervention: 'e3200000-0000-4000-8000-000000000002',
      jour: '2026-11-24', debut: '13:00', fin: '14:00', dureeMinutes: 60,
      mode: choix('mode-d-intervention', 'RENCONTRE_INTERPROFESSIONNELLE')!,
      service: choix('service-offert', 'SOINS_INFIRMIERS')!, priorite: choix('priorite-d-intervention', 'PRIORITAIRE')!,
      lieu: 'CLSC de Charlesbourg, salle 2', usager: null, participants: [],
      competencesRequises: ['Permis de conduire valide'], statut: 'PREVUE', motifAnnulation: null,
      recurrence: 'Intervention unique',
    },
    {
      identifiant: 'e3100000-0000-4000-8000-000000000003', intervention: 'e3200000-0000-4000-8000-000000000003',
      jour: '2026-11-26', debut: '10:00', fin: '11:00', dureeMinutes: 60,
      mode: choix('mode-d-intervention', 'VISITE_A_DOMICILE')!, service: choix('service-offert', 'SOINS_INFIRMIERS')!,
      priorite: choix('priorite-d-intervention', 'REGULIERE')!, lieu: '45, avenue des Pins, Québec',
      usager: USAGER_A_DEUX, participants: [], competencesRequises: [], statut: 'PREVUE', motifAnnulation: null,
      recurrence: 'Intervention unique',
    },
  ];

  const agenda = (portee: string, etendue: string, jour: string, filtre: (o: OccurrenceSimulee) => boolean) => {
    const du = etendue === 'JOUR' ? jour : lundiDe(jour);
    const nombre = etendue === 'JOUR' ? 1 : 7;
    const jours = Array.from({ length: nombre }, (_, rang) => plus(du, rang)).map((date) => ({
      date, libelle: enClair(date),
      occurrences: occurrences.filter((o) => o.jour === date && filtre(o))
        .sort((a, b) => a.debut.localeCompare(b.debut)).map(vue),
    }));
    return { portee, vue: etendue, du, au: plus(du, nombre - 1), fuseau: 'America/Toronto', jours };
  };

  const assigner = async (route: Route, occurrence: OccurrenceSimulee) => {
    const saisie = corps(route);
    const intervenants = (saisie['intervenants'] ?? []) as string[];
    const motif = saisie['motifDAcceptation'] ? String(saisie['motifDAcceptation']) : null;
    if (intervenants.length === 0) return refus(route, 422, 'Choisissez au moins un intervenant à assigner.');
    const conflits: { intervenant: string; nature: string; gravite: string; libelle: string; detail: string }[] = [];
    for (const intervenant of intervenants) {
      // US-582 : comme le serveur, une compétence se juge au jour de l'occurrence; échue, elle avertit.
      const siennes = competences.get(intervenant) ?? [];
      const valides = siennes.filter((c) => c.valideJusquau === null || c.valideJusquau >= occurrence.jour)
        .map((c) => c.libelle);
      const echues = siennes.filter((c) => !valides.includes(c.libelle)).map((c) => c.libelle);
      const manquantes = occurrence.competencesRequises.filter((c) => !valides.includes(c) && !echues.includes(c));
      if (manquantes.length) {
        conflits.push({ intervenant, nature: 'COMPETENCE_MANQUANTE', gravite: 'BLOCAGE',
          libelle: 'Bloquant — Compétence ou qualification manquante', detail: manquantes.join(', ') });
      }
      const requisesEchues = occurrence.competencesRequises.filter((c) => echues.includes(c));
      if (requisesEchues.length) {
        conflits.push({ intervenant, nature: 'COMPETENCE_ECHUE', gravite: 'AVERTISSEMENT',
          libelle: 'Avertissement — Compétence échue au jour de l\'intervention', detail: requisesEchues.join(', ') });
      }
      if (intervenant === SANS_HORAIRE) {
        conflits.push({ intervenant, nature: 'INDISPONIBILITE', gravite: 'AVERTISSEMENT',
          libelle: 'Avertissement — Hors de sa disponibilité (horaire, pause ou absence)',
          detail: `${occurrence.jour} ${occurrence.debut}–${occurrence.fin}` });
      }
    }
    const aDeux = consignesDe(occurrence.usager).filter((consigne) => CATEGORIES_A_DEUX.includes(consigne.categorie));
    const effectif = new Set([...occurrence.participants.map((p) => p.intervenant), ...intervenants]).size;
    if (aDeux.length && effectif < 2) {
      for (const intervenant of intervenants) {
        conflits.push({ intervenant, nature: 'DEUX_INTERVENANTS_REQUIS', gravite: 'BLOCAGE',
          libelle: 'Bloquant — Une consigne de sécurité exige deux intervenants',
          detail: aDeux.map((consigne) => `${consigne.categorie} : ${consigne.texte}`).join('; ') });
      }
    }
    // US-585 (ADR-0184) : comme le serveur, le pilotage tient la permission de déroger de son rôle de départ; un
    // blocage se lève seulement par la dérogation demandée et motivée, jamais par un motif seul.
    const peutDeroger = identiteDuScenario()?.roles.includes('ROLE_TS_PILOTAGE') ?? false;
    const derogation = saisie['derogation'] === true && peutDeroger && motif !== null && motif.trim() !== '';
    if (conflits.some((c) => c.gravite === 'BLOCAGE') && !derogation) {
      return refus(route, 422, 'Assignation refusée : un conflit la bloque selon la règle de l\'établissement.',
        { title: 'Assignation bloquée', conflits, derogeable: peutDeroger });
    }
    if (conflits.length && !motif) {
      return refus(route, 409, 'Assignation en attente : acceptez les avertissements en donnant un motif.',
        { title: 'Avertissements à accepter', conflits });
    }
    for (const intervenant of intervenants) {
      const siens = conflits.filter((c) => c.intervenant === intervenant);
      occurrence.participants.push({ intervenant, motifDAcceptation: siens.length ? motif : null,
        avertissementsAcceptes: siens.map((c) => `${c.libelle} : ${c.detail}`) });
    }
    return route.fulfill({ json: { occurrences: [vue(occurrence)], avertissementsAcceptes: conflits } });
  };

  const planifier = async (route: Route) => {
    const saisie = corps(route);
    const mode = choix('mode-d-intervention', String(saisie['mode'] ?? ''));
    const service = choix('service-offert', String(saisie['service'] ?? ''));
    const priorite = choix('priorite-d-intervention', String(saisie['priorite'] ?? ''));
    // Comme le serveur : une intervention sans mode, service ou priorité est refusée, jamais rendue incomplète.
    if (!mode || !service || !priorite) {
      return refus(route, 422, 'Le mode, le service et la priorité sont obligatoires.');
    }
    const premier = String(saisie['premierJour'] ?? '');
    if (!premier || premier < LUNDI) {
      return refus(route, 422, 'Une intervention se planifie à compter d\'aujourd\'hui, au calendrier de l\'établissement.');
    }
    const recurrence = saisie['recurrence'] as { frequence: string; intervalle: number; nombre: number | null } | null;
    const nombre = recurrence ? Number(recurrence.nombre ?? 1) : 1;
    const pas = recurrence ? (recurrence.frequence === 'HEBDOMADAIRE' ? 7 : 1) * Number(recurrence.intervalle || 1) : 0;
    const intervention = nouvelId();
    const debut = String(saisie['fenetreDebut']);
    const duree = Number(saisie['dureeMinutes']);
    const creees = Array.from({ length: nombre }, (_, rang): OccurrenceSimulee => ({
      identifiant: nouvelId(), intervention, jour: plus(premier, rang * pas), debut, fin: heurePlus(debut, duree),
      dureeMinutes: duree, mode, service,
      priorite, lieu: String(saisie['lieu'] ?? ''),
      usager: saisie['usager'] ? { identifiant: String(saisie['usager']), nom: 'Boucher, Sophie' } : null,
      participants: [], competencesRequises: ((saisie['competences'] ?? []) as string[])
        .map((id) => choix('competence', id)!.libelle), statut: 'PREVUE', motifAnnulation: null,
      recurrence: recurrence ? `${recurrence.frequence === 'HEBDOMADAIRE' ? 'Chaque semaine' : 'Chaque jour'}, `
        + `${nombre} occurrence(s)` : 'Intervention unique',
    }));
    occurrences.push(...creees);
    return route.fulfill({ status: 201, json: { identifiant: intervention, recurrence: creees[0].recurrence,
      regleRfc5545: null, occurrences: creees.map(vue) } });
  };

  await page.route('**/api/planification/**', async (route) => {
    const requete = route.request();
    const url = new URL(requete.url());
    const chemin = decodeURIComponent(url.pathname.replace(/^.*\/api\/planification/, ''));
    const methode = requete.method();
    const etendue = url.searchParams.get('vue') ?? 'SEMAINE';
    const jour = url.searchParams.get('jour') ?? LUNDI;
    const moi = identiteDuScenario()?.identifiant ?? 'inf.tremblay';

    if (chemin === '/agenda' && methode === 'GET') {
      const intervenant = url.searchParams.get('intervenant');
      const qui = intervenant ?? moi;
      return route.fulfill({ json: agenda(intervenant ? `Agenda de ${qui}` : 'Mon agenda', etendue, jour,
        (o) => o.participants.some((p) => p.intervenant === qui)) });
    }
    if (chemin === '/equipes' && methode === 'GET') {
      return route.fulfill({ json: [{ identifiant: EQUIPE_DE_PLANIFICATION, libelle: 'Soutien à domicile Est',
        membres: ['inf.gagnon', 'inf.tremblay', 'pilote.clinique'] }] });
    }
    if (chemin === `/equipes/${EQUIPE_DE_PLANIFICATION}/agenda` && methode === 'GET') {
      return route.fulfill({ json: agenda('Agenda de l\'équipe Soutien à domicile Est', etendue, jour, () => true) });
    }
    if (chemin === '/interventions' && methode === 'POST') {
      return planifier(route);
    }
    // ADR-0172 : le lieu par défaut est l'adresse du milieu de vie de l'usager; Boucher, Sophie vit à domicile.
    const lieuParDefaut = /^\/usagers\/([^/]+)\/lieu-par-defaut$/.exec(chemin);
    if (lieuParDefaut && methode === 'GET') {
      const usager = lieuParDefaut[1];
      const leJour = url.searchParams.get('jour') ?? LUNDI;
      return route.fulfill({ json: usager === USAGER_DE_LA_FICHE
        ? { usager, jour: leJour, milieu: 'Domicile', adresse: '12, rue de la Mer, Gaspé', depuis: '2026-01-05' }
        : { usager, jour: leJour } });
    }
    // US-575 (Q-E01-2) : une occurrence lue par son identifiant; comme le serveur, introuvable (404) pour qui n'y
    // participe pas sans la vue d'équipe.
    const lue = /^\/occurrences\/([^/]+)$/.exec(chemin);
    if (lue && methode === 'GET') {
      const trouvee = occurrences.find((o) => o.identifiant === lue[1]);
      const voitLEquipe = identiteDuScenario()?.roles.includes('ROLE_TS_PILOTAGE') ?? false;
      if (!trouvee || (!voitLEquipe && !trouvee.participants.some((p) => p.intervenant === moi))) {
        return refus(route, 404, `Occurrence introuvable : ${lue[1]}`);
      }
      return route.fulfill({ json: vue(trouvee) });
    }
    const historique = /^\/occurrences\/([^/]+)\/deplacements$/.exec(chemin);
    if (historique && methode === 'GET') {
      if (!occurrences.some((o) => o.identifiant === historique[1])) {
        return refus(route, 404, `Occurrence introuvable : ${historique[1]}`);
      }
      return route.fulfill({ json: deplacements.get(historique[1]) ?? [] });
    }
    const occurrence = /^\/occurrences\/([^/]+)\/(assignation|deplacement|annulation)$/.exec(chemin);
    if (occurrence && methode === 'POST') {
      const trouvee = occurrences.find((o) => o.identifiant === occurrence[1]);
      if (!trouvee) return refus(route, 404, 'Occurrence introuvable.');
      if (occurrence[2] === 'assignation') return assigner(route, trouvee);
      if (occurrence[2] === 'annulation') {
        const motif = String(corps(route)['motif'] ?? '').trim();
        if (!motif) return refus(route, 422, 'Une annulation dit pourquoi : le motif est obligatoire.');
        trouvee.statut = 'ANNULEE';
        trouvee.motifAnnulation = motif;
        return route.fulfill({ json: vue(trouvee) });
      }
      const debut = String(corps(route)['debut'] ?? '');
      const quitte = `${trouvee.jour} ${trouvee.debut}–${trouvee.fin}`;
      const motifDuDeplacement = String(corps(route)['motifDAcceptation'] ?? '').trim() || null;
      trouvee.jour = debut.slice(0, 10);
      trouvee.debut = debut.slice(11, 16);
      trouvee.fin = heurePlus(trouvee.debut, trouvee.dureeMinutes);
      trouvee.statut = 'DEPLACEE';
      deplacements.set(trouvee.identifiant, [...(deplacements.get(trouvee.identifiant) ?? []), {
        quitte, nouvelle: `${trouvee.jour} ${trouvee.debut}–${trouvee.fin}`, par: moi, le: `${LUNDI} 08:00`,
        motif: motifDuDeplacement, derogation: false, conflits: [] }]);
      return route.fulfill({ json: vue(trouvee) });
    }
    if (chemin === '/competences/echeances' && methode === 'GET') {
      return route.fulfill({ json: releve(Number(url.searchParams.get('jours') ?? 60)) });
    }
    if (chemin === '/competences/echeances/csv' && methode === 'GET') {
      const lignes = releve(Number(url.searchParams.get('jours') ?? 60)).echeances
        .map((e) => [e.intervenant, e.libelle, e.valideJusquau, e.etat, String(e.jours)].join(','));
      return route.fulfill({ contentType: 'text/csv;charset=UTF-8',
        body: ['intervenant,competence,valide_jusqu_au,etat,jours', ...lignes].join('\r\n') + '\r\n' });
    }
    const competence = /^\/intervenants\/([^/]+)\/competences(?:\/([^/]+))?$/.exec(chemin);
    if (competence) {
      const intervenant = competence[1];
      const siennes = competences.get(intervenant) ?? [];
      competences.set(intervenant, siennes);
      if (methode === 'POST') {
        const valeur = choix('competence', String(corps(route)['competence'] ?? ''));
        if (!valeur) return refus(route, 400, 'Compétence illisible.');
        const valideJusquau = corps(route)['valideJusquau'] ? String(corps(route)['valideJusquau']) : null;
        const existante = siennes.find((c) => c.id === valeur.id);
        if (existante) {
          existante.valideJusquau = valideJusquau;
        } else {
          siennes.push({ ...valeur, attribueePar: moi, attribueeA: '2026-11-23T15:00:00Z', valideJusquau });
        }
        return route.fulfill({ status: 201, json: vueDesCompetences(intervenant) });
      }
      if (methode === 'DELETE') {
        competences.set(intervenant, siennes.filter((c) => c.id !== competence[2]));
      }
      return route.fulfill({ json: vueDesCompetences(intervenant) });
    }
    return refus(route, 404, 'Adresse de planification inconnue de la doublure.');
  });
}
