import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { Page, pageVide } from '../../partage/modeles-pagination';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SERVICE_QUESTIONNAIRES } from './libelles-service-questionnaires';
import { PaginationServeur } from '../../partage/pagination-serveur';
import { LIGNES_PAR_PAGE } from '../../partage/pagination-locale';

export type TypeQuestion =
  | 'OUI_NON'
  | 'ECHELLE'
  | 'CHOIX_UNIQUE'
  | 'NUMERIQUE'
  | 'TEXTE'
  | 'DATE'
  | 'CHOIX_MULTIPLE'
  | 'CALCUL';

/** Un référentiel dont un champ peut tirer ses options : sa clé, que le serveur retient, et son nom, qui se lit. */
export interface ReferentielUtilisable {
  readonly type: string;
  readonly libelle: string;
}

export interface VueTypeQuestion {
  readonly code: TypeQuestion;
  readonly libelle: string;
  readonly exigeDesChoix: boolean;
}

/**
 * Option de réponse : un code stable et un libellé lisible.
 *
 * <p>Le code part à l'extraction, le libellé s'adresse à l'usager. Reformuler « Un peu plus » en
 * « Un peu plus qu'hier » ne coupe donc pas la série de réponses en deux.
 */
export interface OptionSaisie {
  readonly code: string;
  readonly libelle: string;
}

/** Condition d'affichage : la question n'est posée que si une réponse antérieure l'appelle. */
export interface ConditionSaisie {
  readonly codeQuestion: string;
  readonly valeursAttendues: readonly string[];
}

export interface QuestionSaisie {
  readonly code: string;
  readonly libelle: string;
  /** Texte d'aide facultatif, affiché sous la question à qui en a besoin. */
  readonly aide: string | null;
  readonly type: TypeQuestion;
  readonly choix: readonly OptionSaisie[];
  readonly obligatoire: boolean;
  /** Absente pour la très grande majorité des questions, qui sont toujours posées. */
  readonly condition: ConditionSaisie | null;
  /** Lot A3 (ADR-0032) : code de la section qui contient la question. */
  readonly section?: string | null;
  /** Lot A3 : condition d'affichage exprimée dans le langage d'expressions. */
  readonly afficherSi?: string | null;
  /** Lot A3 : expression d'une valeur calculée (type CALCUL). */
  readonly calcul?: string | null;
  /** Lot A3 : source du dossier qui préremplit la question à l'ouverture. */
  readonly source?: string | null;
}

/** Section d'un formulaire (lot A3) : un bloc de questions, éventuellement répétable. */
export interface SectionSaisie {
  readonly code: string;
  readonly libelle: string;
  readonly repetable: boolean;
  readonly maximum: number;
}

/** Validation croisée (lot A3) : ce qui doit être vrai, et quoi corriger sinon. */
export interface ValidationSaisie {
  readonly code: string;
  readonly expression: string;
  readonly message: string;
  readonly codeQuestion: string;
}

/** Règle d'applicabilité (critère 4.9) : par dimension, les codes nommés; vide, rien n'est restreint. */
export interface ApplicabiliteSaisie {
  readonly professions: readonly string[];
  readonly roles: readonly string[];
  readonly services: readonly string[];
  readonly programmes: readonly string[];
  readonly territoires: readonly string[];
  readonly contextes: readonly string[];
}

/** Série clinique prête à l'emploi, proposée comme point de départ. */
export interface VueSerie {
  readonly code: string;
  readonly titre: string;
  readonly intention: string;
  readonly nombreDeQuestions: number;
  readonly questions: readonly QuestionSaisie[];
}

/** À qui le formulaire publié est destiné (DYN-07). */
export type Destination = 'USAGER' | 'INTERVENANT';

export interface VueBrouillon {
  readonly code: string;
  readonly titre: string;
  readonly modifiePar: string | null;
  readonly modifieA: string | null;
  readonly questions: readonly QuestionSaisie[];
  readonly destination: Destination;
  readonly sections?: readonly SectionSaisie[];
  readonly validations?: readonly ValidationSaisie[];
  readonly applicabilite?: ApplicabiliteSaisie;
}

export interface VueVersion {
  readonly numeroVersion: number;
  readonly titre: string;
  readonly entreeEnVigueur: string;
  readonly nombreDeQuestions: number;
  readonly destination: Destination;
}

/** Question à choix unique dont les options sont copiées d'un référentiel de l'établissement. */
export interface ChampReferentiel {
  readonly codeQuestion: string;
  readonly libelle: string;
  readonly typeDeReferentiel: string;
  readonly obligatoire: boolean;
}

/**
 * Édition des questionnaires sans programmation (lot G).
 *
 * <p>Le régime est celui des protocoles : un brouillon librement modifiable, puis une publication
 * qui fige une version. Les réponses déjà recueillies restent attachées à la version qui leur a été
 * présentée — republier ne réécrit donc jamais le sens d'une réponse passée.
 */
/** Régime de droits d'un instrument. Ne pas savoir se déclare, et se distingue de « libre ». */
export type Licence = 'LIBRE' | 'SOUS_LICENCE' | 'A_ETABLIR';

export interface VueProvenance {
  readonly code: string;
  readonly licence: Licence;
  readonly libelleLicence: string;
  readonly source: string | null;
  readonly reference: string | null;
  readonly droitDUsageConfirme: boolean;
  readonly confirmePar: string | null;
  readonly confirmeA: string | null;
  /** Faux tant qu'un instrument sous licence n'a pas de droit d'usage acquis. */
  readonly publiable: boolean;
}

@Injectable({ providedIn: 'root' })
export class ServiceQuestionnaires {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_QUESTIONNAIRES);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  private readonly lignes = signal<readonly VueBrouillon[]>([]);
  private readonly dernierePage = signal<Page<VueBrouillon>>(pageVide<VueBrouillon>());
  private readonly chargementEnCours = signal(false);
  private readonly brouillonCourant = signal<VueBrouillon | null>(null);
  private readonly versionsCourantes = signal<readonly VueVersion[]>([]);
  private readonly typesDisponibles = signal<readonly VueTypeQuestion[]>([]);
  private readonly seriesDisponibles = signal<readonly VueSerie[]>([]);
  private readonly provenancesDeclarees = signal<readonly VueProvenance[]>([]);
  private readonly referentielsOfferts = signal<readonly ReferentielUtilisable[]>([]);

  readonly elements = this.lignes.asReadonly();
  readonly enChargement = this.chargementEnCours.asReadonly();
  readonly brouillon = this.brouillonCourant.asReadonly();
  readonly versions = this.versionsCourantes.asReadonly();
  readonly types = this.typesDisponibles.asReadonly();
  readonly series = this.seriesDisponibles.asReadonly();
  readonly provenances = this.provenancesDeclarees.asReadonly();
  readonly referentiels = this.referentielsOfferts.asReadonly();

  readonly total = computed(() => this.dernierePage().total);
  /** ADR-0205 — dix lignes par page, chaque page demandée au serveur. */
  readonly pages = new PaginationServeur(this.dernierePage.asReadonly(), (rang: number) => this.charger(rang));

  async rafraichir(): Promise<void> {
    await Promise.all([
      this.charger(0),
      this.chargerLesTypes(),
      this.chargerLesSeries(),
      this.chargerLesProvenances(),
      this.chargerLesReferentiels(),
    ]);
  }

  /** DYN-07 : la prochaine version publiée sera destinée à l'usager ou à l'intervenant. */
  async destiner(code: string, destination: Destination): Promise<boolean> {
    const destine = await this.agir(
      () =>
        firstValueFrom(
          this.http.put(urlApi(`/api/questionnaires/${encodeURIComponent(code)}/destination`), {
            destination,
          }),
        ) as Promise<unknown>,
      this.t(destination === 'INTERVENANT' ? 'ecran.service-questionnaires.destination-enregistree-formulaire' : 'ecran.service-questionnaires.destination-enregistree-questionnaire'),
    );
    if (destine) {
      await this.ouvrir(code);
    }
    return destine;
  }

  /** DYN-07 : ajoute une question dont les options sont les valeurs actives d'un référentiel. */
  async insererUnReferentiel(code: string, champ: ChampReferentiel): Promise<boolean> {
    const insere = await this.agir(
      () =>
        firstValueFrom(
          this.http.post(
            urlApi(`/api/questionnaires/${encodeURIComponent(code)}/champs-referentiel`),
            champ,
          ),
        ) as Promise<unknown>,
      this.t('ecran.service-questionnaires.question-ajoutee-ses-options-sont-copiees'),
    );
    if (insere) {
      await this.ouvrir(code);
    }
    return insere;
  }

  private async chargerLesReferentiels(): Promise<void> {
    try {
      this.referentielsOfferts.set(
        await firstValueFrom(this.http.get<ReferentielUtilisable[]>(urlApi('/api/questionnaires/referentiels'))),
      );
    } catch {
      // Un intervenant n'a pas la permission : la section ne s'affiche simplement pas.
      this.referentielsOfferts.set([]);
    }
  }

  /** Provenance d'un questionnaire, si elle a été déclarée. */
  provenanceDe(code: string): VueProvenance | null {
    return this.provenancesDeclarees().find((provenance) => provenance.code === code) ?? null;
  }

  /**
   * Déclare d'où vient un questionnaire et sous quel régime de droits.
   *
   * <p>Déclarer n'est pas confirmer : on consigne qu'un instrument est sous licence bien avant d'en
   * détenir le droit — c'est même l'état normal pendant qu'on l'obtient.
   */
  async declarerLaProvenance(
    code: string,
    licence: Licence,
    source: string | null,
    reference: string | null,
  ): Promise<boolean> {
    return this.agirSurLaProvenance(
      () =>
        firstValueFrom(
          this.http.put(urlApi(`/api/questionnaires/${encodeURIComponent(code)}/provenance`), {
            licence,
            source,
            reference,
          }),
        ) as Promise<unknown>,
      this.t('ecran.service-questionnaires.provenance-enregistree'),
    );
  }

  async confirmerLeDroitDUsage(code: string): Promise<boolean> {
    return this.agirSurLaProvenance(
      () =>
        firstValueFrom(
          this.http.post(
            urlApi(`/api/questionnaires/${encodeURIComponent(code)}/provenance/droit-d-usage`),
            {},
          ),
        ) as Promise<unknown>,
      this.t('ecran.service-questionnaires.droit-d-usage-confirme'),
    );
  }

  async retirerLeDroitDUsage(code: string): Promise<boolean> {
    return this.agirSurLaProvenance(
      () =>
        firstValueFrom(
          this.http.delete(
            urlApi(`/api/questionnaires/${encodeURIComponent(code)}/provenance/droit-d-usage`),
          ),
        ) as Promise<unknown>,
      this.t('ecran.service-questionnaires.droit-d-usage-retire-l-instrument-n-est-plus'),
    );
  }

  private async agirSurLaProvenance(
    appel: () => Promise<unknown>,
    confirmation: string,
  ): Promise<boolean> {
    try {
      await appel();
      this.notifications.succes(confirmation);
      await this.chargerLesProvenances();
      return true;
    } catch {
      // L'intercepteur a expliqué le refus ; la liste demeure telle qu'elle était.
      return false;
    }
  }

  private async chargerLesProvenances(): Promise<void> {
    try {
      this.provenancesDeclarees.set(
        await firstValueFrom(
          this.http.get<readonly VueProvenance[]>(urlApi('/api/questionnaires/provenances')),
        ),
      );
    } catch {
      // Déjà signalé par l'intercepteur.
    }
  }

  /** Insère une série clinique à la suite des questions déjà présentes. */
  async insererUneSerie(code: string, codeSerie: string): Promise<boolean> {
    const insere = await this.agir(
      () =>
        firstValueFrom(
          this.http.post(
            urlApi(
              `/api/questionnaires/${encodeURIComponent(code)}/series/${encodeURIComponent(codeSerie)}`,
            ),
            {},
          ),
        ) as Promise<unknown>,
      this.t('ecran.service-questionnaires.serie-inseree-dans-le-brouillon'),
    );
    if (insere) {
      await this.ouvrir(code);
    }
    return insere;
  }


  async ouvrir(code: string): Promise<void> {
    try {
      const [brouillon, versions] = await Promise.all([
        firstValueFrom(
          this.http.get<VueBrouillon>(urlApi(`/api/questionnaires/${encodeURIComponent(code)}`)),
        ),
        firstValueFrom(
          this.http.get<VueVersion[]>(
            urlApi(`/api/questionnaires/${encodeURIComponent(code)}/versions`),
          ),
        ),
      ]);
      this.brouillonCourant.set(brouillon);
      this.versionsCourantes.set(versions);
    } catch {
      this.brouillonCourant.set(null);
      this.versionsCourantes.set([]);
    }
  }

  fermer(): void {
    this.brouillonCourant.set(null);
    this.versionsCourantes.set([]);
  }

  async creer(code: string, titre: string): Promise<boolean> {
    const cree = await this.agir(
      () =>
        firstValueFrom(this.http.post(urlApi('/api/questionnaires'), { code, titre })) as Promise<
          unknown
        >,
      this.t('ecran.service-questionnaires.brouillon-de-questionnaire-cree'),
    );
    if (cree) {
      await this.ouvrir(code.trim().toUpperCase());
    }
    return cree;
  }

  async enregistrer(
    code: string,
    titre: string,
    questions: readonly QuestionSaisie[],
  ): Promise<boolean> {
    const enregistre = await this.agir(
      () =>
        firstValueFrom(
          this.http.put(urlApi(`/api/questionnaires/${encodeURIComponent(code)}`), {
            titre,
            questions,
          }),
        ) as Promise<unknown>,
      this.t('ecran.service-questionnaires.questionnaire-enregistre'),
    );
    if (enregistre) {
      await this.ouvrir(code);
    }
    return enregistre;
  }

  async publier(code: string): Promise<boolean> {
    const publie = await this.agir(
      () =>
        firstValueFrom(
          this.http.post(urlApi(`/api/questionnaires/${encodeURIComponent(code)}/publication`), {}),
        ) as Promise<unknown>,
      this.t('ecran.service-questionnaires.version-publiee-les-reponses-deja-recueillies'),
    );
    if (publie) {
      await this.ouvrir(code);
    }
    return publie;
  }

  /**
   * Abandonne un brouillon jamais publié (US-608). Le serveur refuse celui d'un questionnaire déjà publié : c'est la
   * version qui se retire, à date.
   */
  async abandonner(code: string): Promise<boolean> {
    const abandonne = await this.agir(
      () => firstValueFrom(this.http.delete(urlApi(`/api/questionnaires/${encodeURIComponent(code)}`))),
      this.t('ecran.service-questionnaires.brouillon-abandonne'),
    );
    if (abandonne) {
      this.fermer();
    }
    return abandonne;
  }

  private async agir(appel: () => Promise<unknown>, confirmation: string): Promise<boolean> {
    try {
      await appel();
      this.notifications.succes(confirmation);
      await this.pages.relire();
      return true;
    } catch {
      // Le refus a déjà été expliqué par l'intercepteur ; le brouillon local reste tel quel afin
      // que le pilote puisse corriger sans avoir à tout ressaisir.
      return false;
    }
  }

  private async charger(numeroPage: number): Promise<void> {
    this.chargementEnCours.set(true);
    try {
      const parametres = new HttpParams()
        .set('page', numeroPage)
        .set('taille', LIGNES_PAR_PAGE);

      const page = await firstValueFrom(
        this.http.get<Page<VueBrouillon>>(urlApi('/api/questionnaires'), { params: parametres }),
      );

      this.dernierePage.set(page);
      this.lignes.set(page.elements);
    } catch {
      // Déjà signalé.
    } finally {
      this.chargementEnCours.set(false);
    }
  }

  private async chargerLesSeries(): Promise<void> {
    try {
      this.seriesDisponibles.set(
        await firstValueFrom(this.http.get<VueSerie[]>(urlApi('/api/questionnaires/series'))),
      );
    } catch {
      this.seriesDisponibles.set([]);
    }
  }

  private async chargerLesTypes(): Promise<void> {
    try {
      this.typesDisponibles.set(
        await firstValueFrom(
          this.http.get<VueTypeQuestion[]>(urlApi('/api/questionnaires/types-de-question')),
        ),
      );
    } catch {
      this.typesDisponibles.set([]);
    }
  }
}
