import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';

import {
  ETAPES,
  NATURES,
  VueEvenementDeSecurite,
  VueInscription,
  formaterEcart,
  libelleDeRubrique,
} from './modeles-securite';
import { libellesDeLEcran, Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_REGISTRE_SECURITE } from './libelles-registre-securite';
import { LIBELLES_MODELES_SECURITE } from './libelles-modeles-securite';

/** Ce qu'on peut ajouter à un événement, selon qui le lit. */
export type ActionSurEvenement =
  | 'signaler'
  | 'mesure'
  | 'compte-rendu'
  | 'preuve'
  | 'complement'
  | 'rapport'
  | 'observation';

export interface DemandeDAction {
  readonly evenement: VueEvenementDeSecurite;
  readonly action: ActionSurEvenement;
}

const LIBELLES_D_ACTION = (traduire: Traduction<keyof typeof LIBELLES_REGISTRE_SECURITE> = livre(LIBELLES_REGISTRE_SECURITE)): Readonly<Record<ActionSurEvenement, string>> => ({
  get signaler() { return traduire('ecran.registre-securite.signaler-a-l-organisme'); },
  get mesure() { return traduire('ecran.registre-securite.consigner-une-mesure'); },
  get 'compte-rendu'() { return traduire('ecran.registre-securite.rendre-compte-d-une-mesure'); },
  get preuve() { return traduire('ecran.registre-securite.consigner-une-preuve'); },
  get complement() { return traduire('ecran.registre-securite.ajouter-un-complement'); },
  get rapport() { return traduire('ecran.registre-securite.produire-le-rapport'); },
  get observation() { return traduire('ecran.registre-securite.ajouter-une-observation'); },
});

/**
 * Registre des événements de sécurité (FONC-S08, Contrat 10.23.05) : pour chaque événement, l'écart
 * entre la prise de connaissance et le signalement, les six rubriques du signalement, les suites
 * signées, puis le rapport post-événement.
 *
 * <p>Un événement non signalé est dit en toutes lettres, avec le temps écoulé — jamais par la seule
 * couleur. Lecture seule : l'écran qui l'accueille branche ses actions par {@link action}.
 */
@Component({
  selector: 'ts-registre-securite',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe],
  template: `
    <ul class="evenements" [attr.aria-label]="libelle()">
      @for (evenement of evenements(); track evenement.identifiant) {
        <li class="evenement" [class.evenement--a-signaler]="!evenement.signale">
          <article [attr.aria-labelledby]="'evenement-' + evenement.identifiant">
            <div class="entete">
              <span class="ts-badge">{{ etape(evenement) }}</span>
              <h3 class="titre" [id]="'evenement-' + evenement.identifiant">{{ evenement.titre }}</h3>
              @if (exploitation()) {
                <span class="attenue">{{ evenement.etablissement }}</span>
              }
            </div>
            @if (evenement.signale) {
              <p class="delai">
                {{ t('ecran.registre-securite.signale-apres-la-prise-de-connaissance', { ecart: ecart(evenement) }) }}
              </p>
            } @else {
              <p class="ts-avis ts-avis--avertissement">
                <strong>{{ t('ecran.registre-securite.non-signale-a-l-organisme') }}</strong> {{ t('ecran.registre-securite.depuis-la-prise-de-connaissance-le-contrat', { ecart: ecart(evenement) }) }}
              </p>
            }
            <p class="attenue">
              {{ t(evenement.origine === 'DETECTION' ? 'ecran.registre-securite.issu-d-une-detection-qualifiee-connu-le-ouvert' : 'ecran.registre-securite.saisi-par-l-exploitation-connu-le-ouvert', { priseDeConnaissance: (evenement.priseDeConnaissance | date: 'medium'), ouvertPar: evenement.ouvertPar, ouvertA: (evenement.ouvertA | date: 'medium') }) }}
            </p>

            @if (evenement.signalement; as signalement) {
              <dl class="rubriques" [attr.aria-label]="t('ecran.registre-securite.signalement', { evenement: evenement.titre })">
                <dt>{{ t('ecran.registre-securite.i-renseignements-vises') }}</dt>
                <dd>{{ signalement.renseignementsVises ?? t('ecran.registre-securite.non-connus', { raisonSiInconnus: signalement.raisonSiInconnus }) }}</dd>
                <dt>{{ t('ecran.registre-securite.ii-circonstances') }}</dt>
                <dd>
                  {{ signalement.circonstances }}
                  <span class="attenue">{{ t('ecran.registre-securite.cause', { cause: signalement.cause ?? t('ecran.registre-securite.non-encore-etablie') }) }}</span>
                </dd>
                <dt>{{ t('ecran.registre-securite.iii-date-ou-periode') }}</dt>
                <dd>
                  {{ signalement.survenuDu | date: 'longDate' }}
                  @if (signalement.survenuAu) { {{ t('ecran.registre-securite.au', { survenuAu: (signalement.survenuAu | date: 'longDate') }) }} }
                  @if (signalement.periodeApproximative) { {{ t('ecran.registre-securite.approximation') }} }
                </dd>
                <dt>{{ t('ecran.registre-securite.iv-prise-de-connaissance') }}</dt>
                <dd>{{ evenement.priseDeConnaissance | date: 'medium' }}</dd>
                <dt>{{ t('ecran.registre-securite.v-personnes-concernees') }}</dt>
                <dd>
                  {{ t('ecran.registre-securite.dont-au-quebec', { personnes: signalement.personnes, personnesAuQuebec: signalement.personnesAuQuebec }) }}
                  @if (signalement.nombresApproximatifs) { {{ t('ecran.registre-securite.approximation') }} }
                </dd>
                <dt>{{ t('ecran.registre-securite.vi-mesures') }}</dt>
                <dd>{{ mesures(evenement) }}</dd>
              </dl>
              <p class="attenue">{{ t('ecran.registre-securite.signale', { signalePar: signalement.signalePar, signaleA: (signalement.signaleA | date: 'medium') }) }}</p>
            }

            @if (evenement.inscriptions.length > 0) {
              <h4 class="sous-titre">{{ t('ecran.registre-securite.suites', { inscriptions: evenement.inscriptions.length }) }}</h4>
              <ol class="inscriptions">
                @for (inscription of evenement.inscriptions; track inscription.identifiant) {
                  <li>
                    <strong>{{ nature(inscription) }}</strong>
                    @if (precision(inscription); as detail) { <span class="attenue">({{ detail }})</span> }
                    : {{ inscription.texte }}
                    <span class="attenue">— {{ inscription.auteur }}, {{ inscription.a | date: 'medium' }}</span>
                  </li>
                }
              </ol>
            }

            @if (evenement.rapport; as rapport) {
              <h4 class="sous-titre">{{ t('ecran.registre-securite.rapport-post-evenement-10-23-05-c') }}</h4>
              <dl class="rubriques">
                <dt>{{ t('ecran.registre-securite.i-causes') }}</dt>
                <dd>{{ rapport.causes }}</dd>
                <dt>{{ t('ecran.registre-securite.ii-actions-entreprises') }}</dt>
                <dd>{{ rapport.actions }}</dd>
                <dt>{{ t('ecran.registre-securite.iii-mesures-contre-la-recurrence') }}</dt>
                <dd>{{ rapport.mesuresDePrevention }}</dd>
              </dl>
              <p class="attenue">{{ t('ecran.registre-securite.produit', { produitPar: rapport.produitPar, produitA: (rapport.produitA | date: 'medium') }) }}</p>
            }

            @if (actionsDe(evenement).length > 0) {
              <div class="actions">
                @for (cle of actionsDe(evenement); track cle) {
                  <button type="button" class="ts-bouton ts-bouton--compact" (click)="action.emit({ evenement, action: cle })">
                    {{ libelleDAction(cle) }}<span class="ts-lecteur-ecran"> — {{ evenement.titre }}</span>
                  </button>
                }
              </div>
            }
          </article>
        </li>
      } @empty {
        <li class="attenue">{{ t('ecran.registre-securite.aucun-evenement-de-securite-inscrit') }}</li>
      }
    </ul>
  `,
  styles: `
    .evenements,
    .inscriptions {
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .evenement {
      padding: var(--ts-espace-3) 0;
      border-bottom: 1px solid var(--ts-bordure);
      overflow-wrap: anywhere;
    }

    .evenement--a-signaler {
      border-left: 4px solid var(--ts-bordure-forte, currentColor);
      padding-left: var(--ts-espace-3);
    }

    .entete {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2);
    }

    .titre {
      margin: 0;
      font-size: var(--ts-taille-m);
    }

    .sous-titre {
      margin: var(--ts-espace-3) 0 var(--ts-espace-1);
      font-size: var(--ts-taille-s);
    }

    .delai,
    .ts-avis {
      margin: var(--ts-espace-2) 0 0;
    }

    .rubriques {
      display: grid;
      grid-template-columns: minmax(0, 14rem) minmax(0, 1fr);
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

    .inscriptions li {
      margin-top: var(--ts-espace-1);
      font-size: var(--ts-taille-s);
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      margin-top: var(--ts-espace-3);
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
export class RegistreSecurite {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_REGISTRE_SECURITE, ...LIBELLES_MODELES_SECURITE });
  readonly evenements = input.required<readonly VueEvenementDeSecurite[]>();
  readonly libelle = input.required<string>();
  /** L'exploitation tient le registre; l'établissement le lit et y observe. */
  readonly exploitation = input(false);
  readonly action = output<DemandeDAction>();

  protected etape(evenement: VueEvenementDeSecurite): string {
    return ETAPES(this.t)[evenement.etape];
  }

  protected ecart(evenement: VueEvenementDeSecurite): string {
    return formaterEcart(evenement.ecartDeSignalementSecondes, this.t);
  }

  protected nature(inscription: VueInscription): string {
    return NATURES(this.t)[inscription.nature];
  }

  protected precision(inscription: VueInscription): string {
    switch (inscription.nature) {
      case 'MESURE':
        return this.t(inscription.precision === 'PRISE' ? 'ecran.registre-securite.prise' : 'ecran.registre-securite.envisagee', { inscription: inscription.date ?? '' });
      case 'COMPLEMENT':
        return libelleDeRubrique(inscription.precision, this.t);
      case 'PREUVE':
        return this.t('ecran.registre-securite.conservee', { precision: inscription.precision ?? '' });
      default:
        return '';
    }
  }

  protected mesures(evenement: VueEvenementDeSecurite): string {
    const mesures = evenement.inscriptions.filter((inscription) => inscription.nature === 'MESURE');
    return mesures.length === 0
      ? this.t('ecran.registre-securite.aucune-mesure-inscrite-pour-l-instant')
      : mesures.map((mesure) => `${mesure.texte} (${this.precision(mesure)})`).join(' · ');
  }

  protected libelleDAction(cle: ActionSurEvenement): string {
    return LIBELLES_D_ACTION(this.t)[cle];
  }

  protected actionsDe(evenement: VueEvenementDeSecurite): ActionSurEvenement[] {
    if (!this.exploitation()) {
      return ['observation'];
    }
    if (!evenement.signale) {
      return ['signaler', 'mesure', 'preuve'];
    }
    const actions: ActionSurEvenement[] = ['mesure', 'preuve', 'complement'];
    if (evenement.inscriptions.some((inscription) => inscription.nature === 'MESURE')) {
      actions.push('compte-rendu');
    }
    if (evenement.etape === 'SIGNALE') {
      actions.push('rapport');
    }
    return actions;
  }
}
