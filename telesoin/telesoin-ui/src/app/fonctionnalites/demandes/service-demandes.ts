import { HttpClient, HttpContext, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { SANS_ANNONCE } from '../../noyau/sans-annonce';
import { Page } from '../../partage/modeles-pagination';
import { LIGNES_PAR_PAGE } from '../../partage/pagination-locale';
import { Choix, Equipe, Territoire } from '../organisation/service-organisation';
import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SERVICE_DEMANDES } from './libelles-service-demandes';

/** Référentiels des demandes (ADR-0029), administrés à l'écran Référentiels. */
export const PRIORITE = 'priorite-de-demande';
export const PROVENANCE = 'provenance-de-demande';

/** Les vues de la file (critère 2.1), dans l'ordre où l'écran les propose. */
export const CATEGORIES = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_DEMANDES> = livre(LIBELLES_SERVICE_DEMANDES)) => ([
  { code: 'OUVERTES', get libelle() { return traduire('ecran.service-demandes.toutes'); } },
  { code: 'NOUVELLES', get libelle() { return traduire('ecran.service-demandes.nouvelles'); } },
  { code: 'URGENTES', get libelle() { return traduire('ecran.service-demandes.urgentes'); } },
  { code: 'INCOMPLETES', get libelle() { return traduire('ecran.service-demandes.incompletes'); } },
  { code: 'ASSIGNEES', get libelle() { return traduire('ecran.service-demandes.assignees'); } },
  { code: 'EN_ATTENTE', get libelle() { return traduire('ecran.service-demandes.en-attente'); } },
  { code: 'ECHUES', get libelle() { return traduire('ecran.service-demandes.echues'); } },
] as const);

export type CategorieDeFile = ReturnType<typeof CATEGORIES>[number]['code'];

export interface EquipeCitee {
  readonly identifiant: string;
  readonly libelle: string;
}

/** Une action offerte par le cycle de vie de l'établissement, calculée par le serveur. */
export interface TransitionOfferte {
  readonly code: string;
  readonly libelle: string;
  readonly motifExige: boolean;
}

export interface Demande {
  readonly identifiant: string;
  readonly usager: string;
  readonly nomUsager: string;
  readonly service: Choix;
  readonly programme: Choix | null;
  readonly territoire: string | null;
  readonly provenance: Choix;
  readonly priorite: Choix;
  readonly urgente: boolean;
  readonly objet: string;
  readonly elementsManquants: string | null;
  readonly recueA: string;
  readonly echeance: string | null;
  readonly echue: boolean;
  readonly equipe: EquipeCitee;
  readonly intervenant: string | null;
  readonly etat: string;
  readonly libelleEtat: string;
  readonly nature: string;
  readonly transitions: readonly TransitionOfferte[];
  readonly premiereInterventionA: string | null;
}

/** Jalons du critère 2.3 et délais depuis la réception, en minutes; absents tant que non atteints. */
export interface Jalons {
  readonly reception: string;
  readonly assignation: string | null;
  readonly premiereIntervention: string | null;
  readonly priseEnCharge: string | null;
  readonly minutesAvantAssignation: number | null;
  readonly minutesAvantPremiereIntervention: number | null;
  readonly minutesAvantPriseEnCharge: number | null;
}

export interface EvenementDeDemande {
  readonly nature: string;
  readonly etat: string;
  readonly libelleEtat: string;
  readonly transition: string | null;
  readonly libelleTransition: string | null;
  readonly avant: string | null;
  readonly apres: string | null;
  readonly motif: string | null;
  readonly auteur: string;
  readonly survenueA: string;
  readonly consigneA: string;
}

/** Un plan d'intervention qui découle de la demande, lisible par la personne (critère 4.2, ADR-0124). */
export interface PlanIssu {
  readonly identifiant: string;
  readonly usager: string;
  readonly type: string;
  readonly titre: string;
}

export interface DetailDeDemande {
  readonly demande: Demande;
  readonly jalons: Jalons;
  readonly historique: readonly EvenementDeDemande[];
  readonly plans?: readonly PlanIssu[];
}

export interface Commentaire {
  readonly auteur: string;
  readonly ecritA: string;
  readonly texte: string;
}

export interface Orientation {
  readonly identifiant: string;
  readonly demande: string;
  readonly nomUsager: string;
  readonly emettrice: EquipeCitee;
  readonly typeDeDestinataire: string;
  /** L'équipe destinataire; nulle pour un partenaire (ADR-0047). */
  readonly destinataire: EquipeCitee | null;
  /** Le partenaire destinataire; nul pour une équipe. */
  readonly partenaire: { readonly identifiant: string; readonly nom: string } | null;
  readonly motif: string;
  readonly statut: 'PROPOSEE' | 'ACCEPTEE' | 'REFUSEE' | 'RETIREE';
  readonly libelleStatut: string;
  readonly proposeePar: string;
  readonly proposeeA: string;
  readonly reponduePar: string | null;
  readonly reponduA: string | null;
  readonly motifDeReponse: string | null;
  readonly peutRepondre: boolean;
  readonly peutRetirer: boolean;
  readonly commentaires: readonly Commentaire[];
}

/** Valeur d'une option de destinataire qui désigne un partenaire plutôt qu'une équipe. */
export const PREFIXE_PARTENAIRE = 'partenaire:';

export interface PartenaireDestinataire {
  readonly identifiant: string;
  readonly nom: string;
}

/** Ce que l'orientation lit du répertoire des partenaires. */
interface PartenaireDuRepertoire {
  readonly identifiant: string;
  readonly fiche: { readonly nom: string };
  readonly recoitDesOrientations: boolean;
  readonly servicesCouverts: readonly { readonly identifiant: string }[];
}

/** À qui l'orientation est adressée, en clair. */
export function destinataireEnClair(orientation: Orientation, traduire: Traduction<keyof typeof LIBELLES_SERVICE_DEMANDES> = livre(LIBELLES_SERVICE_DEMANDES)): string {
  return orientation.destinataire?.libelle ?? orientation.partenaire?.nom ?? traduire('ecran.service-demandes.destinataire-retire');
}

export interface Inscription {
  readonly identifiant: string;
  readonly demande: string;
  readonly usager: string;
  readonly nomUsager: string;
  readonly service: Choix;
  readonly priorite: Choix;
  readonly urgente: boolean;
  readonly equipe: EquipeCitee;
  readonly inscriteA: string;
  readonly inscritePar: string;
  readonly joursDAttente: number;
  readonly active: boolean;
  readonly sortiePar: string | null;
  readonly sortieA: string | null;
  readonly motifDeSortie: string | null;
}

export interface ChangementDePriorite {
  readonly avant: Choix | null;
  readonly apres: Choix;
  readonly auteur: string;
  readonly survenuA: string;
  readonly motif: string | null;
}

/** Un usager trouvé au registre, pour recevoir une demande à son nom. */
export interface UsagerTrouve {
  readonly identifiant: string;
  readonly nomAffichage: string;
  readonly namFormate: string;
}

export interface CommandeReception {
  readonly usager: string;
  readonly service: string;
  readonly programme: string | null;
  readonly territoire: string | null;
  readonly provenance: string;
  readonly priorite: string;
  readonly echeance: string | null;
  readonly objet: string;
  readonly elementsManquants: string | null;
  readonly equipe: string;
  readonly recueA: string | null;
}

/**
 * Demandes de services, orientations et listes d'attente (critères 2.1 à 2.5 du Devis, ADR-0029).
 *
 * <p>Le serveur décide de tout — droits, portée d'équipe, motifs exigés, gestes offerts — et l'écran
 * suit : il ne montre que les transitions que le serveur offre, et c'est le serveur qui refuse ce qui
 * manque. Chaque adresse est écrite en entier au point d'appel.
 */
@Injectable({ providedIn: 'root' })
export class ServiceDemandes {
  private readonly http = inject(HttpClient);

  /** Une page de la file; un service ou un territoire vide n'est pas un filtre (US-574 : territoire, Q-E02-1). */
  file(categorie: CategorieDeFile, service: string, page = 0, territoire = ''): Promise<Page<Demande>> {
    let parametres = new HttpParams().set('categorie', categorie).set('page', page).set('taille', LIGNES_PAR_PAGE);
    if (service) {
      parametres = parametres.set('service', service);
    }
    if (territoire) {
      parametres = parametres.set('territoire', territoire);
    }
    return firstValueFrom(this.http.get<Page<Demande>>(urlApi('/api/demandes'), { params: parametres }));
  }

  compteurs(): Promise<Record<CategorieDeFile, number>> {
    return firstValueFrom(this.http.get<Record<CategorieDeFile, number>>(urlApi('/api/demandes/compteurs')));
  }

  recevoir(commande: CommandeReception): Promise<Demande> {
    return firstValueFrom(this.http.post<Demande>(urlApi('/api/demandes'), commande));
  }

  consulter(demande: string): Promise<DetailDeDemande> {
    return firstValueFrom(this.http.get<DetailDeDemande>(urlApi(`/api/demandes/${encodeURIComponent(demande)}`)));
  }

  transiter(demande: string, transition: string, motif: string): Promise<Demande> {
    return firstValueFrom(
      this.http.post<Demande>(urlApi(`/api/demandes/${encodeURIComponent(demande)}/transitions`), {
        transition,
        motif: texteOuRien(motif),
      }),
    );
  }

  /** Sans intervenant, la demande revient à son équipe. */
  assigner(demande: string, intervenant: string, motif: string): Promise<Demande> {
    return firstValueFrom(
      this.http.post<Demande>(urlApi(`/api/demandes/${encodeURIComponent(demande)}/assignation`), {
        intervenant: texteOuRien(intervenant),
        motif: texteOuRien(motif),
      }),
    );
  }

  prioriser(demande: string, priorite: string, motif: string): Promise<Demande> {
    return firstValueFrom(
      this.http.post<Demande>(urlApi(`/api/demandes/${encodeURIComponent(demande)}/priorite`), {
        priorite,
        motif: texteOuRien(motif),
      }),
    );
  }

  /** Une échéance vide la retire. */
  reporter(demande: string, echeance: string, motif: string): Promise<Demande> {
    return firstValueFrom(
      this.http.post<Demande>(urlApi(`/api/demandes/${encodeURIComponent(demande)}/echeance`), {
        echeance: instantOuRien(echeance),
        motif: texteOuRien(motif),
      }),
    );
  }

  /** Un texte vide déclare la demande complète. */
  completer(demande: string, elementsManquants: string): Promise<Demande> {
    return firstValueFrom(
      this.http.post<Demande>(urlApi(`/api/demandes/${encodeURIComponent(demande)}/completude`), {
        elementsManquants: texteOuRien(elementsManquants),
      }),
    );
  }

  declarerPremiereIntervention(demande: string, le: string): Promise<Demande> {
    return firstValueFrom(
      this.http.post<Demande>(urlApi(`/api/demandes/${encodeURIComponent(demande)}/premiere-intervention`), {
        le: instantOuRien(le),
      }),
    );
  }

  orientations(demande: string): Promise<Orientation[]> {
    return firstValueFrom(
      this.http.get<Orientation[]>(urlApi(`/api/demandes/${encodeURIComponent(demande)}/orientations`)),
    );
  }

  /** Oriente vers une équipe, ou vers un partenaire du répertoire (valeur « partenaire:… », ADR-0047). */
  orienter(demande: string, destinataire: string, motif: string): Promise<Orientation> {
    const partenaire = destinataire.startsWith(PREFIXE_PARTENAIRE)
      ? destinataire.slice(PREFIXE_PARTENAIRE.length) : null;
    return firstValueFrom(
      this.http.post<Orientation>(urlApi(`/api/demandes/${encodeURIComponent(demande)}/orientations`), {
        equipe: partenaire ? null : destinataire,
        partenaire,
        motif: texteOuRien(motif),
      }),
    );
  }

  /**
   * Les partenaires qui reçoivent une orientation pour ce service : actifs, d'un type qui ouvre le portail, sous
   * une entente en vigueur. Sans le module ni la permission de lire le répertoire, aucun — et sans le dire : un refus
   * ici n'est pas celui du geste que la personne vient de poser (la prise en charge d'une demande ouvrait sinon un
   * « Opération refusée » à chaque fois, pour un rôle qui ne lit pas le répertoire).
   */
  async partenairesPour(service: string): Promise<PartenaireDestinataire[]> {
    try {
      const partenaires = await firstValueFrom(this.http.get<PartenaireDuRepertoire[]>(urlApi('/api/partenaires'),
        { context: facultative() }));
      return partenaires
        .filter((p) => p.recoitDesOrientations && p.servicesCouverts.some((s) => s.identifiant === service))
        .map((p) => ({ identifiant: p.identifiant, nom: p.fiche.nom }));
    } catch {
      return [];
    }
  }

  aRepondre(): Promise<Orientation[]> {
    return firstValueFrom(this.http.get<Orientation[]>(urlApi('/api/demandes/orientations/a-repondre')));
  }

  repondre(orientation: string, statut: 'ACCEPTEE' | 'REFUSEE' | 'RETIREE', motif: string): Promise<Orientation> {
    return firstValueFrom(
      this.http.post<Orientation>(
        urlApi(`/api/demandes/orientations/${encodeURIComponent(orientation)}/reponse`),
        { statut, motif: texteOuRien(motif) },
      ),
    );
  }

  commenter(orientation: string, texte: string): Promise<Orientation> {
    return firstValueFrom(
      this.http.post<Orientation>(
        urlApi(`/api/demandes/orientations/${encodeURIComponent(orientation)}/commentaires`),
        { texte },
      ),
    );
  }

  inscrire(demande: string): Promise<Inscription> {
    return firstValueFrom(
      this.http.post<Inscription>(urlApi(`/api/demandes/${encodeURIComponent(demande)}/liste-d-attente`), {}),
    );
  }

  liste(service: string, page = 0): Promise<Page<Inscription>> {
    const parametres = new HttpParams().set('service', service).set('page', page).set('taille', LIGNES_PAR_PAGE);
    return firstValueFrom(
      this.http.get<Page<Inscription>>(urlApi('/api/demandes/listes-d-attente'), { params: parametres }),
    );
  }

  changerDePriorite(inscription: string, priorite: string, motif: string): Promise<Inscription> {
    return firstValueFrom(
      this.http.post<Inscription>(
        urlApi(`/api/demandes/listes-d-attente/${encodeURIComponent(inscription)}/priorite`),
        { priorite, motif: texteOuRien(motif) },
      ),
    );
  }

  sortir(inscription: string, motif: string): Promise<Inscription> {
    return firstValueFrom(
      this.http.post<Inscription>(
        urlApi(`/api/demandes/listes-d-attente/${encodeURIComponent(inscription)}/sortie`),
        { motif: texteOuRien(motif) },
      ),
    );
  }

  historique(inscription: string): Promise<ChangementDePriorite[]> {
    return firstValueFrom(
      this.http.get<ChangementDePriorite[]>(
        urlApi(`/api/demandes/listes-d-attente/${encodeURIComponent(inscription)}/historique`),
      ),
    );
  }

  /**
   * Les valeurs actives d'un référentiel, pour un choix nouveau. Lecture {@code facultative} : l'appelant sait s'en
   * passer, et son échec ne s'annonce pas.
   */
  options(type: string, facultative = false): Promise<Choix[]> {
    return firstValueFrom(this.http.get<Choix[]>(urlApi(`/api/referentiels/${encodeURIComponent(type)}`),
      { context: contexte(facultative) }));
  }

  /** Les équipes de l'établissement : à qui confier, ou orienter, une demande. Même sens de {@code facultative}. */
  equipes(facultative = false): Promise<Equipe[]> {
    return firstValueFrom(this.http.get<Equipe[]>(urlApi('/api/organisation/equipes'), { context: contexte(facultative) }));
  }

  /**
   * Les territoires de l'établissement, pour filtrer la file et rattacher une demande reçue. Sans la permission de
   * lire l'organisation, aucun : la file se lit alors sans ce filtre.
   */
  async territoires(): Promise<Territoire[]> {
    try {
      return await firstValueFrom(this.http.get<Territoire[]>(urlApi('/api/organisation/territoires')));
    } catch {
      return [];
    }
  }

  /** Les usagers du registre dont le nom commence ainsi. */
  async rechercherDesUsagers(nom: string): Promise<UsagerTrouve[]> {
    const page = await firstValueFrom(
      this.http.get<Page<UsagerTrouve>>(urlApi('/api/registre-usagers/recherche'), {
        params: new HttpParams().set('nom', nom.trim()).set('page', 0).set('taille', 10),
      }),
    );
    return [...page.elements];
  }
}

/** Un texte vide n'est pas un motif : il part comme « aucun », et le serveur dit s'il en fallait un. */
export function texteOuRien(texte: string | null | undefined): string | null {
  return texte && texte.trim() ? texte.trim() : null;
}

/** Une date et heure saisies (heure locale) en instant; vide, aucun. */
export function instantOuRien(saisie: string | null | undefined): string | null {
  return saisie ? new Date(saisie).toISOString() : null;
}

/** Un délai en minutes, tel qu'on le lit : jours et heures au-delà d'une journée. */
export function delaiEnClair(minutes: number | null | undefined, traduire: Traduction<keyof typeof LIBELLES_SERVICE_DEMANDES> = livre(LIBELLES_SERVICE_DEMANDES)): string {
  // L'API omet un champ nul : un jalon non atteint arrive absent, et non `null`.
  if (minutes === null || minutes === undefined) {
    return traduire('ecran.service-demandes.non-atteint');
  }
  if (minutes < 60) {
    return traduire('ecran.service-demandes.min', { minutes });
  }
  const heures = Math.floor(minutes / 60);
  if (heures < 24) {
    return traduire('ecran.service-demandes.h-min', { heures, minutes: minutes % 60 });
  }
  return traduire('ecran.service-demandes.j-h', { floor: Math.floor(heures / 24), heures: heures % 24 });
}

/**
 * La priorité porte déjà le mot « urgente » (valeur du référentiel nommée ainsi) : la pastille d'urgence le dirait
 * une seconde fois. Comparaison sans casse ni accents, sur le libellé affiché.
 */
export function urgenceRedite(demande: { readonly priorite: { readonly libelle: string } }): boolean {
  const sansAccents = (texte: string) => texte.normalize('NFD').replace(/\p{Diacritic}/gu, '').trim().toLowerCase();
  return ['urgente', 'urgent'].includes(sansAccents(demande.priorite.libelle));
}

/** Ce que consigne une ligne d'historique, en clair. */
export function natureEnClair(evenement: EvenementDeDemande, traduire: Traduction<keyof typeof LIBELLES_SERVICE_DEMANDES> = livre(LIBELLES_SERVICE_DEMANDES)): string {
  switch (evenement.nature) {
    case 'RECEPTION':
      return traduire('ecran.service-demandes.reception');
    case 'TRANSITION':
      return evenement.libelleTransition ?? traduire('ecran.service-demandes.transition');
    case 'ASSIGNATION':
      return traduire('ecran.service-demandes.assignation');
    case 'PRIORISATION':
      return traduire('ecran.service-demandes.changement-de-priorite');
    case 'ECHEANCE':
      return traduire('ecran.service-demandes.echeance');
    case 'COMPLETUDE':
      return traduire('ecran.service-demandes.elements-manquants');
    case 'PREMIERE_INTERVENTION':
      return traduire('ecran.service-demandes.premiere-intervention');
    default:
      return traduire('ecran.service-demandes.orientation-acceptee');
  }
}

/** Le contexte d'une lecture dont l'échec ne s'annonce pas (SANS_ANNONCE) : l'écran s'en passe. */
function facultative(): HttpContext {
  return new HttpContext().set(SANS_ANNONCE, true);
}

function contexte(estFacultative: boolean): HttpContext {
  return estFacultative ? facultative() : new HttpContext();
}
