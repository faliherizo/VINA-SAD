import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';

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

/** Un système d'IA en service (10.26.04 c), décrit par le serveur à partir du code déployé. */
export interface VueSystemeDIa {
  readonly cle: string;
  readonly module: string;
  readonly finalite: string;
  readonly sources: string;
  readonly moteur: string;
  readonly transmetHorsDuParc: boolean;
  readonly soumisALAutorisation: boolean;
  /** Ce qui le soumet à l'autorisation : son module, son moteur (un modèle), ou rien (ADR-0020). */
  readonly assujettissement: 'PAR_SON_MODULE' | 'PAR_SON_MOTEUR' | 'AUCUN_REGLES_DETERMINISTES';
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

const ETATS: Readonly<Record<VueAutorisationIa['etat'], string>> = {
  A_VENIR: 'À venir',
  EN_VIGUEUR: 'En vigueur',
  EXPIREE: 'Expirée',
  RETIREE: 'Retirée',
};

/**
 * Registre de la gouvernance de l'IA (FONC-S13, Contrat 10.26) : la situation de l'établissement,
 * chaque autorisation avec ses rubriques a) à e) et l'historique des décisions, puis la description des
 * systèmes d'IA en service.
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

    <h3 class="titre" [id]="prefixe() + '-autorisations'">Autorisations écrites ({{ vue.autorisations.length }})</h3>
    <ul class="autorisations" [attr.aria-labelledby]="prefixe() + '-autorisations'">
      @for (autorisation of vue.autorisations; track autorisation.identifiant) {
        <li class="autorisation">
          <div class="autorisation__entete">
            <span class="ts-badge">{{ etat(autorisation) }}</span>
            <span class="autorisation__reference">{{ autorisation.reference }}</span>
            <span class="attenue">
              écrit du {{ autorisation.dateDeLEcrit | date: 'longDate' }} · valide du
              {{ autorisation.valideDu | date: 'longDate' }}
              {{ autorisation.valideAu ? 'au ' + (autorisation.valideAu | date: 'longDate') + ' inclus' : 'sans échéance' }}
            </span>
            @if (modifiable() && autorisation.etat !== 'RETIREE' && autorisation.etat !== 'EXPIREE') {
              <button type="button" class="ts-bouton ts-bouton--compact" (click)="aDecider.emit(autorisation)">
                Restreindre ou retirer<span class="ts-lecteur-ecran"> — {{ autorisation.reference }}</span>
              </button>
            }
          </div>
          <dl class="rubriques">
            <dt>a) Nature et finalités</dt>
            <dd>{{ autorisation.natureEtFinalites }}</dd>
            <dt>b) Données traitées</dt>
            <dd>
              {{ autorisation.typesDeDonnees }}
              <span class="attenue">— {{ categories(autorisation) }}</span>
            </dd>
            <dt>c) Sécurité, gouvernance et transparence</dt>
            <dd>{{ autorisation.mesures }}</dd>
            <dt>d) Tiers impliqués</dt>
            <dd>{{ autorisation.tiers }}</dd>
            <dt>e) Lieu d'hébergement ou de traitement</dt>
            <dd>{{ autorisation.lieuDeTraitement }}</dd>
            <dt>Conditions en vigueur</dt>
            <dd>{{ autorisation.conditionsEnVigueur.length ? autorisation.conditionsEnVigueur.join(' · ') : 'Aucune' }}</dd>
          </dl>
          <p class="attenue">
            Inscrite par {{ autorisation.inscritePar }} le {{ autorisation.inscriteA | date: 'medium' }}
          </p>
          @if (autorisation.decisions.length > 0) {
            <ol class="decisions" aria-label="Décisions de l'organisme sur {{ autorisation.reference }}">
              @for (decision of autorisation.decisions; track decision.saisieA) {
                <li>
                  <strong>{{ decision.nature === 'RETRAIT' ? 'Retrait' : 'Restriction' }}</strong>
                  à partir du {{ decision.effectifDu | date: 'longDate' }} ({{ decision.reference }}) :
                  {{ decision.texte }}
                  <span class="attenue">— saisi par {{ decision.saisiePar }} le {{ decision.saisieA | date: 'medium' }}</span>
                </li>
              }
            </ol>
          }
        </li>
      } @empty {
        <li class="attenue">Aucune autorisation inscrite.</li>
      }
    </ul>

    <h3 class="titre" [id]="prefixe() + '-usages'">Registre des usages (10.26.04 c)</h3>
    <ul class="usages" [attr.aria-labelledby]="prefixe() + '-usages'">
      @for (usage of vue.usages; track usage.cle) {
        <li class="usage">
          <p><strong>{{ usage.finalite }}</strong></p>
          <p class="attenue">Sources : {{ usage.sources }}</p>
          <p class="attenue">
            Moteur : {{ usage.moteur }} ·
            {{ usage.transmetHorsDuParc ? 'des données sortent du parc de l’établissement' : 'aucune donnée ne sort du parc' }}
            · module {{ usage.module }}
          </p>
          <p class="attenue">{{ regime(usage) }}</p>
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

  protected etat(autorisation: VueAutorisationIa): string {
    return ETATS[autorisation.etat];
  }

  protected categories(autorisation: VueAutorisationIa): string {
    const libelles = CATEGORIES.filter((categorie) => autorisation.categories.includes(categorie.cle)).map(
      (categorie) => categorie.libelle,
    );
    return libelles.length > 0 ? libelles.join(', ') : 'aucun renseignement personnel, de santé ni confidentiel';
  }
}
