import { ChangeDetectionStrategy, Component, inject, input, output } from '@angular/core';
import { CITATION, LibellesDeLInterface, libellesDeLEcran, scinder, Traduction, livre } from '../../noyau/libelles';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { FRANCAIS } from '../../noyau/langues';
import { LIBELLES_REGISTRE_IA } from './libelles-registre-ia';

/** Une restriction ou un retrait (Contrat 10.26.03), tel que le serveur le consigne. */
export interface VueDecisionIa {
  readonly nature: 'RESTRICTION' | 'RETRAIT';
  readonly reference: string;
  readonly dateDeLEcrit: string;
  readonly effectifDu: string;
  readonly texte: string;
  readonly saisiePar: string;
  readonly saisieA: string;
}

export interface VueAutorisationIa {
  readonly identifiant: string;
  readonly etat: 'A_VENIR' | 'EN_VIGUEUR' | 'EXPIREE' | 'RETIREE';
  readonly reference: string;
  readonly dateDeLEcrit: string;
  readonly valideDu: string;
  readonly valideAu: string | null;
  readonly natureEtFinalites: string;
  readonly typesDeDonnees: string;
  readonly categories: readonly string[];
  readonly mesures: string;
  readonly tiers: string;
  readonly lieuDeTraitement: string;
  readonly conditions: string | null;
  readonly conditionsEnVigueur: readonly string[];
  readonly inscritePar: string;
  readonly inscriteA: string;
  readonly decisions: readonly VueDecisionIa[];
}

/** Un moteur offert par la plateforme : qui le fournit, où il traite, ce qu'il est (Devis 20.3, 21.4). */
export interface VueMoteurIa {
  readonly cle: string;
  readonly signature: string;
  readonly fournisseur: string;
  readonly pays: string;
  readonly region: string;
  readonly fondeSurUnModele: boolean;
  readonly transmetHorsDuParc: boolean;
}

/** Un choix de moteur de l'établissement, daté et motivé (ADR-0027). */
export interface VueChoixDeMoteurIa {
  readonly moteur: string;
  readonly effectifDu: string;
  readonly motif: string;
  readonly saisiPar: string;
  readonly saisiA: string;
}

/** Les rubriques de la fiche d'un système (Devis 21.2, 21.7, 21.8). */
export interface VueFicheIa {
  readonly resultats: string;
  readonly limites: string;
  readonly decisions: string;
  readonly supervision: string;
  readonly evaluation: string;
}

/** Les moteurs d'un système pour l'établissement : celui qui sert, ceux qui sont offerts, l'historique. */
export interface VueMoteursDuSysteme {
  readonly retenu: VueMoteurIa;
  readonly offerts: readonly VueMoteurIa[];
  readonly offreUnChoix: boolean;
  readonly choix: readonly VueChoixDeMoteurIa[];
  /** Pourquoi le moteur retenu ne peut pas servir aujourd'hui; null s'il le peut. */
  readonly empechement: string | null;
  /** Moteur choisi que la plateforme n'offre plus; null sinon. */
  readonly choixNonOffert: string | null;
}

/** Un système d'IA en service (10.26.04 c), décrit par le serveur à partir du code déployé. */
export interface VueSystemeDIa {
  readonly cle: string;
  readonly nom: string;
  readonly module: string;
  readonly finalite: string;
  readonly sources: string;
  readonly moteur: string;
  readonly transmetHorsDuParc: boolean;
  readonly soumisALAutorisation: boolean;
  /** Ce qui le soumet à l'autorisation : son module, son moteur (un modèle), ou rien (ADR-0020). */
  readonly assujettissement: 'PAR_SON_MODULE' | 'PAR_SON_MOTEUR' | 'AUCUN_REGLES_DETERMINISTES';
  readonly fiche: VueFicheIa;
  readonly moteurs: VueMoteursDuSysteme;
  /** Langue du nom, de la finalité, des sources et de la fiche (critère 1.2, ADR-0122). */
  readonly langue: string;
}

export type SituationDeLIa =
  | 'AUTORISEE'
  | 'NON_AUTORISEE'
  | 'ACTIVE_SANS_AUTORISATION_ENREGISTREE'
  | 'SUSPENDUE';

export interface VueGouvernanceIa {
  readonly etablissement: string;
  readonly situation: SituationDeLIa;
  readonly autorisations: readonly VueAutorisationIa[];
  readonly usages: readonly VueSystemeDIa[];
}

export const CATEGORIES = (traduire: Traduction<keyof typeof LIBELLES_REGISTRE_IA> = livre(LIBELLES_REGISTRE_IA)): readonly { readonly cle: string; readonly libelle: string }[] => ([
  { cle: 'RENSEIGNEMENTS_PERSONNELS', get libelle() { return traduire('ecran.registre-ia.renseignements-personnels'); } },
  { cle: 'RENSEIGNEMENTS_DE_SANTE', get libelle() { return traduire('ecran.registre-ia.renseignements-de-sante'); } },
  { cle: 'RENSEIGNEMENTS_CONFIDENTIELS', get libelle() { return traduire('ecran.registre-ia.renseignements-confidentiels'); } },
]);

const SITUATIONS = (traduire: Traduction<keyof typeof LIBELLES_REGISTRE_IA>): Readonly<Record<SituationDeLIa, { titre: string; texte: string; avertir: boolean }>> => ({
  AUTORISEE: {
    get titre() { return traduire('ecran.registre-ia.ia-autorisee'); },
    get texte() { return traduire('ecran.registre-ia.une-autorisation-ecrite-de-l-organisme'); },
    avertir: false,
  },
  NON_AUTORISEE: {
    get titre() { return traduire('ecran.registre-ia.ia-non-autorisee'); },
    get texte() { return traduire('ecran.registre-ia.aucune-autorisation-en-vigueur-et-aucun-module'); },
    avertir: false,
  },
  ACTIVE_SANS_AUTORISATION_ENREGISTREE: {
    get titre() { return traduire('ecran.registre-ia.actif-sans-autorisation-enregistree'); },
    get texte() { return traduire('ecran.registre-ia.l-assistance-par-ia-etait-active-avant'); },
    avertir: true,
  },
  SUSPENDUE: {
    get titre() { return traduire('ecran.registre-ia.usage-suspendu'); },
    get texte() { return traduire('ecran.registre-ia.le-module-d-ia-est-active-mais-aucune'); },
    avertir: true,
  },
});

/**
 * Ce que l'établissement doit lire de chaque système (ADR-0020) : pourquoi il est soumis à l'autorisation,
 * ou pourquoi il ne l'est pas. Un « non soumis » sans motif laisserait croire à un oubli.
 */
export function regimeDuSysteme(usage: VueSystemeDIa, traduire: Traduction<keyof typeof LIBELLES_REGISTRE_IA> = livre(LIBELLES_REGISTRE_IA)): string {
  switch (usage.assujettissement) {
    case 'PAR_SON_MOTEUR':
      return traduire('ecran.registre-ia.modele-d-intelligence-artificielle-soumis');
    case 'AUCUN_REGLES_DETERMINISTES':
      return traduire('ecran.registre-ia.regles-deterministes-pas-un-systeme-d-ia');
    default:
      return traduire(usage.soumisALAutorisation ? 'ecran.registre-ia.soumis-a-l-autorisation-par-son-module' : 'ecran.registre-ia.non-soumis-a-l-autorisation');
  }
}

/** Où le moteur traite les données, en toutes lettres (Devis 20.3). */
export function lieuDuMoteur(moteur: VueMoteurIa, traduire: Traduction<keyof typeof LIBELLES_REGISTRE_IA> = livre(LIBELLES_REGISTRE_IA)): string {
  return `${moteur.pays === 'CA' ? traduire('ecran.registre-ia.canada') : moteur.pays}, ${moteur.region}`;
}

/** Ce qu'est le moteur, dit sans couleur : un modèle exige l'autorisation écrite, des règles non. */
export function natureDuMoteur(moteur: VueMoteurIa, traduire: Traduction<keyof typeof LIBELLES_REGISTRE_IA> = livre(LIBELLES_REGISTRE_IA)): string {
  return traduire(moteur.fondeSurUnModele ? 'ecran.registre-ia.modele-d-intelligence-artificielle' : 'ecran.registre-ia.regles-declarees-sans-modele');
}

const ETATS = (traduire: Traduction<keyof typeof LIBELLES_REGISTRE_IA>): Readonly<Record<VueAutorisationIa['etat'], string>> => ({
  get A_VENIR() { return traduire('ecran.registre-ia.a-venir'); },
  get EN_VIGUEUR() { return traduire('ecran.registre-ia.en-vigueur'); },
  get EXPIREE() { return traduire('ecran.registre-ia.expiree'); },
  get RETIREE() { return traduire('ecran.registre-ia.retiree'); },
});

/**
 * Registre de la gouvernance de l'IA (FONC-S13, Contrat 10.26) : la situation de l'établissement,
 * chaque autorisation avec ses rubriques a) à e) et l'historique des décisions, puis la fiche de chaque
 * système (Devis 21.2) avec le moteur que l'établissement a retenu, son fournisseur et son lieu de
 * traitement (Devis 20.3, 21.4, ADR-0027).
 *
 * <p>Lecture seule : l'exploitation y branche ses actions par {@link aDecider}; l'établissement le
 * consulte tel quel. La situation est dite en toutes lettres, jamais par la seule couleur.
 *
 * <p>Critère 1.2 (ADR-0122) : le registre suit la langue choisie, la fiche de chaque système aussi quand elle y est
 * rédigée (sinon elle s'annonce en français). Ce que des personnes ont saisi — rubriques et décisions de l'organisme,
 * motifs des choix — et les empêchements rédigés par le serveur restent tels quels, annoncés en français (WCAG 3.1.2).
 */
@Component({
  selector: 'ts-registre-ia',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale],
  template: `
    @let vue = gouvernance();
    <div class="ts-avis" [class.ts-avis--avertissement]="situation(vue).avertir"
         [class.ts-avis--information]="!situation(vue).avertir" role="status">
      <strong>{{ situation(vue).titre }}.</strong> {{ situation(vue).texte }}
    </div>

    <h3 class="titre" [id]="prefixe() + '-autorisations'">{{ t('ecran.registre-ia.autorisations-ecrites', { autorisations: vue.autorisations.length }) }}</h3>
    <ul class="autorisations" [attr.aria-labelledby]="prefixe() + '-autorisations'">
      @for (autorisation of vue.autorisations; track autorisation.identifiant) {
        <li class="autorisation">
          <div class="autorisation__entete">
            <span class="ts-badge">{{ etat(autorisation) }}</span>
            <span class="autorisation__reference">{{ autorisation.reference }}</span>
            <span class="attenue">
              {{ t('ecran.registre-ia.ecrit-du-valide', { dateDeLEcrit: (autorisation.dateDeLEcrit | date: 'longDate'), valideDu: (autorisation.valideDu | date: 'longDate'), valideAu: (autorisation.valideAu ? t('ecran.registre-ia.au-inclus', { valideAu: (autorisation.valideAu | date: 'longDate') }) : t('ecran.registre-ia.sans-echeance')) }) }}
            </span>
            @if (modifiable() && autorisation.etat !== 'RETIREE' && autorisation.etat !== 'EXPIREE') {
              <button type="button" class="ts-bouton ts-bouton--compact" (click)="aDecider.emit(autorisation)">
                {{ t('ecran.registre-ia.restreindre-ou-retirer') }}<span class="ts-lecteur-ecran"> — {{ autorisation.reference }}</span>
              </button>
            }
          </div>
          <dl class="rubriques">
            <dt>{{ t('ecran.registre-ia.a-nature-et-finalites') }}</dt>
            <dd [attr.lang]="saisie()">{{ autorisation.natureEtFinalites }}</dd>
            <dt>{{ t('ecran.registre-ia.b-donnees-traitees') }}</dt>
            <dd>
              <span [attr.lang]="saisie()">{{ autorisation.typesDeDonnees }}</span>
              <span class="attenue">— {{ categories(autorisation) }}</span>
            </dd>
            <dt>{{ t('ecran.registre-ia.c-securite-gouvernance-et-transparence') }}</dt>
            <dd [attr.lang]="saisie()">{{ autorisation.mesures }}</dd>
            <dt>{{ t('ecran.registre-ia.d-tiers-impliques') }}</dt>
            <dd [attr.lang]="saisie()">{{ autorisation.tiers }}</dd>
            <dt>{{ t('ecran.registre-ia.e-lieu-d-hebergement-ou-de-traitement') }}</dt>
            <dd [attr.lang]="saisie()">{{ autorisation.lieuDeTraitement }}</dd>
            <dt>{{ t('ecran.registre-ia.conditions-en-vigueur') }}</dt>
            @if (autorisation.conditionsEnVigueur.length) {
              <dd [attr.lang]="saisie()">{{ autorisation.conditionsEnVigueur.join(' · ') }}</dd>
            } @else {
              <dd>{{ t('ecran.registre-ia.aucune') }}</dd>
            }
          </dl>
          <p class="attenue">
            {{ t('ecran.registre-ia.inscrite', { inscritePar: autorisation.inscritePar, inscriteA: (autorisation.inscriteA | date: 'medium') }) }}
          </p>
          @if (autorisation.decisions.length > 0) {
            <ol class="decisions" [attr.aria-label]="t('ecran.registre-ia.decisions-de-l-organisme', { reference: autorisation.reference })">
              @for (decision of autorisation.decisions; track decision.saisieA) {
                <li>
                  <strong>{{ t(decision.nature === 'RETRAIT' ? 'ecran.registre-ia.retrait' : 'ecran.registre-ia.restriction') }}</strong>
                  @let phrase = scinder(t('ecran.registre-ia.a-partir', { effectifDu: (decision.effectifDu | date: 'longDate'), reference: decision.reference, texte: citation }));
                  {{ phrase[0] }}<span [attr.lang]="saisie()">{{ decision.texte }}</span>{{ phrase[1] }}
                  <span class="attenue">{{ t('ecran.registre-ia.saisi', { saisiePar: decision.saisiePar, saisieA: (decision.saisieA | date: 'medium') }) }}</span>
                </li>
              }
            </ol>
          }
        </li>
      } @empty {
        <li class="attenue">{{ t('ecran.registre-ia.aucune-autorisation-inscrite') }}</li>
      }
    </ul>

    <h3 class="titre" [id]="prefixe() + '-usages'">{{ t('ecran.registre-ia.registre-des-usages-et-fiches-10-26-04-c-devis') }}</h3>
    <ul class="usages" [attr.aria-labelledby]="prefixe() + '-usages'">
      @for (usage of vue.usages; track usage.cle) {
        <li class="usage">
          @let sources = scinder(t('ecran.registre-ia.sources', { sources: citation }));
          <h4 class="usage__nom" [attr.lang]="langueDe(usage)">{{ usage.nom }}</h4>
          <p [attr.lang]="langueDe(usage)"><strong>{{ usage.finalite }}</strong></p>
          <p class="attenue">{{ sources[0] }}<span [attr.lang]="langueDe(usage)">{{ usage.sources }}</span>{{ sources[1] }}</p>
          <p class="attenue">
            {{ t(usage.transmetHorsDuParc ? 'ecran.registre-ia.moteur-des-donnees-sortent-du-parc' : 'ecran.registre-ia.moteur-aucune-donnee-ne-sort-du-parc-module', { moteur: usage.moteur, module: usage.module }) }}
          </p>
          <p class="attenue">{{ regime(usage) }}</p>
          <p class="attenue">
            {{ t('ecran.registre-ia.moteur-retenu-fournisseur-traitement', { signature: usage.moteurs.retenu.signature, fournisseur: usage.moteurs.retenu.fournisseur, lieu: lieu(usage.moteurs.retenu), nature: nature(usage.moteurs.retenu) }) }}
          </p>
          @if (usage.moteurs.empechement) {
            <p class="ts-avis ts-avis--avertissement">
              <strong>{{ t('ecran.registre-ia.ne-sert-pas-aujourd-hui') }}</strong> <span [attr.lang]="saisie()">{{ usage.moteurs.empechement }}</span>.
            </p>
          }
          @if (usage.moteurs.choixNonOffert) {
            <p class="ts-avis ts-avis--avertissement">
              <strong>{{ t('ecran.registre-ia.moteur-choisi-retire') }}</strong> {{ t('ecran.registre-ia.la-plateforme-n-offre-plus-le-moteur', { choixNonOffert: usage.moteurs.choixNonOffert }) }}
            </p>
          }
          <dl class="rubriques">
            <dt>{{ t('ecran.registre-ia.resultats-produits') }}</dt>
            <dd [attr.lang]="langueDe(usage)">{{ usage.fiche.resultats }}</dd>
            <dt>{{ t('ecran.registre-ia.limites-connues') }}</dt>
            <dd [attr.lang]="langueDe(usage)">{{ usage.fiche.limites }}</dd>
            <dt>{{ t('ecran.registre-ia.processus-et-decisions-influences') }}</dt>
            <dd [attr.lang]="langueDe(usage)">{{ usage.fiche.decisions }}</dd>
            <dt>{{ t('ecran.registre-ia.supervision-humaine') }}</dt>
            <dd [attr.lang]="langueDe(usage)">{{ usage.fiche.supervision }}</dd>
            <dt>{{ t('ecran.registre-ia.evaluation') }}</dt>
            <dd [attr.lang]="langueDe(usage)">{{ usage.fiche.evaluation }}</dd>
            <dt>{{ t('ecran.registre-ia.moteurs-offerts') }}</dt>
            <dd>
              @for (offert of usage.moteurs.offerts; track offert.cle) {
                <span class="offert">{{ offert.signature }} ({{ offert.fournisseur }}; {{ lieu(offert) }})</span>
              }
            </dd>
          </dl>
          @if (usage.moteurs.choix.length > 0) {
            <ol class="decisions" [attr.aria-label]="t('ecran.registre-ia.choix-de-moteur', { usage: usage.nom })">
              @for (choix of usage.moteurs.choix; track choix.saisiA) {
                <li>
                  @let motif = scinder(t('ecran.registre-ia.a-partir-2', { effectifDu: (choix.effectifDu | date: 'longDate'), motif: citation }));
                  <strong>{{ choix.moteur }}</strong> {{ motif[0] }}<span [attr.lang]="saisie()">{{ choix.motif }}</span>{{ motif[1] }}
                  <span class="attenue">{{ t('ecran.registre-ia.retenu', { saisiPar: choix.saisiPar, saisiA: (choix.saisiA | date: 'medium') }) }}</span>
                </li>
              }
            </ol>
          }
        </li>
      }
    </ul>
  `,
  styles: `
    .titre {
      margin: var(--ts-espace-4) 0 var(--ts-espace-2);
      font-size: var(--ts-taille-m);
    }

    .autorisations,
    .usages,
    .decisions {
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .autorisation,
    .usage {
      padding: var(--ts-espace-2) 0;
      border-bottom: 1px solid var(--ts-bordure);
      overflow-wrap: anywhere;
    }

    .autorisation__entete {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2);
    }

    .autorisation__reference {
      font-weight: 600;
    }

    .rubriques {
      display: grid;
      grid-template-columns: minmax(0, 16rem) minmax(0, 1fr);
      gap: var(--ts-espace-1) var(--ts-espace-3);
      margin: var(--ts-espace-2) 0;
    }

    @media (max-width: 40rem) {
      .rubriques {
        grid-template-columns: minmax(0, 1fr);
      }
    }

    .rubriques dt {
      font-weight: 600;
    }

    .rubriques dd {
      margin: 0;
    }

    .decisions li {
      margin-top: var(--ts-espace-1);
      font-size: var(--ts-taille-s);
    }

    .usage p {
      margin: 0;
    }

    .usage__nom {
      margin: 0 0 var(--ts-espace-1);
      font-size: var(--ts-taille-m);
    }

    .usage .ts-avis {
      margin-top: var(--ts-espace-2);
    }

    .offert {
      display: block;
    }

    .attenue {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    p.attenue {
      margin: var(--ts-espace-1) 0 0;
    }
  `,
})
export class RegistreIa {
  protected readonly t = libellesDeLEcran(LIBELLES_REGISTRE_IA);
  private readonly libelles = inject(LibellesDeLInterface);
  protected readonly citation = CITATION;
  protected readonly scinder = scinder;
  readonly gouvernance = input.required<VueGouvernanceIa>();
  /** Préfixe des identifiants : deux registres ne se partagent jamais un id dans la page. */
  readonly prefixe = input('registre-ia');
  readonly modifiable = input(false);
  readonly aDecider = output<VueAutorisationIa>();

  /** La langue de la fiche d'un système quand elle diffère de celle de l'écran; rien sinon. */
  protected langueDe(usage: VueSystemeDIa): string | null {
    return usage.langue && usage.langue !== this.libelles.langueServie() ? usage.langue : null;
  }

  /** Le français de ce que des personnes ont saisi, quand l'écran sert une autre langue; rien sinon. */
  protected saisie(): string | null {
    return this.libelles.langueServie() === FRANCAIS ? null : FRANCAIS;
  }

  protected situation(vue: VueGouvernanceIa): { titre: string; texte: string; avertir: boolean } {
    return SITUATIONS(this.t)[vue.situation];
  }

  protected regime(usage: VueSystemeDIa): string {
    return regimeDuSysteme(usage, this.t);
  }

  protected lieu(moteur: VueMoteurIa): string {
    return lieuDuMoteur(moteur, this.t);
  }

  protected nature(moteur: VueMoteurIa): string {
    return natureDuMoteur(moteur, this.t);
  }

  protected etat(autorisation: VueAutorisationIa): string {
    return ETATS(this.t)[autorisation.etat];
  }

  protected categories(autorisation: VueAutorisationIa): string {
    const libelles = CATEGORIES(this.t).filter((categorie) => autorisation.categories.includes(categorie.cle)).map(
      (categorie) => categorie.libelle,
    );
    return libelles.length > 0 ? libelles.join(', ') : this.t('ecran.registre-ia.aucun-renseignement-personnel-de-sante-ni');
  }
}
