import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { ARRIERE_PLAN } from '../../noyau/session';
import { SignalDesCompteurs } from '../../noyau/signal-des-compteurs';
import { Page, pageVide } from '../../partage/modeles-pagination';
import { libellesDeLEcran, Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SERVICE_TACHES } from './libelles-service-taches';
import { Suggestion } from '../../partage/champ-autocompletion';
import { PaginationServeur } from '../../partage/pagination-serveur';
import { LIGNES_PAR_PAGE } from '../../partage/pagination-locale';

/** Une personne à qui la tâche peut être confiée, telle que le serveur la propose. */
export interface PorteurPropose {
  readonly identifiant: string;
  readonly nom: string;
}

export type EtatTache = 'A_FAIRE' | 'EN_COURS' | 'FAITE' | 'ANNULEE';
/**
 * D'où vient une tâche.
 *
 * <p>Les six valeurs du serveur, et non quatre : « QUESTIONNAIRE » et « INTERPRETATION » y étaient
 * émises depuis leur mise en service sans figurer ici. Le manque ne cassait rien de visible — le
 * libellé vient du serveur — mais rendait impossible tout raisonnement sur l'origine, et c'est
 * précisément ce qu'il faut pour conduire chaque tâche là où son geste se pose.
 */
export type OrigineTache =
  | 'MANUELLE'
  | 'ALERTE'
  | 'ADHESION'
  | 'PARC'
  | 'QUESTIONNAIRE'
  | 'INTERPRETATION'
  // Saisie de terrain en conflit à la synchronisation (lot F, ADR-0050) : l'équipe la réconcilie.
  | 'SYNCHRONISATION';

export interface VueTache {
  readonly identifiant: string;
  readonly usager: string;
  /** Le nom de la personne concernée : une file qui affiche un identifiant n'est pas une file. */
  readonly nomUsager: string;
  readonly libelle: string;
  readonly echeance: string;
  readonly assigneA: string | null;
  readonly equipeAssignee: string | null;
  readonly etat: EtatTache;
  readonly libelleEtat: string;
  readonly origine: OrigineTache;
  readonly libelleOrigine: string;
  readonly enRetard: boolean;
  readonly motifDeCloture: string | null;
  readonly creePar: string;
  readonly creeeA: string;
  /** Code de l'état dans le cycle de vie configuré; `etat` en donne la nature (DYN-08). */
  readonly etatDuCycle: string;
  /** Transitions que la personne peut emprunter depuis l'état courant, calculées par le serveur. */
  readonly transitions: readonly VueTransition[];
  /** Règle de l'établissement : la réassignation exige-t-elle un motif ? Le serveur la refait. */
  readonly motifDeReassignationExige: boolean;
  /** Ouverte et jamais ouverte par la personne (US-632); absent d'un serveur antérieur. */
  readonly aVoir?: boolean;
}

/** Une action offerte par le cycle de vie de l'établissement. */
export interface VueTransition {
  readonly code: string;
  readonly libelle: string;
  readonly motifExige: boolean;
  /** Vrai si elle achève la tâche : l'écran demande alors la note de réalisation (Devis 5.7). */
  readonly realisationExigee: boolean;
}

/**
 * La note de réalisation saisie à l'achèvement (Devis 5.7, ADR-0052). La date et l'heure sont celles
 * de l'établissement (« AAAA-MM-JJTHH:MM »), que le serveur lit à son fuseau.
 */
export interface Realisation {
  readonly constat: string;
  readonly dureeEnMinutes: number | null;
  readonly realiseeLe: string;
}

/** La note de réalisation relue à l'historique : date et heure au fuseau de l'établissement. */
export interface VueRealisation {
  readonly constat: string;
  readonly dureeEnMinutes: number | null;
  readonly realiseeLe: string;
  readonly fuseau: string;
  readonly realiseeA: string;
}

/** Ce que dit le serveur d'un refus, en clair; à défaut, une phrase qui dit quoi faire. */
const REFUS_SANS_DETAIL = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_TACHES>) => (traduire('ecran.service-taches.la-realisation-n-a-pas-pu-etre-consignee'));

/** Nature d'un pas d'historique : l'écran ne la devine pas à partir de champs absents. */
export type NatureDEtape = 'OUVERTURE' | 'TRANSITION' | 'REASSIGNATION';

/**
 * Un pas de l'historique d'une tâche (DYN-08), nommé dans la version du cycle qu'elle suit. La
 * ligne d'ouverture n'a ni état de départ ni transition. La réassignation (Devis 2.7, 5.5) n'a pas
 * de transition, reste dans son état, et dit qui portait la tâche et qui la porte — `null` désignant
 * l'équipe seule.
 */
export interface VueEtapeDeTache {
  readonly nature: NatureDEtape;
  readonly intervenantAvant: string | null;
  readonly intervenantApres: string | null;
  readonly de: string | null;
  readonly libelleDe: string | null;
  readonly vers: string;
  readonly libelleVers: string;
  readonly transition: string | null;
  readonly libelleTransition: string | null;
  readonly versionDuCycle: number;
  readonly auteur: string;
  readonly survenueA: string;
  readonly motif: string | null;
  /** La note de réalisation, sur la seule étape qui a achevé la tâche (Devis 5.7). */
  readonly realisation: VueRealisation | null;
}

/** L'historique conservé d'une tâche, et s'il est complet — une tâche reprise ne l'est pas. */
export interface VueHistorique {
  readonly transitions: readonly VueEtapeDeTache[];
  readonly complet: boolean;
}

export interface CompteursTaches {
  readonly ouvertes: number;
  readonly enRetard: number;
  readonly faitesTrenteJours: number;
  /** Les ouvertes que la personne n'a pas encore ouvertes (US-632) : le compte de la pastille « Tâches ». */
  readonly aVoir?: number;
}

/**
 * File des tâches de suivi (lot G).
 *
 * <p>Le filtre et le tri sont demandés au serveur, jamais appliqués sur la page déjà reçue : trier
 * localement donnerait une file juste page par page et fausse dans l'ensemble — la tâche la plus
 * urgente pourrait se trouver en page trois.
 */
@Injectable({ providedIn: 'root' })
export class ServiceTaches {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_TACHES);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);
  private readonly ailleurs = inject(SignalDesCompteurs);
  /** Une minute, comme la messagerie : assez pour qu'une tâche nouvelle se sache, assez rare pour ne rien coûter. */
  static readonly PERIODE_MS = 60_000;
  private minuterie: ReturnType<typeof setInterval> | null = null;

  constructor() {
    // Ouverte dans un autre onglet, ou arrivée pendant l'absence (US-632) : relue au retour, si le relevé tourne.
    effect(() => {
      if (this.ailleurs.relances() > 0 && this.minuterie !== null) {
        untracked(() => void this.releverLesCompteurs());
      }
    });
  }

  private readonly lignes = signal<readonly VueTache[]>([]);
  private readonly dernierePage = signal<Page<VueTache>>(pageVide<VueTache>());
  private readonly chargementEnCours = signal(false);
  private readonly compteursCourants = signal<CompteursTaches | null>(null);
  private readonly etatFiltre = signal<EtatTache | null>('A_FAIRE');
  private readonly retardSeulement = signal(false);

  readonly elements = this.lignes.asReadonly();
  readonly enChargement = this.chargementEnCours.asReadonly();
  readonly compteurs = this.compteursCourants.asReadonly();
  readonly etat = this.etatFiltre.asReadonly();
  readonly enRetardSeulement = this.retardSeulement.asReadonly();

  readonly total = computed(() => this.dernierePage().total);
  readonly nombreCharges = computed(() => this.lignes().length);
  /** ADR-0205 — dix lignes par page, chaque page demandée au serveur. */
  readonly pages = new PaginationServeur(this.dernierePage.asReadonly(), (rang: number) => this.charger(rang));

  async rafraichir(): Promise<void> {
    await Promise.all([this.charger(0), this.chargerLesCompteurs()]);
  }

  /** Les compteurs seuls, pour la barre de la coquille (US-568) : elle n'a pas à charger la file. */
  async rafraichirLesCompteurs(): Promise<void> {
    await this.chargerLesCompteurs();
  }

  /**
   * Relève les compteurs pour la barre, tout de suite puis chaque minute (US-632) : une tâche confiée par une autre
   * personne fait monter la pastille sans recharger la page. Sans effet s'il tourne déjà.
   */
  demarrerLeReleve(): void {
    void this.releverLesCompteurs();
    if (this.minuterie === null) {
      this.minuterie = setInterval(() => void this.releverLesCompteurs(), ServiceTaches.PERIODE_MS);
    }
  }

  arreterLeReleve(): void {
    if (this.minuterie !== null) {
      clearInterval(this.minuterie);
      this.minuterie = null;
    }
  }

  /**
   * La personne ouvre la tâche (US-632) : le serveur le consigne, la ligne cesse d'être « à voir », la pastille en
   * compte une de moins ici, et les autres onglets relisent la leur. Une tâche déjà vue n'est pas renvoyée.
   */
  async consulter(tache: VueTache): Promise<void> {
    if (!tache.aVoir) {
      return;
    }
    try {
      await firstValueFrom(
        this.http.post(urlApi(`/api/taches/${encodeURIComponent(tache.identifiant)}/consultation`), {}),
      );
    } catch {
      // L'intercepteur a déjà dit pourquoi; la tâche reste à voir.
      return;
    }
    this.lignes.update((lignes) =>
      lignes.map((ligne) => (ligne.identifiant === tache.identifiant ? { ...ligne, aVoir: false } : ligne)),
    );
    await this.chargerLesCompteurs();
    this.ailleurs.signaler();
  }


  filtrerParEtat(etat: EtatTache | null): void {
    this.etatFiltre.set(etat);
    void this.charger(0);
  }

  basculerLeRetard(): void {
    this.retardSeulement.update((actif) => !actif);
    void this.charger(0);
  }

  async ouvrir(usager: string, libelle: string, echeance: string): Promise<boolean> {
    return this.agir(
      () =>
        firstValueFrom(
          this.http.post(urlApi('/api/taches'), { usager, libelle, echeance }),
        ) as Promise<unknown>,
      this.t('ecran.service-taches.tache-ouverte'),
    );
  }

  /**
   * Emprunte une transition du cycle de vie de la tâche (DYN-08). Le motif n'est transmis que si
   * la transition en exige un; le serveur refait la vérification.
   */
  async transiter(identifiant: string, transition: VueTransition, motif?: string): Promise<boolean> {
    return this.transition(
      identifiant,
      `transitions/${encodeURIComponent(transition.code)}`,
      this.t('ecran.service-taches.fait', { transition: transition.libelle }),
      motif ? { motif } : {},
    );
  }

  /**
   * Achève la tâche en documentant sa réalisation (Devis 5.7). Rend `null` si elle est consignée, ou
   * la raison du refus telle que le serveur l'a rédigée : l'écran l'affiche à côté de la saisie, que
   * la personne n'a pas à retaper.
   */
  async achever(
    identifiant: string,
    transition: VueTransition,
    realisation: Realisation,
  ): Promise<string | null> {
    try {
      await firstValueFrom(
        this.http.post(
          urlApi(
            `/api/taches/${encodeURIComponent(identifiant)}/transitions/${encodeURIComponent(transition.code)}`,
          ),
          { realisation },
        ),
      );
    } catch (erreur) {
      const detail = erreur instanceof HttpErrorResponse ? erreur.error?.detail : null;
      return typeof detail === 'string' && detail.trim() ? detail : REFUS_SANS_DETAIL(this.t);
    }
    this.notifications.succes(this.t('ecran.service-taches.fait-realisation-consignee', { transition: transition.libelle }));
    await Promise.all([this.pages.relire(), this.chargerLesCompteurs()]);
    this.ailleurs.signaler();
    return null;
  }

  /**
   * L'historique d'une tâche, lu à la demande : le joindre à chaque ligne de la file alourdirait
   * chaque page pour un détail qu'on consulte rarement. `null` si la lecture échoue — l'intercepteur
   * a déjà dit pourquoi.
   */
  async historique(identifiant: string): Promise<VueHistorique | null> {
    try {
      return await firstValueFrom(
        this.http.get<VueHistorique>(
          urlApi(`/api/taches/${encodeURIComponent(identifiant)}/historique`),
        ),
      );
    } catch {
      return null;
    }
  }

  /**
   * Les personnes à qui confier une tâche, dès trois caractères : le serveur ne propose que celles qui gèrent les
   * tâches de l'établissement, jamais l'usager ni son proche (ADR-0203). Le nom se lit, l'identifiant est retenu.
   */
  async chercherDesPorteurs(saisie: string): Promise<readonly Suggestion[]> {
    const porteurs = await firstValueFrom(
      this.http.get<readonly PorteurPropose[]>(urlApi('/api/taches/porteurs'), {
        params: new HttpParams().set('saisie', saisie),
      }),
    );
    return porteurs.map((porteur) => ({ valeur: porteur.identifiant, libelle: porteur.nom, details: porteur.identifiant }));
  }

  /**
   * Confie la tâche à une autre personne (Devis 2.7, 5.5). Le motif part dès qu'il est saisi, exigé
   * ou non : il est consigné à l'historique de la tâche, que lira la personne qui la reprend.
   */
  async reassigner(identifiant: string, assigneA: string, motif = ''): Promise<boolean> {
    return this.transition(
      identifiant,
      'reassignation',
      this.t('ecran.service-taches.tache-reassignee'),
      motif ? { assigneA, motif } : { assigneA },
    );
  }

  private async transition(
    identifiant: string,
    action: string,
    confirmation: string,
    corps: Record<string, string> = {},
  ): Promise<boolean> {
    return this.agir(
      () =>
        firstValueFrom(
          this.http.post(urlApi(`/api/taches/${encodeURIComponent(identifiant)}/${action}`), corps),
        ) as Promise<unknown>,
      confirmation,
    );
  }

  private async agir(appel: () => Promise<unknown>, confirmation: string): Promise<boolean> {
    try {
      await appel();
      this.notifications.succes(confirmation);
      await Promise.all([this.pages.relire(), this.chargerLesCompteurs()]);
      // Les autres onglets de la personne relisent leurs compteurs (US-632).
      this.ailleurs.signaler();
      return true;
    } catch {
      // L'intercepteur d'erreurs a déjà expliqué le refus ; la file demeure inchangée.
      return false;
    }
  }

  private async charger(numeroPage: number): Promise<void> {
    this.chargementEnCours.set(true);
    try {
      let parametres = new HttpParams()
        .set('page', numeroPage)
        .set('taille', LIGNES_PAR_PAGE);

      const etat = this.etatFiltre();
      if (etat) {
        parametres = parametres.set('etat', etat);
      }
      if (this.retardSeulement()) {
        parametres = parametres.set('enRetard', true);
      }

      const page = await firstValueFrom(
        this.http.get<Page<VueTache>>(urlApi('/api/taches'), { params: parametres }),
      );

      this.dernierePage.set(page);
      this.lignes.set(page.elements);
    } catch {
      // Déjà signalé par l'intercepteur.
    } finally {
      this.chargementEnCours.set(false);
    }
  }

  /**
   * Relevé de fond : il ne compte pas comme activité (18.14), et un échec garde le compte connu — une coupure de
   * réseau ne doit pas faire croire qu'il ne reste rien à voir.
   */
  private async releverLesCompteurs(): Promise<void> {
    try {
      this.compteursCourants.set(
        await firstValueFrom(this.http.get<CompteursTaches>(urlApi('/api/taches/compteurs'), { headers: ARRIERE_PLAN })),
      );
    } catch {
      // Silencieux, comme la messagerie : un refus ou une coupure ne couvre pas l'écran d'avis chaque minute.
    }
  }

  private async chargerLesCompteurs(): Promise<void> {
    try {
      this.compteursCourants.set(
        await firstValueFrom(this.http.get<CompteursTaches>(urlApi('/api/taches/compteurs'))),
      );
    } catch {
      this.compteursCourants.set(null);
    }
  }
}

export const ETATS_TACHE = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_TACHES> = livre(LIBELLES_SERVICE_TACHES)): readonly { readonly code: EtatTache | null; readonly libelle: string }[] => ([
  { code: 'A_FAIRE', get libelle() { return traduire('ecran.service-taches.a-faire'); } },
  { code: 'EN_COURS', get libelle() { return traduire('ecran.service-taches.en-cours'); } },
  { code: 'FAITE', get libelle() { return traduire('ecran.service-taches.faites'); } },
  { code: 'ANNULEE', get libelle() { return traduire('ecran.service-taches.annulees'); } },
  { code: null, get libelle() { return traduire('ecran.service-taches.toutes'); } },
]);
