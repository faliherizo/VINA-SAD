import { Page, Route } from '@playwright/test';

import referentiels from '../exigences/donnees/referentiels.json' with { type: 'json' };

/**
 * Doublure des demandes de services (lot C1, critères 2.1 à 2.5, ADR-0029) : file et compteurs,
 * réception, gestes du cycle de vie par défaut, assignation, priorité, échéance, complétude, première
 * intervention, orientations et listes d'attente — avec un état propre à la page, que les écritures
 * modifient et que les lectures relisent, comme le serveur.
 *
 * <p>Reprend les règles du serveur qui se voient à l'écran : motif exigé pour suspendre, refuser,
 * fermer, annuler, rouvrir, réassigner et changer une priorité; historique en ajout seul; orientation
 * répondue une fois; liste rangée par rang de priorité puis par ancienneté.
 */

export const DEMANDE_URGENTE = 'd0000001-0000-4000-8000-000000000001';
export const DEMANDE_SUIVIE = 'd0000001-0000-4000-8000-000000000002';
export const SOINS_INFIRMIERS = '0000000c-0000-4000-8000-000000000001';

/** Les équipes que la doublure générale sert, et une seconde, active, vers qui orienter. */
export const EQUIPES_DES_DEMANDES = [
  { identifiant: 'e1', codePointDeService: 'PS-CHARLESBOURG', libelle: 'Équipe de télésuivi A', membres: ['inf.tremblay', 'dr.gagnon'], active: true },
  { identifiant: 'e3', codePointDeService: 'PS-CHARLESBOURG', libelle: 'Soutien à domicile Est', membres: ['pilote.clinique'], active: true },
];

type Valeur = { id: string; code: string; libelleFrancais: string; active: boolean; attributs: Record<string, string> };
const valeurs = referentiels.valeurs as unknown as Record<string, Valeur[]>;

function choix(type: string, code: string) {
  const valeur = valeurs[type].find((v) => v.code === code) as Valeur;
  return { id: valeur.id, code: valeur.code, libelle: valeur.libelleFrancais, active: valeur.active };
}

function parId(type: string, id: unknown) {
  const valeur = valeurs[type].find((v) => v.id === id);
  return valeur ? choix(type, valeur.code) : null;
}

const rang = (priorite: { id: string }) =>
  Number(valeurs['priorite-de-demande'].find((v) => v.id === priorite.id)?.attributs['rang'] ?? 99);
const estUrgente = (priorite: { id: string }) =>
  valeurs['priorite-de-demande'].find((v) => v.id === priorite.id)?.attributs['urgente'] === 'true';

const ETATS: Record<string, { libelle: string; nature: string }> = {
  RECUE: { libelle: 'Reçue', nature: 'NOUVELLE' },
  EN_TRAITEMENT: { libelle: 'Prise en charge', nature: 'EN_COURS' },
  SUSPENDUE: { libelle: 'Suspendue', nature: 'EN_ATTENTE' },
  FERMEE: { libelle: 'Fermée', nature: 'FERMEE' },
  REFUSEE: { libelle: 'Refusée', nature: 'REFUSEE' },
  ANNULEE: { libelle: 'Annulée', nature: 'ANNULEE' },
};

/** Le cycle par défaut (CycleDeVieDesDemandes) : départ, code, libellé, arrivée, motif exigé. */
const TRANSITIONS: readonly [string, string, string, string, boolean][] = [
  ['RECUE', 'PRENDRE_EN_CHARGE', 'Prendre en charge', 'EN_TRAITEMENT', false],
  ['RECUE', 'SUSPENDRE', 'Suspendre', 'SUSPENDUE', true],
  ['EN_TRAITEMENT', 'SUSPENDRE', 'Suspendre', 'SUSPENDUE', true],
  ['SUSPENDUE', 'REPRENDRE', 'Reprendre', 'EN_TRAITEMENT', false],
  ['RECUE', 'REFUSER', 'Refuser', 'REFUSEE', true],
  ['SUSPENDUE', 'REFUSER', 'Refuser', 'REFUSEE', true],
  ['EN_TRAITEMENT', 'FERMER', 'Fermer', 'FERMEE', true],
  ['SUSPENDUE', 'FERMER', 'Fermer', 'FERMEE', true],
  ['FERMEE', 'ROUVRIR', 'Rouvrir', 'EN_TRAITEMENT', true],
  ['REFUSEE', 'ROUVRIR', 'Rouvrir', 'RECUE', true],
  ['RECUE', 'ANNULER', 'Annuler (saisie en double ou par erreur)', 'ANNULEE', true],
];

const CLOSES = new Set(['FERMEE', 'REFUSEE', 'ANNULEE']);
const MAINTENANT = new Date();
const ilYA = (heures: number) => new Date(MAINTENANT.getTime() - heures * 3_600_000).toISOString();

type Etat = {
  identifiant: string;
  usager: string;
  nomUsager: string;
  service: ReturnType<typeof choix>;
  programme: ReturnType<typeof choix> | null;
  territoire: string | null;
  provenance: ReturnType<typeof choix>;
  priorite: ReturnType<typeof choix>;
  objet: string;
  elementsManquants: string | null;
  recueA: string;
  echeance: string | null;
  equipe: string;
  intervenant: string | null;
  etat: string;
  premiereInterventionA: string | null;
  historique: Record<string, unknown>[];
};

function libelleEquipe(identifiant: string): string {
  return EQUIPES_DES_DEMANDES.find((e) => e.identifiant === identifiant)?.libelle ?? 'Équipe retirée';
}

function evenement(demande: Etat, nature: string, autres: Record<string, unknown> = {}) {
  const maintenant = new Date().toISOString();
  return {
    nature,
    etat: demande.etat,
    libelleEtat: ETATS[demande.etat].libelle,
    transition: null,
    libelleTransition: null,
    avant: null,
    apres: null,
    motif: null,
    auteur: 'inf.tremblay',
    survenueA: maintenant,
    consigneA: maintenant,
    ...autres,
  };
}

function premierParNature(demande: Etat, filtre: (e: Record<string, unknown>) => boolean): string | null {
  return (demande.historique.filter(filtre).map((e) => e['survenueA'] as string).sort()[0]) ?? null;
}

function vue(demande: Etat) {
  return {
    identifiant: demande.identifiant,
    usager: demande.usager,
    nomUsager: demande.nomUsager,
    service: demande.service,
    programme: demande.programme,
    territoire: demande.territoire,
    provenance: demande.provenance,
    priorite: demande.priorite,
    urgente: estUrgente(demande.priorite),
    objet: demande.objet,
    elementsManquants: demande.elementsManquants,
    recueA: demande.recueA,
    echeance: demande.echeance,
    echue: !CLOSES.has(demande.etat) && !!demande.echeance && new Date(demande.echeance) < new Date(),
    equipe: { identifiant: demande.equipe, libelle: libelleEquipe(demande.equipe) },
    intervenant: demande.intervenant,
    etat: demande.etat,
    libelleEtat: ETATS[demande.etat].libelle,
    nature: ETATS[demande.etat].nature,
    transitions: TRANSITIONS.filter(([de]) => de === demande.etat).map(([, code, libelle, , motifExige]) => ({ code, libelle, motifExige })),
    premiereInterventionA: demande.premiereInterventionA,
  };
}

function minutes(depuis: string, jalon: string | null): number | null {
  return jalon ? Math.round((new Date(jalon).getTime() - new Date(depuis).getTime()) / 60_000) : null;
}

function detail(demande: Etat) {
  const assignation = premierParNature(demande, (e) => e['nature'] === 'ASSIGNATION' && e['apres'] !== null);
  const intervention = premierParNature(demande, (e) => e['nature'] === 'PREMIERE_INTERVENTION');
  const prise = premierParNature(demande, (e) => e['nature'] === 'TRANSITION' && e['etat'] === 'EN_TRAITEMENT');
  return {
    demande: vue(demande),
    jalons: {
      reception: demande.recueA,
      assignation,
      premiereIntervention: intervention,
      priseEnCharge: prise,
      minutesAvantAssignation: minutes(demande.recueA, assignation),
      minutesAvantPremiereIntervention: minutes(demande.recueA, intervention),
      minutesAvantPriseEnCharge: minutes(demande.recueA, prise),
    },
    historique: demande.historique,
    // Les plans d'intervention qui découlent de la demande (ADR-0124), comme les nomme la doublure des plans.
    plans: demande.identifiant === DEMANDE_URGENTE ? [{ identifiant: '00000079-0000-4000-8000-000000000001',
      usager: demande.usager, type: 'Plan thérapeutique infirmier (PTI)', titre: 'PTI — soins de plaie' }] : [],
  };
}

function releve(demande: Etat, categorie: string): boolean {
  if (CLOSES.has(demande.etat)) return false;
  const v = vue(demande);
  switch (categorie) {
    case 'NOUVELLES': return v.nature === 'NOUVELLE';
    case 'URGENTES': return v.urgente;
    case 'INCOMPLETES': return demande.elementsManquants !== null;
    case 'ASSIGNEES': return demande.intervenant !== null;
    case 'EN_ATTENTE': return v.nature === 'EN_ATTENTE';
    case 'ECHUES': return v.echue;
    default: return true;
  }
}

const refus = (route: Route, detailDuRefus: string) => route.fulfill({ status: 422, json: { detail: detailDuRefus } });

/**
 * Les territoires que la doublure du socle organisationnel déclare (`ORGANISATION_SIMULEE`, api-simulee.ts) : le
 * filtre de la file n'en accepte pas d'autre, comme le serveur (US-574, Q-E02-1).
 */
const TERRITOIRES_CONNUS = ['CN-EST', 'CN-OUEST'];

export async function simulerLesDemandes(page: Page): Promise<void> {
  const demandes: Etat[] = [
    {
      identifiant: DEMANDE_URGENTE,
      usager: '9629ae7d-c43e-47d5-bb40-74b3af9d01a8',
      nomUsager: 'Boucher, Sophie',
      service: choix('service-offert', 'SOINS_INFIRMIERS'),
      programme: choix('programme', 'SAPA'),
      territoire: 'CN-EST',
      provenance: choix('provenance-de-demande', 'CENTRE_HOSPITALIER'),
      priorite: choix('priorite-de-demande', 'URGENTE'),
      objet: 'Soins de plaie après chirurgie de la hanche, congé prévu demain.',
      elementsManquants: 'Ordonnance de soins de plaie',
      recueA: ilYA(30),
      echeance: ilYA(2),
      equipe: 'e1',
      intervenant: null,
      etat: 'RECUE',
      premiereInterventionA: null,
      historique: [],
    },
    {
      identifiant: DEMANDE_SUIVIE,
      usager: '0e8633a8-e99a-453c-bb22-c04341345641',
      nomUsager: 'Gagnon, Robert',
      service: choix('service-offert', 'SOINS_INFIRMIERS'),
      programme: null,
      territoire: null,
      provenance: choix('provenance-de-demande', 'USAGER_OU_PROCHE'),
      priorite: choix('priorite-de-demande', 'REGULIERE'),
      objet: 'Aide au bain deux fois par semaine.',
      elementsManquants: null,
      recueA: ilYA(240),
      echeance: null,
      equipe: 'e1',
      intervenant: 'inf.tremblay',
      etat: 'EN_TRAITEMENT',
      premiereInterventionA: ilYA(200),
      historique: [],
    },
  ];
  for (const demande of demandes) {
    demande.historique.push(evenement(demande, 'RECEPTION', { etat: 'RECUE', libelleEtat: 'Reçue', auteur: 'agent.inscription', survenueA: demande.recueA }));
  }
  const suivie = demandes[1];
  suivie.historique.push(
    evenement(suivie, 'ASSIGNATION', { etat: 'RECUE', libelleEtat: 'Reçue', apres: 'inf.tremblay', survenueA: ilYA(230) }),
    evenement(suivie, 'TRANSITION', { transition: 'PRENDRE_EN_CHARGE', libelleTransition: 'Prendre en charge', survenueA: ilYA(220) }),
    evenement(suivie, 'PREMIERE_INTERVENTION', { apres: suivie.premiereInterventionA, survenueA: suivie.premiereInterventionA }),
  );

  const orientations: Record<string, unknown>[] = [];
  const inscriptions: Record<string, unknown>[] = [
    {
      identifiant: 'i0000001-0000-4000-8000-000000000001',
      demande: DEMANDE_SUIVIE,
      usager: suivie.usager,
      nomUsager: suivie.nomUsager,
      service: suivie.service,
      priorite: suivie.priorite,
      urgente: false,
      equipe: { identifiant: 'e1', libelle: libelleEquipe('e1') },
      inscriteA: ilYA(24 * 12),
      inscritePar: 'pilote.clinique',
      joursDAttente: 12,
      active: true,
      sortiePar: null,
      sortieA: null,
      motifDeSortie: null,
      historique: [{ avant: null, apres: suivie.priorite, auteur: 'pilote.clinique', survenuA: ilYA(24 * 12), motif: null }],
    },
  ];

  const corps = (route: Route) => (route.request().postDataJSON() ?? {}) as Record<string, unknown>;
  const vueOrientation = (o: Record<string, unknown>) => ({
    ...o,
    // Le partenaire seul accepte ou refuse, depuis son portail (ADR-0047).
    peutRepondre: o['statut'] === 'PROPOSEE' && o['typeDeDestinataire'] !== 'PARTENAIRE',
    peutRetirer: o['statut'] === 'PROPOSEE',
  });
  const vueInscription = (i: Record<string, unknown>) => {
    const { historique: _historique, ...reste } = i;
    return { ...reste, urgente: estUrgente(i['priorite'] as { id: string }) };
  };

  await page.route('**/api/demandes**', async (route) => {
    const url = new URL(route.request().url());
    const morceaux = url.pathname.split('/').slice(3).map(decodeURIComponent);
    const methode = route.request().method();
    const [tete, deuxieme, troisieme] = morceaux;

    if (tete === undefined || tete === '') {
      if (methode === 'POST') {
        const saisie = corps(route);
        if (!saisie['usager'] || !saisie['service'] || !saisie['priorite'] || !saisie['equipe'] || !saisie['objet']) {
          await refus(route, 'Une demande nomme l’usager, le service, la provenance, la priorité, l’équipe et son objet.');
          return;
        }
        const nouvelle: Etat = {
          identifiant: `d0000001-0000-4000-8000-${String(demandes.length + 1).padStart(12, '0')}`,
          usager: saisie['usager'] as string,
          nomUsager: 'Boucher, Sophie',
          service: parId('service-offert', saisie['service']) ?? choix('service-offert', 'SOINS_INFIRMIERS'),
          programme: parId('programme', saisie['programme']),
          territoire: (saisie['territoire'] as string | null) ?? null,
          provenance: parId('provenance-de-demande', saisie['provenance']) ?? choix('provenance-de-demande', 'AUTRE'),
          priorite: parId('priorite-de-demande', saisie['priorite']) ?? choix('priorite-de-demande', 'REGULIERE'),
          objet: saisie['objet'] as string,
          elementsManquants: (saisie['elementsManquants'] as string | null) ?? null,
          recueA: (saisie['recueA'] as string | null) ?? new Date().toISOString(),
          echeance: (saisie['echeance'] as string | null) ?? null,
          equipe: saisie['equipe'] as string,
          intervenant: null,
          etat: 'RECUE',
          premiereInterventionA: null,
          historique: [],
        };
        nouvelle.historique.push(evenement(nouvelle, 'RECEPTION', { survenueA: nouvelle.recueA }));
        demandes.push(nouvelle);
        await route.fulfill({ status: 201, json: vue(nouvelle) });
        return;
      }
      const categorie = url.searchParams.get('categorie') ?? 'OUVERTES';
      const service = url.searchParams.get('service');
      const territoire = url.searchParams.get('territoire')?.trim().toUpperCase() ?? '';
      if (territoire && !TERRITOIRES_CONNUS.includes(territoire)) {
        await refus(route, `Territoire inconnu de l'établissement : « ${territoire} »; choisissez un territoire de la liste.`);
        return;
      }
      const retenues = demandes
        .filter((d) => releve(d, categorie))
        .filter((d) => !service || d.service.id === service)
        .filter((d) => !territoire || d.territoire === territoire)
        .sort((a, b) => rang(a.priorite) - rang(b.priorite) || a.recueA.localeCompare(b.recueA));
      await route.fulfill({ json: { elements: retenues.map(vue), numeroPage: 0, taillePage: 25, total: retenues.length } });
      return;
    }

    if (tete === 'compteurs') {
      const compteurs = Object.fromEntries(['OUVERTES', 'NOUVELLES', 'URGENTES', 'INCOMPLETES', 'ASSIGNEES', 'EN_ATTENTE', 'ECHUES']
        .map((c) => [c, demandes.filter((d) => releve(d, c)).length]));
      await route.fulfill({ json: compteurs });
      return;
    }

    if (tete === 'orientations') {
      await traiterLesOrientations(route, deuxieme, troisieme);
      return;
    }

    if (tete === 'listes-d-attente') {
      await traiterLesListes(route, deuxieme, troisieme);
      return;
    }

    const demande = demandes.find((d) => d.identifiant === tete);
    if (!demande) {
      await route.fulfill({ status: 404, json: { detail: `Demande introuvable : ${tete}` } });
      return;
    }
    if (deuxieme === undefined) {
      await route.fulfill({ json: detail(demande) });
      return;
    }
    if (deuxieme === 'orientations' && methode === 'GET') {
      await route.fulfill({ json: orientations.filter((o) => o['demande'] === demande.identifiant).map(vueOrientation) });
      return;
    }
    await traiterUnGeste(route, demande, deuxieme);
  });

  async function traiterUnGeste(route: Route, demande: Etat, geste: string): Promise<void> {
    const saisie = corps(route);
    const motif = (saisie['motif'] as string | null) ?? null;
    switch (geste) {
      case 'transitions': {
        const transition = TRANSITIONS.find(([de, code]) => de === demande.etat && code === saisie['transition']);
        if (!transition) {
          await refus(route, `« ${saisie['transition']} » n'est pas possible depuis « ${ETATS[demande.etat].libelle} ».`);
          return;
        }
        if (transition[4] && !motif) {
          await refus(route, `« ${transition[2]} » exige un motif : sans lui, l'équipe ne saura pas pourquoi.`);
          return;
        }
        demande.etat = transition[3];
        demande.historique.push(evenement(demande, 'TRANSITION', { transition: transition[1], libelleTransition: transition[2], motif }));
        break;
      }
      case 'assignation': {
        if (demande.intervenant && !motif) {
          await refus(route, 'La réassignation exige un motif.');
          return;
        }
        const avant = demande.intervenant;
        demande.intervenant = (saisie['intervenant'] as string | null) ?? null;
        demande.historique.push(evenement(demande, 'ASSIGNATION', { avant, apres: demande.intervenant, motif }));
        break;
      }
      case 'priorite': {
        if (!motif) {
          await refus(route, 'Le changement de priorité exige un motif.');
          return;
        }
        const avant = demande.priorite.libelle;
        demande.priorite = parId('priorite-de-demande', saisie['priorite']) ?? demande.priorite;
        demande.historique.push(evenement(demande, 'PRIORISATION', { avant, apres: demande.priorite.libelle, motif }));
        break;
      }
      case 'echeance': {
        if (!motif) {
          await refus(route, 'Le report d’une échéance exige un motif.');
          return;
        }
        demande.historique.push(evenement(demande, 'ECHEANCE', { avant: demande.echeance, apres: saisie['echeance'] ?? null, motif }));
        demande.echeance = (saisie['echeance'] as string | null) ?? null;
        break;
      }
      case 'completude':
        demande.historique.push(evenement(demande, 'COMPLETUDE', { avant: demande.elementsManquants, apres: saisie['elementsManquants'] ?? null }));
        demande.elementsManquants = (saisie['elementsManquants'] as string | null) ?? null;
        break;
      case 'premiere-intervention':
        demande.premiereInterventionA = saisie['le'] as string;
        demande.historique.push(evenement(demande, 'PREMIERE_INTERVENTION', { apres: saisie['le'], survenueA: saisie['le'] }));
        break;
      case 'orientations': {
        const proposee = {
          identifiant: `o0000001-0000-4000-8000-${String(orientations.length + 1).padStart(12, '0')}`,
          demande: demande.identifiant,
          nomUsager: demande.nomUsager,
          emettrice: { identifiant: demande.equipe, libelle: libelleEquipe(demande.equipe) },
          // ADR-0047 : vers un partenaire du répertoire, nommé par la doublure des partenaires.
          typeDeDestinataire: saisie['partenaire'] ? 'PARTENAIRE' : 'EQUIPE',
          destinataire: saisie['partenaire'] ? null
            : { identifiant: saisie['equipe'], libelle: libelleEquipe(saisie['equipe'] as string) },
          partenaire: saisie['partenaire'] ? { identifiant: saisie['partenaire'], nom: 'EÉSAD de la Côte' } : null,
          motif: motif ?? '',
          statut: 'PROPOSEE',
          libelleStatut: 'Proposée',
          proposeePar: 'inf.tremblay',
          proposeeA: new Date().toISOString(),
          reponduePar: null,
          reponduA: null,
          motifDeReponse: null,
          commentaires: [] as Record<string, unknown>[],
        };
        orientations.push(proposee);
        await route.fulfill({ status: 201, json: vueOrientation(proposee) });
        return;
      }
      default: {
        if (inscriptions.some((i) => i['demande'] === demande.identifiant && i['active'])) {
          await refus(route, 'Cette demande est déjà inscrite sur la liste d’attente de son service.');
          return;
        }
        const inscrite = {
          identifiant: `i0000001-0000-4000-8000-${String(inscriptions.length + 1).padStart(12, '0')}`,
          demande: demande.identifiant,
          usager: demande.usager,
          nomUsager: demande.nomUsager,
          service: demande.service,
          priorite: demande.priorite,
          equipe: { identifiant: demande.equipe, libelle: libelleEquipe(demande.equipe) },
          inscriteA: new Date().toISOString(),
          inscritePar: 'inf.tremblay',
          joursDAttente: 0,
          active: true,
          sortiePar: null,
          sortieA: null,
          motifDeSortie: null,
          historique: [{ avant: null, apres: demande.priorite, auteur: 'inf.tremblay', survenuA: new Date().toISOString(), motif: null }],
        };
        inscriptions.push(inscrite);
        await route.fulfill({ status: 201, json: vueInscription(inscrite) });
        return;
      }
    }
    await route.fulfill({ json: vue(demande) });
  }

  async function traiterLesOrientations(route: Route, identifiant: string, geste: string): Promise<void> {
    if (identifiant === 'a-repondre') {
      await route.fulfill({ json: orientations.filter((o) => o['statut'] === 'PROPOSEE').map(vueOrientation) });
      return;
    }
    const orientation = orientations.find((o) => o['identifiant'] === identifiant);
    if (!orientation) {
      await route.fulfill({ status: 404, json: { detail: 'Orientation introuvable.' } });
      return;
    }
    const saisie = corps(route);
    if (geste === 'commentaires') {
      (orientation['commentaires'] as Record<string, unknown>[]).push({ auteur: 'inf.tremblay', ecritA: new Date().toISOString(), texte: saisie['texte'] });
      await route.fulfill({ json: vueOrientation(orientation) });
      return;
    }
    if (orientation['statut'] !== 'PROPOSEE') {
      await refus(route, `Cette orientation a déjà reçu sa réponse : « ${orientation['libelleStatut']} ».`);
      return;
    }
    const statut = saisie['statut'] as string;
    if (statut !== 'ACCEPTEE' && !saisie['motif']) {
      await refus(route, 'Un refus ou un retrait d’orientation exige un motif.');
      return;
    }
    Object.assign(orientation, {
      statut,
      libelleStatut: { ACCEPTEE: 'Acceptée', REFUSEE: 'Refusée', RETIREE: 'Retirée' }[statut],
      reponduePar: 'inf.tremblay',
      reponduA: new Date().toISOString(),
      motifDeReponse: saisie['motif'] ?? null,
    });
    const demande = demandes.find((d) => d.identifiant === orientation['demande']) as Etat;
    if (statut === 'ACCEPTEE') {
      const avant = libelleEquipe(demande.equipe);
      demande.equipe = (orientation['destinataire'] as { identifiant: string }).identifiant;
      demande.intervenant = null;
      demande.historique.push(evenement(demande, 'ORIENTATION', { avant, apres: libelleEquipe(demande.equipe), motif: orientation['motif'] }));
    }
    await route.fulfill({ json: vueOrientation(orientation) });
  }

  async function traiterLesListes(route: Route, identifiant: string | undefined, geste: string | undefined): Promise<void> {
    if (identifiant === undefined) {
      const service = new URL(route.request().url()).searchParams.get('service');
      const actives = inscriptions
        .filter((i) => i['active'] && (i['service'] as { id: string }).id === service)
        .sort((a, b) => rang(a['priorite'] as { id: string }) - rang(b['priorite'] as { id: string })
          || (a['inscriteA'] as string).localeCompare(b['inscriteA'] as string));
      await route.fulfill({ json: { elements: actives.map(vueInscription), numeroPage: 0, taillePage: 25, total: actives.length } });
      return;
    }
    const inscription = inscriptions.find((i) => i['identifiant'] === identifiant);
    if (!inscription) {
      await route.fulfill({ status: 404, json: { detail: 'Inscription introuvable.' } });
      return;
    }
    const historique = inscription['historique'] as Record<string, unknown>[];
    if (geste === 'historique') {
      await route.fulfill({ json: historique });
      return;
    }
    const saisie = corps(route);
    if (!saisie['motif']) {
      await refus(route, geste === 'sortie'
        ? 'La sortie d’une liste d’attente dit qui l’a décidée, quand et pourquoi.'
        : 'Un changement de priorité en liste d’attente exige un motif.');
      return;
    }
    if (geste === 'sortie') {
      Object.assign(inscription, { active: false, sortiePar: 'inf.tremblay', sortieA: new Date().toISOString(), motifDeSortie: saisie['motif'] });
    } else {
      const apres = parId('priorite-de-demande', saisie['priorite']);
      historique.push({ avant: inscription['priorite'], apres, auteur: 'inf.tremblay', survenuA: new Date().toISOString(), motif: saisie['motif'] });
      inscription['priorite'] = apres;
    }
    await route.fulfill({ json: vueInscription(inscription) });
  }
}

/** Remplace la liste des équipes par celle des demandes, qui en compte une seconde vers qui orienter. */
export async function simulerLesEquipesDesDemandes(page: Page): Promise<void> {
  await page.route('**/api/organisation/equipes**', async (route) => {
    await route.fulfill({ json: EQUIPES_DES_DEMANDES });
  });
}
