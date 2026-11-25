import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import {
  Page,
  TAILLE_PAGE_PAR_DEFAUT,
  accumuler,
  aUnePageSuivante,
  pageVide,
} from '../../partage/modeles-pagination';
import { libellesDeLEcran, Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SERVICE_PROTOCOLES } from './libelles-service-protocoles';

export type Parametre =
  | 'POIDS'
  | 'TEMPERATURE'
  | 'SATURATION_OXYGENE'
  | 'FREQUENCE_CARDIAQUE'
  | 'TENSION_SYSTOLIQUE'
  | 'TENSION_DIASTOLIQUE'
  | 'GLYCEMIE'
  | 'PRISE_MEDICAMENT'
  | 'CHUTE_DETECTEE'
  | 'ACTIVITE';

export type NiveauAlerte = 'INFORMATION' | 'VIGILANCE' | 'URGENTE' | 'CRITIQUE';

export type TypeRegle =
  | 'HORS_SEUIL'
  | 'VARIATION_SUR_FENETRE'
  | 'ABSENCE_DE_MESURE'
  | 'SUR_REPONSE';

export interface ParametreSaisi {
  readonly parametre: Parametre;
  readonly frequenceHeures: number;
  readonly toleranceHeures: number;
  readonly seuilInferieur: number | null;
  readonly seuilSuperieur: number | null;
}

export interface RegleSaisie {
  readonly code: string;
  readonly type: TypeRegle;
  readonly parametre: Parametre;
  readonly niveau: NiveauAlerte;
  readonly deltaDeclencheur: number | null;
  readonly fenetreJours: number | null;
  readonly occurrencesConsecutives: number | null;
  /** Règle « sur réponse » : questionnaire et question observés (section 10.2). */
  readonly codeQuestionnaire: string | null;
  readonly codeQuestion: string | null;
  readonly reponsesDeclenchantes: readonly string[] | null;
  readonly fenetreHeures: number | null;
  /** Vrai : la mesure reçue doit en outre être hors des seuils de l'usager. */
  readonly exigeMesureHorsSeuil: boolean | null;
}

export interface VueBrouillon {
  readonly code: string;
  readonly libelle: string;
  readonly modifiePar: string | null;
  readonly modifieA: string | null;
  readonly parametres: readonly ParametreSaisi[];
  readonly regles: readonly RegleSaisie[];
  readonly questionnaires: readonly string[];
}

export interface VersionResumee {
  readonly numeroVersion: number;
  readonly libelle: string;
  readonly publieeA: string;
  readonly publieePar: string;
  readonly nombreDeParametres: number;
  readonly nombreDeRegles: number;
}

export interface LigneNiveau {
  readonly niveau: NiveauAlerte;
  readonly declenchements: number;
}

export interface LigneRegle {
  readonly codeRegle: string;
  readonly declenchements: number;
}

export interface Apercu {
  readonly codeProtocole: string;
  readonly joursSimules: number;
  readonly usagersExamines: number;
  readonly usagersConcernes: number;
  readonly mesuresExaminees: number;
  readonly declenchements: number;
  readonly parNiveau: readonly LigneNiveau[];
  readonly parRegle: readonly LigneRegle[];
  readonly echantillon: readonly string[];
  readonly avertissement: string | null;
}

/**
 * Rédaction, simulation et publication des protocoles (lot C).
 *
 * <p>Le brouillon et les versions publiées sont deux choses distinctes (décision AD-15) : enregistrer
 * n'a aucun effet sur les usagers suivis, publier en a un sur tous. L'interface reflète cette
 * séparation plutôt que de la masquer derrière un unique bouton « Enregistrer ».
 */
@Injectable({ providedIn: 'root' })
export class ServiceProtocoles {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_PROTOCOLES);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  private readonly lignes = signal<readonly VueBrouillon[]>([]);
  private readonly dernierePage = signal<Page<VueBrouillon>>(pageVide<VueBrouillon>());
  private readonly chargementEnCours = signal(false);
  private readonly brouillonCourant = signal<VueBrouillon | null>(null);
  private readonly versionsPubliees = signal<readonly VersionResumee[]>([]);
  private readonly apercuCourant = signal<Apercu | null>(null);
  private readonly simulationEnCours = signal(false);

  readonly elements = this.lignes.asReadonly();
  readonly enChargement = this.chargementEnCours.asReadonly();
  readonly brouillon = this.brouillonCourant.asReadonly();
  readonly versions = this.versionsPubliees.asReadonly();
  readonly apercu = this.apercuCourant.asReadonly();
  readonly enSimulation = this.simulationEnCours.asReadonly();

  readonly total = computed(() => this.dernierePage().total);
  readonly nombreCharges = computed(() => this.lignes().length);
  readonly resteACharger = computed(() => aUnePageSuivante(this.dernierePage()));

  async rafraichir(): Promise<void> {
    await this.charger(0);
  }

  async chargerLaSuite(): Promise<void> {
    if (!this.resteACharger() || this.chargementEnCours()) {
      return;
    }
    await this.charger(this.dernierePage().numeroPage + 1);
  }

  /** Ouvre un protocole : brouillon, versions publiées, et remise à zéro de l'aperçu. */
  async ouvrir(code: string): Promise<void> {
    this.apercuCourant.set(null);
    try {
      const [brouillon, versions] = await Promise.all([
        firstValueFrom(
          this.http.get<VueBrouillon>(urlApi(`/api/protocoles/${encodeURIComponent(code)}`)),
        ),
        firstValueFrom(
          this.http.get<readonly VersionResumee[]>(
            urlApi(`/api/protocoles/${encodeURIComponent(code)}/versions`),
          ),
        ),
      ]);
      this.brouillonCourant.set(brouillon);
      this.versionsPubliees.set(versions);
    } catch {
      this.brouillonCourant.set(null);
      this.versionsPubliees.set([]);
    }
  }

  fermer(): void {
    this.brouillonCourant.set(null);
    this.versionsPubliees.set([]);
    this.apercuCourant.set(null);
  }

  async creer(code: string, libelle: string): Promise<boolean> {
    try {
      await firstValueFrom(this.http.post(urlApi('/api/protocoles'), { code, libelle }));
      this.notifications.succes(
        this.t('ecran.service-protocoles.protocole-cree', { code }),
        this.t('ecran.service-protocoles.aucun-usager-n-est-concerne-tant-qu-il'),
      );
      await this.rafraichir();
      await this.ouvrir(code);
      return true;
    } catch {
      return false;
    }
  }

  async enregistrer(code: string, contenu: Omit<VueBrouillon, 'code' | 'modifiePar' | 'modifieA'>): Promise<boolean> {
    try {
      await firstValueFrom(
        this.http.put(urlApi(`/api/protocoles/${encodeURIComponent(code)}`), {
          libelle: contenu.libelle,
          parametres: contenu.parametres,
          regles: contenu.regles,
          questionnaires: contenu.questionnaires,
        }),
      );
      this.notifications.succes(
        this.t('ecran.service-protocoles.brouillon-enregistre'),
        this.t('ecran.service-protocoles.les-usagers-suivis-ne-sont-pas-affectes-seule'),
      );
      // L'aperçu porte sur l'état simulé précédemment ; il ne vaut plus rien après modification.
      this.apercuCourant.set(null);
      await this.ouvrir(code);
      return true;
    } catch {
      return false;
    }
  }

  async simuler(code: string, joursDeFenetre: number): Promise<void> {
    this.simulationEnCours.set(true);
    try {
      const parametres = new HttpParams().set('jours', joursDeFenetre);
      this.apercuCourant.set(
        await firstValueFrom(
          this.http.get<Apercu>(urlApi(`/api/protocoles/${encodeURIComponent(code)}/simulation`), {
            params: parametres,
          }),
        ),
      );
    } catch {
      this.apercuCourant.set(null);
    } finally {
      this.simulationEnCours.set(false);
    }
  }

  async publier(code: string): Promise<boolean> {
    try {
      await firstValueFrom(
        this.http.post(urlApi(`/api/protocoles/${encodeURIComponent(code)}/publication`), {}),
      );
      this.notifications.succes(
        this.t('ecran.service-protocoles.protocole-publie', { code }),
        this.t('ecran.service-protocoles.les-suivis-ouverts-conservent-leur-version'),
      );
      await this.ouvrir(code);
      return true;
    } catch {
      return false;
    }
  }

  private async charger(numeroPage: number): Promise<void> {
    this.chargementEnCours.set(true);
    try {
      const parametres = new HttpParams()
        .set('page', numeroPage)
        .set('taille', TAILLE_PAGE_PAR_DEFAUT);

      const page = await firstValueFrom(
        this.http.get<Page<VueBrouillon>>(urlApi('/api/protocoles'), { params: parametres }),
      );

      this.dernierePage.set(page);
      this.lignes.update((dejaCharges) => accumuler(dejaCharges, page));
    } catch {
      // L'intercepteur d'erreurs a déjà informé l'utilisateur.
    } finally {
      this.chargementEnCours.set(false);
    }
  }
}

export const PARAMETRES = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_PROTOCOLES> = livre(LIBELLES_SERVICE_PROTOCOLES)): readonly { readonly code: Parametre; readonly libelle: string }[] => ([
  { code: 'SATURATION_OXYGENE', get libelle() { return traduire('ecran.service-protocoles.saturation-en-oxygene'); } },
  { code: 'FREQUENCE_CARDIAQUE', get libelle() { return traduire('ecran.service-protocoles.frequence-cardiaque'); } },
  { code: 'TENSION_SYSTOLIQUE', get libelle() { return traduire('ecran.service-protocoles.tension-arterielle-systolique'); } },
  { code: 'TENSION_DIASTOLIQUE', get libelle() { return traduire('ecran.service-protocoles.tension-arterielle-diastolique'); } },
  { code: 'POIDS', get libelle() { return traduire('ecran.service-protocoles.poids'); } },
  { code: 'TEMPERATURE', get libelle() { return traduire('ecran.service-protocoles.temperature-corporelle'); } },
  { code: 'GLYCEMIE', get libelle() { return traduire('ecran.service-protocoles.glycemie-capillaire'); } },
  { code: 'PRISE_MEDICAMENT', get libelle() { return traduire('ecran.service-protocoles.prise-de-medicament'); } },
  { code: 'CHUTE_DETECTEE', get libelle() { return traduire('ecran.service-protocoles.chute-detectee'); } },
  { code: 'ACTIVITE', get libelle() { return traduire('ecran.service-protocoles.activite-ou-mouvement'); } },
]);

export const NIVEAUX = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_PROTOCOLES> = livre(LIBELLES_SERVICE_PROTOCOLES)): readonly { readonly code: NiveauAlerte; readonly libelle: string }[] => ([
  { code: 'INFORMATION', get libelle() { return traduire('ecran.service-protocoles.information'); } },
  { code: 'VIGILANCE', get libelle() { return traduire('ecran.service-protocoles.vigilance'); } },
  { code: 'URGENTE', get libelle() { return traduire('ecran.service-protocoles.urgente'); } },
  { code: 'CRITIQUE', get libelle() { return traduire('ecran.service-protocoles.critique'); } },
]);

export const TYPES_DE_REGLE = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_PROTOCOLES> = livre(LIBELLES_SERVICE_PROTOCOLES)): readonly { readonly code: TypeRegle; readonly libelle: string }[] => ([
  { code: 'HORS_SEUIL', get libelle() { return traduire('ecran.service-protocoles.valeur-hors-seuil'); } },
  { code: 'VARIATION_SUR_FENETRE', get libelle() { return traduire('ecran.service-protocoles.variation-sur-une-fenetre'); } },
  { code: 'ABSENCE_DE_MESURE', get libelle() { return traduire('ecran.service-protocoles.absence-de-mesure'); } },
  { code: 'SUR_REPONSE', get libelle() { return traduire('ecran.service-protocoles.reponse-a-un-questionnaire'); } },
]);
