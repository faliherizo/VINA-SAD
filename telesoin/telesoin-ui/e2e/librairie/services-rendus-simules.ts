import { Page, Route } from '@playwright/test';

import { identiteDuScenario } from './connexion';
import { EQUIPE_DE_PLANIFICATION } from './planification-simulee';

/**
 * Doublure des services rendus (lot G, critères 7.1 à 7.6 et 9.1, ADR-0043), avec un état propre à la page
 * que les écritures modifient et que les lectures relisent — comme le serveur.
 *
 * <p>Reprend les règles du serveur qui se voient à l'écran : un statut est exigé; une nature qui n'est pas
 * « réalisé » exige un motif; « Autre motif » exige une précision; la saisie administrative cite sa
 * provenance; un service ne se confirme qu'une fois; une correction est motivée, une seule attend à la
 * fois, et son auteur ne la tranche pas; un refus est motivé. Le mécanisme offert dépend du compte :
 * l'intervenante assignée confirme elle-même, le pilotage saisit a posteriori.
 */

export const VISITE = 'e3100000-0000-4000-8000-000000000001';
export const RENCONTRE = 'e3100000-0000-4000-8000-000000000002';
export const VISITE_PASSEE = 'e3100000-0000-4000-8000-000000000003';

/**
 * Les pages où l'établissement a activé les trois mécanismes à preuve de la question 7.6 (ADR-0103) : signature de
 * l'usager et géolocalisation pour l'intervenante assignée, appel de confirmation pour le pilotage. Ailleurs, ils
 * restent désactivés, comme par défaut au serveur.
 */
const PAGES_AVEC_PREUVES = new WeakSet<Page>();

export function activerLesMecanismesAPreuve(page: Page): void {
  PAGES_AVEC_PREUVES.add(page);
}

/** L'origine de l'interface intégrée de VinaSign, là où l'établissement a retenu la signature sur place (ADR-0209). */
export const ORIGINE_VINASIGN = 'https://signer.vinasign.essai';
const PAGES_AVEC_SIGNATURE_SUR_PLACE = new WeakSet<Page>();

/** L'établissement a retenu VinaSign pour faire signer l'usager sur place (critère 7.6, ADR-0209). */
export function offrirLaSignatureSurPlace(page: Page): void {
  PAGES_AVEC_SIGNATURE_SUR_PLACE.add(page);
}

type Nature = 'REALISE' | 'PARTIELLEMENT_REALISE' | 'NON_REALISE' | 'REFUSE' | 'ANNULE' | 'REPORTE' | 'REMPLACE';
type Valeur = { id: string; libelle: string };

const STATUTS: { id: string; libelle: string; nature: Nature }[] = [
  { id: 'e4000000-0000-4000-8000-000000000001', libelle: 'Réalisé', nature: 'REALISE' },
  { id: 'e4000000-0000-4000-8000-000000000002', libelle: 'Partiellement réalisé', nature: 'PARTIELLEMENT_REALISE' },
  { id: 'e4000000-0000-4000-8000-000000000003', libelle: 'Non réalisé', nature: 'NON_REALISE' },
  { id: 'e4000000-0000-4000-8000-000000000004', libelle: 'Refusé', nature: 'REFUSE' },
  { id: 'e4000000-0000-4000-8000-000000000005', libelle: 'Annulé', nature: 'ANNULE' },
  { id: 'e4000000-0000-4000-8000-000000000006', libelle: 'Reporté', nature: 'REPORTE' },
  { id: 'e4000000-0000-4000-8000-000000000007', libelle: 'Remplacé', nature: 'REMPLACE' },
];
const MOTIFS = [
  { id: 'e4100000-0000-4000-8000-000000000001', libelle: 'Usager absent', precisionExigee: false },
  { id: 'e4100000-0000-4000-8000-000000000002', libelle: 'À la demande de l\'usager', precisionExigee: false },
  { id: 'e4100000-0000-4000-8000-000000000003', libelle: 'Autre motif', precisionExigee: true },
];
// Aucune tâche n'est semée par le serveur : celles-ci sont propres à la doublure, comme si l'établissement
// les avait saisies à l'écran Référentiels.
const TACHES: Valeur[] = [
  { id: 'e4200000-0000-4000-8000-000000000001', libelle: 'Prise des signes vitaux' },
  { id: 'e4200000-0000-4000-8000-000000000002', libelle: 'Changement de pansement' },
];
const SERVICES: Valeur[] = [
  { id: 'e4300000-0000-4000-8000-000000000001', libelle: 'Soins infirmiers' },
  { id: 'e4300000-0000-4000-8000-000000000002', libelle: 'Aide à domicile' },
];
const A_JUSTIFIER: Nature[] = ['PARTIELLEMENT_REALISE', 'NON_REALISE', 'REFUSE', 'ANNULE', 'REPORTE', 'REMPLACE'];
const LIBELLES_DES_ECARTS: Record<string, string> = {
  SANS_AUTORISATION: 'Sans autorisation : aucune demande ni aucun plan en vigueur ne l\'autorise',
  NON_CONFIRME: 'Occurrence passée dont le service n\'est pas confirmé',
  NON_ENTIEREMENT_REALISE: 'Service qui n\'a pas été entièrement réalisé',
  SERVICE_DIFFERENT_DU_PLANIFIE: 'Service rendu différent du service planifié',
};

interface Prevue {
  occurrence: string;
  jour: string;
  debut: string;
  fin: string;
  usager: string | null;
  intervenants: string[];
  lieu: string;
  dureeMinutes: number;
  autorisee: boolean;
}

interface VersionSimulee {
  numero: number;
  statut: Valeur;
  nature: Nature;
  service: Valeur;
  debut: string | null;
  fin: string | null;
  dureeMinutes: number | null;
  lieu: string | null;
  taches: Valeur[];
  motif: Valeur | null;
  precision: string | null;
  auteur: string;
  le: string;
  mecanisme: string;
  provenance: string | null;
  motifDeCorrection: string | null;
  decision: { approuvee: boolean; par: string; le: string; motif: string | null } | null;
  preuve?: Record<string, unknown> | null;
}

interface ServiceSimule {
  identifiant: string;
  occurrence: string;
  versions: VersionSimulee[];
}

const PREVUES: Prevue[] = [
  { occurrence: VISITE, jour: '2026-11-24', debut: '2026-11-24T09:00:00', fin: '2026-11-24T09:45:00',
    usager: 'Boucher, Sophie', intervenants: ['inf.tremblay'], lieu: '1200, rue des Érables, Québec',
    dureeMinutes: 45, autorisee: true },
  { occurrence: RENCONTRE, jour: '2026-11-24', debut: '2026-11-24T13:00:00', fin: '2026-11-24T14:00:00',
    usager: null, intervenants: [], lieu: 'CLSC de Charlesbourg, salle 2', dureeMinutes: 60, autorisee: true },
  { occurrence: VISITE_PASSEE, jour: '2026-11-20', debut: '2026-11-20T10:00:00', fin: '2026-11-20T10:30:00',
    usager: 'Boucher, Sophie', intervenants: ['inf.tremblay'], lieu: '1200, rue des Érables, Québec',
    dureeMinutes: 30, autorisee: false },
];

const refus = (route: Route, statut: number, detail: string) =>
  route.fulfill({ status: statut, contentType: 'application/problem+json', json: { status: statut, detail } });
const corps = (route: Route) => (route.request().postDataJSON() ?? {}) as Record<string, unknown>;
const texte = (valeur: unknown) => (typeof valeur === 'string' && valeur.trim() ? valeur.trim() : null);

export async function simulerLesServicesRendus(page: Page): Promise<void> {
  // La visite passée a été confirmée « non réalisée » par l'intervenante, qui en a proposé la correction :
  // elle attend l'approbation du pilotage.
  const services: ServiceSimule[] = [{
    identifiant: 'e4900000-0000-4000-8000-000000000099', occurrence: VISITE_PASSEE, versions: [
      { numero: 1, statut: { id: STATUTS[2].id, libelle: STATUTS[2].libelle }, nature: 'NON_REALISE',
        service: SERVICES[0], debut: null, fin: null, dureeMinutes: null, lieu: null, taches: [],
        motif: { id: MOTIFS[0].id, libelle: MOTIFS[0].libelle }, precision: null, auteur: 'inf.tremblay',
        le: '2026-11-20T11:00:00', mecanisme: 'PAR_L_INTERVENANT', provenance: null, motifDeCorrection: null,
        decision: null },
      { numero: 2, statut: { id: STATUTS[0].id, libelle: STATUTS[0].libelle }, nature: 'REALISE',
        service: SERVICES[0], debut: '2026-11-20T10:05:00', fin: '2026-11-20T10:35:00', dureeMinutes: 30,
        lieu: '1200, rue des Érables, Québec', taches: [TACHES[0]], motif: null, precision: null,
        auteur: 'inf.tremblay', le: '2026-11-21T08:00:00', mecanisme: 'PAR_L_INTERVENANT', provenance: null,
        motifDeCorrection: 'L’usagère était là : saisie sur la mauvaise visite', decision: null },
    ],
  }];
  let compteur = 0;
  const moi = () => identiteDuScenario()?.identifiant ?? 'inf.tremblay';
  const pilote = () => (identiteDuScenario()?.roles ?? []).includes('ROLE_TS_PILOTAGE');
  const intervenant = () => (identiteDuScenario()?.roles ?? []).includes('ROLE_TS_INTERVENANT');

  const preuves = () => PAGES_AVEC_PREUVES.has(page);
  const assignee = (prevue: Prevue) => intervenant() && prevue.intervenants.includes(moi());
  const mecanismes = (prevue: Prevue) => [
    ...(assignee(prevue) ? ['PAR_L_INTERVENANT'] : []),
    ...(pilote() ? ['SAISIE_ADMINISTRATIVE'] : []),
    ...(preuves() && assignee(prevue) && prevue.usager ? ['SIGNATURE_DE_L_USAGER'] : []),
    ...(preuves() && assignee(prevue) ? ['GEOLOCALISATION'] : []),
    ...(preuves() && pilote() && prevue.usager ? ['APPEL_DE_CONFIRMATION'] : []),
  ];
  const aPreuve = (mode: string) => ['SIGNATURE_DE_L_USAGER', 'GEOLOCALISATION', 'APPEL_DE_CONFIRMATION'].includes(mode);

  /** La preuve que le serveur produirait (ADR-0103), ou son refus. */
  const lireLaPreuve = (mode: string, preuve: Record<string, Record<string, unknown> | undefined>,
                        prevue: Prevue): Record<string, unknown> | [number, string] => {
    if (mode === 'SIGNATURE_DE_L_USAGER') {
      const signee = preuve['signature'];
      if (!signee || !texte(signee['signataire'])) return [422, 'Le nom du signataire est obligatoire.'];
      const trace = texte(signee['trace']);
      if (trace && trace.split(' L ').length - 1 < 5) {
        return [422, 'Le tracé est trop court pour une signature : faites signer de nouveau, ou faites taper le nom.'];
      }
      const qualite = signee['qualite'] === 'REPRESENTANT' ? 'REPRESENTANT' : 'USAGER';
      const enveloppe = texte(signee['enveloppe']);
      const moyen = enveloppe ? 'en personne, sur l\'appareil de l\'intervenant, dans une session de vinasign'
        : trace ? 'tracé manuscrit' : 'nom tapé par le signataire';
      return { position: null, appel: null, signature: { signataire: texte(signee['signataire']), qualite, trace,
        recapitulatif: `Usager : ${prevue.usager}\nSignataire : ${texte(signee['signataire'])} (${qualite === 'USAGER'
          ? 'l\'usager' : 'son représentant'})\nSignature : ${moyen}`,
        empreinte: 'c'.repeat(64), fournisseur: 'vinasign', horodate: true, scelleLe: '2026-11-24T20:00:00Z',
        integre: true, enveloppe } };
    }
    if (mode === 'GEOLOCALISATION') {
      const position = preuve['position'];
      if (!position) return [422, 'Relevez votre position, ou dites pourquoi l\'appareil n\'en a pas.'];
      const indisponible = texte(position['indisponible']);
      return { signature: null, appel: null, position: indisponible
        ? { constat: indisponible, distanceMetres: null, toleranceMetres: 250 }
        : { constat: 'DANS_LA_ZONE', distanceMetres: 100, toleranceMetres: 250 } };
    }
    const appel = preuve['appel'];
    if (!appel || !texte(appel['appeleLe']) || typeof appel['joint'] !== 'boolean' || !texte(appel['issue'])) {
      return [422, 'Dites quand l\'appel a eu lieu, et s\'il a joint quelqu\'un.'];
    }
    if (String(appel['appeleLe']) > '2026-11-24T15:00') {
      return [422, 'Un appel de confirmation a eu lieu avant d\'être consigné.'];
    }
    return { signature: null, position: null, appel: { appeleLe: `${appel['appeleLe']}:00`, joint: appel['joint'],
      interlocuteur: appel['joint'] ? texte(appel['interlocuteur']) : null, issue: texte(appel['issue']) } };
  };
  const enAttente = (service: ServiceSimule) =>
    service.versions.find((version) => version.numero > 1 && version.decision === null) ?? null;
  const enVigueur = (service: ServiceSimule) =>
    [...service.versions].reverse().find((version) => version.numero === 1 || version.decision?.approuvee)!;
  const situation = (service: ServiceSimule, version: VersionSimulee) => {
    if (version === enVigueur(service)) return 'EN_VIGUEUR';
    if (version.numero > 1 && version.decision === null) return 'EN_ATTENTE';
    return version.decision && !version.decision.approuvee ? 'REFUSEE' : 'REMPLACEE';
  };
  const vueDuService = (service: ServiceSimule) => ({
    identifiant: service.identifiant, occurrence: service.occurrence,
    versions: service.versions.map((version) => ({ ...version, situation: situation(service, version) })),
    correctionEnAttente: enAttente(service)?.numero ?? null,
  });
  const ecarts = (prevue: Prevue) => {
    const service = services.find((s) => s.occurrence === prevue.occurrence);
    const natures: string[] = [];
    if (prevue.usager && !prevue.autorisee) natures.push('SANS_AUTORISATION');
    if (!service && prevue.jour < '2026-11-23') natures.push('NON_CONFIRME');
    if (service) {
      const vigueur = enVigueur(service);
      if (vigueur.nature !== 'REALISE') natures.push('NON_ENTIEREMENT_REALISE');
      if (vigueur.service.id !== SERVICES[0].id) natures.push('SERVICE_DIFFERENT_DU_PLANIFIE');
    }
    return natures.map((nature) => ({ nature, libelle: LIBELLES_DES_ECARTS[nature] }));
  };
  const vue = (prevue: Prevue) => {
    const service = services.find((s) => s.occurrence === prevue.occurrence) ?? null;
    const offerts = mecanismes(prevue);
    const attente = service ? enAttente(service) : null;
    return {
      occurrence: prevue.occurrence, jour: prevue.jour, debut: prevue.debut, fin: prevue.fin, usager: prevue.usager,
      equipe: 'Soutien à domicile Est', service: SERVICES[0], lieu: prevue.lieu, dureeMinutes: prevue.dureeMinutes,
      annulee: false, intervenants: prevue.intervenants, mecanismes: offerts,
      signatureSurPlace: PAGES_AVEC_SIGNATURE_SUR_PLACE.has(page) && offerts.includes('SIGNATURE_DE_L_USAGER')
        ? { fournisseur: 'vinasign', origine: ORIGINE_VINASIGN } : null,
      peutProposer: service !== null && offerts.some((mode) => !aPreuve(mode)),
      peutApprouver: attente !== null && attente.auteur !== moi() && pilote(),
      serviceRendu: service ? vueDuService(service) : null, ecarts: ecarts(prevue),
      choix: { statuts: STATUTS, motifs: MOTIFS, taches: TACHES, services: SERVICES, naturesAJustifier: A_JUSTIFIER },
    };
  };

  /** La version saisie, ou le refus que le serveur opposerait. */
  const lireLeConstat = (saisie: Record<string, unknown>, prevue: Prevue, numero: number,
                         motifDeCorrection: string | null): VersionSimulee | [number, string] => {
    const mode = String(saisie['mode'] ?? '');
    if (!mecanismes(prevue).includes(mode)) {
      return [403, 'Ce mécanisme de confirmation ne vous est pas permis sur cette occurrence.'];
    }
    if (numero > 1 && aPreuve(mode)) {
      return [422, 'Une correction se propose par l\'intervenant, la saisie administrative ou le partenaire.'];
    }
    if (mode === 'SAISIE_ADMINISTRATIVE' && !texte(saisie['provenance'])) {
      return [422, 'Une saisie a posteriori cite sa provenance : feuille de route, appel de l\'intervenant…'];
    }
    const statut = STATUTS.find((s) => s.id === saisie['statut']);
    if (!statut) return [422, 'Dites ce qu\'il est advenu du service : choisissez son statut.'];
    const motif = MOTIFS.find((m) => m.id === saisie['motif']) ?? null;
    if (A_JUSTIFIER.includes(statut.nature) && !motif) {
      return [422, 'Ce service n\'a pas été entièrement réalisé : choisissez le motif qui le justifie.'];
    }
    if (motif?.precisionExigee && !texte(saisie['precision'])) {
      return [422, 'Ce motif demande une précision : expliquez ce qui s\'est passé.'];
    }
    const rendu = statut.nature === 'REALISE' || statut.nature === 'PARTIELLEMENT_REALISE';
    if (rendu && (!saisie['debut'] || !saisie['fin'])) {
      return [422, 'Un service rendu dit quand il a commencé et quand il a fini.'];
    }
    const preuve = aPreuve(mode)
      ? lireLaPreuve(mode, (saisie['preuve'] ?? {}) as Record<string, Record<string, unknown> | undefined>, prevue)
      : null;
    if (Array.isArray(preuve)) return preuve;
    const debut = rendu ? String(saisie['debut']) : null;
    const fin = rendu ? String(saisie['fin']) : null;
    const minutes = debut && fin ? (Date.parse(fin) - Date.parse(debut)) / 60000 : null;
    return {
      numero, statut: { id: statut.id, libelle: statut.libelle }, nature: statut.nature,
      service: SERVICES.find((s) => s.id === saisie['service']) ?? SERVICES[0], debut, fin,
      dureeMinutes: rendu ? Number(saisie['dureeMinutes'] ?? minutes) : null,
      lieu: rendu ? texte(saisie['lieu']) ?? prevue.lieu : null,
      taches: rendu ? TACHES.filter((t) => ((saisie['taches'] ?? []) as string[]).includes(t.id)) : [],
      motif: motif ? { id: motif.id, libelle: motif.libelle } : null, precision: motif ? texte(saisie['precision']) : null,
      auteur: moi(), le: '2026-11-24T15:00:00', mecanisme: mode,
      provenance: mode === 'SAISIE_ADMINISTRATIVE' ? texte(saisie['provenance']) : null, motifDeCorrection,
      decision: null, preuve,
    };
  };

  const appelsRelies = new Set<string>();
  const consultationsReliees = new Set<string>();
  await page.route('**/api/services-rendus/**', async (route) => {
    const requete = route.request();
    const url = new URL(requete.url());
    const chemin = decodeURIComponent(url.pathname.replace(/^.*\/api\/services-rendus/, ''));
    const methode = requete.method();

    // Critère 5.8 (ADR-0074) : un appel vidéo tenu avec l'usager le jour de l'occurrence, à relier.
    const appelsDeLOccurrence = /^\/occurrences\/([^/]+)\/appels$/.exec(chemin);
    if (appelsDeLOccurrence) {
      const appel = { appel: 'a5800000-0000-4000-8000-000000000001', ouvertA: '2026-11-24T09:02',
        debut: '2026-11-24T09:03', fin: '2026-11-24T09:41', minutes: 38, avecVideo: true };
      if (methode === 'POST') appelsRelies.add(appelsDeLOccurrence[1]);
      const relie = appelsRelies.has(appelsDeLOccurrence[1]);
      return route.fulfill({ json: { occurrence: appelsDeLOccurrence[1], relies: relie ? [appel] : [],
        candidats: relie ? [] : [appel] } });
    }

    // Critère 5.8 (ADR-0076) : une consultation close, consignée le jour de l'occurrence, à relier.
    const consultationsDeLOccurrence = /^\/occurrences\/([^/]+)\/consultations$/.exec(chemin);
    if (consultationsDeLOccurrence) {
      const consultation = { consultation: 'c5800000-0000-4000-8000-000000000001', realiseeA: '2026-11-24T09:45',
        motif: 'Suivi de plaie', auteur: 'inf.tremblay' };
      if (methode === 'POST') consultationsReliees.add(consultationsDeLOccurrence[1]);
      const reliee = consultationsReliees.has(consultationsDeLOccurrence[1]);
      return route.fulfill({ json: { occurrence: consultationsDeLOccurrence[1], reliees: reliee ? [consultation] : [],
        candidates: reliee ? [] : [consultation] } });
    }

    const occurrence = /^\/occurrences\/([^/]+)$/.exec(chemin);
    if (occurrence) {
      const prevue = PREVUES.find((p) => p.occurrence === occurrence[1]);
      if (!prevue) return refus(route, 404, `Occurrence introuvable : ${occurrence[1]}`);
      if (methode === 'GET') return route.fulfill({ json: vue(prevue) });
      if (services.some((s) => s.occurrence === prevue.occurrence)) {
        return refus(route, 422, 'Ce service est déjà confirmé : proposez plutôt une correction.');
      }
      const lue = lireLeConstat(corps(route), prevue, 1, null);
      if (Array.isArray(lue)) return refus(route, lue[0], lue[1]);
      services.push({ identifiant: `e4900000-0000-4000-8000-${String(++compteur).padStart(12, '0')}`,
        occurrence: prevue.occurrence, versions: [lue] });
      return route.fulfill({ status: 201, json: vue(prevue) });
    }

    const correction = /^\/([^/]+)\/corrections(?:\/(\d+)\/decision)?$/.exec(chemin);
    if (correction && methode === 'POST') {
      const service = services.find((s) => s.identifiant === correction[1]);
      if (!service) return refus(route, 404, `Service rendu introuvable : ${correction[1]}`);
      const prevue = PREVUES.find((p) => p.occurrence === service.occurrence)!;
      const saisie = corps(route);
      if (!correction[2]) {
        if (enAttente(service)) return refus(route, 422, 'Une correction attend déjà son approbation : faites-la trancher d\'abord.');
        const motif = texte(saisie['motif']);
        if (!motif) return refus(route, 422, 'Une correction dit pourquoi elle corrige : le motif est obligatoire.');
        const lue = lireLeConstat((saisie['constat'] ?? {}) as Record<string, unknown>, prevue,
          service.versions.length + 1, motif);
        if (Array.isArray(lue)) return refus(route, lue[0], lue[1]);
        service.versions.push(lue);
        return route.fulfill({ status: 201, json: vue(prevue) });
      }
      if (!pilote()) return refus(route, 403, 'Permission requise absente : services-rendus.corrections.approuver');
      const attendue = enAttente(service);
      if (!attendue || attendue.numero !== Number(correction[2])) {
        return refus(route, 422, `La version ${correction[2]} n'attend aucune approbation.`);
      }
      if (attendue.auteur === moi()) {
        return refus(route, 422, 'On n\'approuve pas sa propre correction : une autre personne en décide.');
      }
      const approuver = saisie['approuver'] === true;
      const motif = texte(saisie['motif']);
      if (!approuver && !motif) return refus(route, 422, 'Un refus dit pourquoi : le motif est obligatoire.');
      attendue.decision = { approuvee: approuver, par: moi(), le: '2026-11-24T16:00:00', motif };
      return route.fulfill({ json: vue(prevue) });
    }

    if (chemin === '/corrections' && methode === 'GET') {
      if (!pilote()) return refus(route, 403, 'Permission requise absente : services-rendus.corrections.approuver');
      return route.fulfill({ json: services.filter((s) => enAttente(s)).map((service) => {
        const prevue = PREVUES.find((p) => p.occurrence === service.occurrence)!;
        const proposee = enAttente(service)!;
        return { serviceRendu: service.identifiant, occurrence: service.occurrence, jour: prevue.jour,
          usager: prevue.usager, equipe: 'Soutien à domicile Est',
          enVigueur: { ...enVigueur(service), situation: 'EN_VIGUEUR' },
          proposee: { ...proposee, situation: 'EN_ATTENTE' }, peutDecider: proposee.auteur !== moi() };
      }) });
    }

    if (chemin === '/ecarts' && methode === 'GET') {
      if (!pilote()) return refus(route, 403, 'Permission requise absente : services-rendus.ecarts.consulter');
      const au = url.searchParams.get('au') ?? '2026-11-24';
      const du = url.searchParams.get('du') ?? '2026-11-18';
      const equipe = url.searchParams.get('equipe');
      if (du > au) return refus(route, 422, 'La période va du premier au dernier jour, 31 jours au plus.');
      if (equipe && equipe !== EQUIPE_DE_PLANIFICATION) return refus(route, 404, `Équipe introuvable : ${equipe}`);
      const visees = PREVUES.filter((p) => p.jour >= du && p.jour <= au);
      return route.fulfill({ json: {
        du, au, equipe, equipes: [{ id: EQUIPE_DE_PLANIFICATION, libelle: 'Soutien à domicile Est' }],
        occurrencesRapprochees: visees.length,
        lignes: visees.map((prevue) => {
          const service = services.find((s) => s.occurrence === prevue.occurrence);
          return { occurrence: prevue.occurrence, jour: prevue.jour, debut: prevue.debut, usager: prevue.usager,
            equipe: 'Soutien à domicile Est', service: SERVICES[0], intervenants: prevue.intervenants,
            statut: service ? enVigueur(service).statut.libelle : null, ecarts: ecarts(prevue),
            // Critère 7.4 (ADR-0071) : la ligne de facture d'un prestataire qui facture l'occurrence.
            facturees: [{ facture: 'F-2026-11', prestataire: 'EÉSAD de la Côte', rang: 1,
              ecarts: ['Quantité facturée au-delà de la quantité réalisée'] }] };
        }).filter((ligne) => ligne.ecarts.length > 0),
        factureesSansOccurrence: visees.length === 0 ? [] : [{ facture: 'F-2026-11', prestataire: 'EÉSAD de la Côte',
          rang: 2, jour: visees[0].jour, usager: visees[0].usager ?? 'Usager', service: 'Soins infirmiers',
          ecarts: ['Aucun service réalisé pour cet usager, ce service et ce jour'] }],
      } });
    }
    return refus(route, 404, 'Adresse des services rendus inconnue de la doublure.');
  });
}
