import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { libellesDeLEcran } from '../../noyau/libelles';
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

export const CATEGORIES: readonly { readonly cle: string; readonly libelle: string }[] = [
  { cle: 'RENSEIGNEMENTS_PERSONNELS', libelle: 'Renseignements personnels' },
  { cle: 'RENSEIGNEMENTS_DE_SANTE', libelle: 'Renseignements de santé' },
  { cle: 'RENSEIGNEMENTS_CONFIDENTIELS', libelle: 'Renseignements confidentiels' },
];

const SITUATIONS: Readonly<Record<SituationDeLIa, { titre: string; texte: string; avertir: boolean }>> = {
  AUTORISEE: {
    titre: 'IA autorisée',
    texte: 'Une autorisation écrite de l’organisme est en vigueur.',
    avertir: false,
  },
  NON_AUTORISEE: {
    titre: 'IA non autorisée',
    texte: 'Aucune autorisation en vigueur, et aucun module d’IA n’est activé.',
    avertir: false,
  },
  ACTIVE_SANS_AUTORISATION_ENREGISTREE: {
    titre: 'Actif sans autorisation enregistrée',
    texte:
      'L’assistance par IA était active avant ce registre, et aucune autorisation écrite n’y est encore ' +
      'inscrite. Elle reste offerte par continuité; inscrivez l’autorisation de l’organisme, ou désactivez le module.',
    avertir: true,
  },
  SUSPENDUE: {
    titre: 'Usage suspendu',
    texte:
      'Le module d’IA est activé, mais aucune autorisation n’est plus en vigueur (expirée ou retirée) : ' +
      'ses fonctions sont refusées.',
    avertir: true,
  },
};

/**
 * Ce que l'établissement doit lire de chaque système (ADR-0020) : pourquoi il est soumis à l'autorisation,
 * ou pourquoi il ne l'est pas. Un « non soumis » sans motif laisserait croire à un oubli.
 */
export function regimeDuSysteme(usage: VueSystemeDIa): string {
  switch (usage.assujettissement) {
    case 'PAR_SON_MOTEUR':
      return 'modèle d’intelligence artificielle : soumis à l’autorisation, quel que soit son module';
    case 'AUCUN_REGLES_DETERMINISTES':
      return 'règles déterministes : pas un système d’IA au sens du contrat (10.26), non soumis à l’autorisation; ' +
        'décrit ici par transparence';
    default:
      return usage.soumisALAutorisation ? 'soumis à l’autorisation par son module' : 'non soumis à l’autorisation';
  }
}

/** Où le moteur traite les données, en toutes lettres (Devis 20.3). */
export function lieuDuMoteur(moteur: VueMoteurIa): string {
  return `${moteur.pays === 'CA' ? 'Canada' : moteur.pays}, ${moteur.region}`;
}

/** Ce qu'est le moteur, dit sans couleur : un modèle exige l'autorisation écrite, des règles non. */
export function natureDuMoteur(moteur: VueMoteurIa): string {
  return moteur.fondeSurUnModele
    ? 'modèle d’intelligence artificielle, autorisation écrite requise'
    : 'règles déclarées, sans modèle';
}

const ETATS: Readonly<Record<VueAutorisationIa['etat'], string>> = {
  A_VENIR: 'À venir',
  EN_VIGUEUR: 'En vigueur',
  EXPIREE: 'Expirée',
  RETIREE: 'Retirée',
};

/**
 * Registre de la gouvernance de l'IA (FONC-S13, Contrat 10.26) : la situation de l'établissement,
 * chaque autorisation avec ses rubriques a) à e) et l'historique des décisions, puis la fiche de chaque
 * système (Devis 21.2) avec le moteur que l'établissement a retenu, son fournisseur et son lieu de
 * traitement (Devis 20.3, 21.4, ADR-0027).
 *
 * <p>Lecture seule : l'exploitation y branche ses actions par {@link aDecider}; l'établissement le
 * consulte tel quel. La situation est dite en toutes lettres, jamais par la seule couleur.
 */
@Component({
  selector: 'ts-registre-ia',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe],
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
            <dd>{{ autorisation.natureEtFinalites }}</dd>
            <dt>{{ t('ecran.registre-ia.b-donnees-traitees') }}</dt>
            <dd>
              {{ autorisation.typesDeDonnees }}
              <span class="attenue">— {{ categories(autorisation) }}</span>
            </dd>
            <dt>{{ t('ecran.registre-ia.c-securite-gouvernance-et-transparence') }}</dt>
            <dd>{{ autorisation.mesures }}</dd>
            <dt>{{ t('ecran.registre-ia.d-tiers-impliques') }}</dt>
            <dd>{{ autorisation.tiers }}</dd>
            <dt>{{ t('ecran.registre-ia.e-lieu-d-hebergement-ou-de-traitement') }}</dt>
            <dd>{{ autorisation.lieuDeTraitement }}</dd>
            <dt>{{ t('ecran.registre-ia.conditions-en-vigueur') }}</dt>
            <dd>{{ autorisation.conditionsEnVigueur.length ? autorisation.conditionsEnVigueur.join(' · ') : t('ecran.registre-ia.aucune') }}</dd>
          </dl>
          <p class="attenue">
            {{ t('ecran.registre-ia.inscrite', { inscritePar: autorisation.inscritePar, inscriteA: (autorisation.inscriteA | date: 'medium') }) }}
          </p>
          @if (autorisation.decisions.length > 0) {
            <ol class="decisions" [attr.aria-label]="t('ecran.registre-ia.decisions-de-l-organisme', { reference: autorisation.reference })">
              @for (decision of autorisation.decisions; track decision.saisieA) {
                <li>
                  <strong>{{ t(decision.nature === 'RETRAIT' ? 'ecran.registre-ia.retrait' : 'ecran.registre-ia.restriction') }}</strong>
                  {{ t('ecran.registre-ia.a-partir', { effectifDu: (decision.effectifDu | date: 'longDate'), reference: decision.reference, texte: decision.texte }) }}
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
          <h4 class="usage__nom">{{ usage.nom }}</h4>
          <p><strong>{{ usage.finalite }}</strong></p>
          <p class="attenue">{{ t('ecran.registre-ia.sources', { sources: usage.sources }) }}</p>
          <p class="attenue">
            {{ t(usage.transmetHorsDuParc ? 'ecran.registre-ia.moteur-des-donnees-sortent-du-parc' : 'ecran.registre-ia.moteur-aucune-donnee-ne-sort-du-parc-module', { moteur: usage.moteur, module: usage.module }) }}
          </p>
          <p class="attenue">{{ regime(usage) }}</p>
          <p class="attenue">
            {{ t('ecran.registre-ia.moteur-retenu-fournisseur-traitement', { signature: usage.moteurs.retenu.signature, fournisseur: usage.moteurs.retenu.fournisseur, lieu: lieu(usage.moteurs.retenu), nature: nature(usage.moteurs.retenu) }) }}
          </p>
          @if (usage.moteurs.empechement) {
            <p class="ts-avis ts-avis--avertissement">
              <strong>{{ t('ecran.registre-ia.ne-sert-pas-aujourd-hui') }}</strong> {{ usage.moteurs.empechement }}.
            </p>
          }
          @if (usage.moteurs.choixNonOffert) {
            <p class="ts-avis ts-avis--avertissement">
              <strong>{{ t('ecran.registre-ia.moteur-choisi-retire') }}</strong> {{ t('ecran.registre-ia.la-plateforme-n-offre-plus-le-moteur', { choixNonOffert: usage.moteurs.choixNonOffert }) }}
            </p>
          }
          <dl class="rubriques">
            <dt>{{ t('ecran.registre-ia.resultats-produits') }}</dt>
            <dd>{{ usage.fiche.resultats }}</dd>
            <dt>{{ t('ecran.registre-ia.limites-connues') }}</dt>
            <dd>{{ usage.fiche.limites }}</dd>
            <dt>{{ t('ecran.registre-ia.processus-et-decisions-influences') }}</dt>
            <dd>{{ usage.fiche.decisions }}</dd>
            <dt>{{ t('ecran.registre-ia.supervision-humaine') }}</dt>
            <dd>{{ usage.fiche.supervision }}</dd>
            <dt>{{ t('ecran.registre-ia.evaluation') }}</dt>
            <dd>{{ usage.fiche.evaluation }}</dd>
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
                  <strong>{{ choix.moteur }}</strong> {{ t('ecran.registre-ia.a-partir-2', { effectifDu: (choix.effectifDu | date: 'longDate'), motif: choix.motif }) }}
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
  protected readonly t = libellesDeLEcran(LIBELLES_REGISTRE_IA, { traduit: false });
  readonly gouvernance = input.required<VueGouvernanceIa>();
  /** Préfixe des identifiants : deux registres ne se partagent jamais un id dans la page. */
  readonly prefixe = input('registre-ia');
  readonly modifiable = input(false);
  readonly aDecider = output<VueAutorisationIa>();

  protected situation(vue: VueGouvernanceIa): { titre: string; texte: string; avertir: boolean } {
    return SITUATIONS[vue.situation];
  }

  protected regime(usage: VueSystemeDIa): string {
    return regimeDuSysteme(usage);
  }

  protected lieu(moteur: VueMoteurIa): string {
    return lieuDuMoteur(moteur);
  }

  protected nature(moteur: VueMoteurIa): string {
    return natureDuMoteur(moteur);
  }

  protected etat(autorisation: VueAutorisationIa): string {
    return ETATS[autorisation.etat];
  }

  protected categories(autorisation: VueAutorisationIa): string {
    const libelles = CATEGORIES.filter((categorie) => autorisation.categories.includes(categorie.cle)).map(
      (categorie) => categorie.libelle,
    );
    return libelles.length > 0 ? libelles.join(', ') : this.t('ecran.registre-ia.aucun-renseignement-personnel-de-sante-ni');
  }
}
