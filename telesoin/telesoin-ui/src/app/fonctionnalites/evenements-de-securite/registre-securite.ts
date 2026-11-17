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

const LIBELLES_D_ACTION: Readonly<Record<ActionSurEvenement, string>> = {
  signaler: 'Signaler à l’organisme',
  mesure: 'Consigner une mesure',
  'compte-rendu': 'Rendre compte d’une mesure',
  preuve: 'Consigner une preuve',
  complement: 'Ajouter un complément',
  rapport: 'Produire le rapport',
  observation: 'Ajouter une observation',
};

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
                Signalé {{ ecart(evenement) }} après la prise de connaissance.
              </p>
            } @else {
              <p class="ts-avis ts-avis--avertissement">
                <strong>Non signalé à l’organisme</strong> — {{ ecart(evenement) }} depuis la prise de connaissance.
                Le contrat exige un signalement immédiat (10.23.05 b).
              </p>
            }
            <p class="attenue">
              {{ evenement.origine === 'DETECTION' ? 'Issu d’une détection qualifiée' : 'Saisi par l’exploitation' }}
              · connu le {{ evenement.priseDeConnaissance | date: 'medium' }}
              · ouvert par {{ evenement.ouvertPar }} le {{ evenement.ouvertA | date: 'medium' }}
            </p>

            @if (evenement.signalement; as signalement) {
              <dl class="rubriques" [attr.aria-label]="'Signalement — ' + evenement.titre">
                <dt>i) Renseignements visés</dt>
                <dd>{{ signalement.renseignementsVises ?? 'Non connus : ' + signalement.raisonSiInconnus }}</dd>
                <dt>ii) Circonstances</dt>
                <dd>
                  {{ signalement.circonstances }}
                  <span class="attenue">— cause : {{ signalement.cause ?? 'non encore établie' }}</span>
                </dd>
                <dt>iii) Date ou période</dt>
                <dd>
                  {{ signalement.survenuDu | date: 'longDate' }}
                  @if (signalement.survenuAu) { au {{ signalement.survenuAu | date: 'longDate' }} }
                  @if (signalement.periodeApproximative) { (approximation) }
                </dd>
                <dt>iv) Prise de connaissance</dt>
                <dd>{{ evenement.priseDeConnaissance | date: 'medium' }}</dd>
                <dt>v) Personnes concernées</dt>
                <dd>
                  {{ signalement.personnes }}, dont {{ signalement.personnesAuQuebec }} au Québec
                  @if (signalement.nombresApproximatifs) { (approximation) }
                </dd>
                <dt>vi) Mesures</dt>
                <dd>{{ mesures(evenement) }}</dd>
              </dl>
              <p class="attenue">Signalé par {{ signalement.signalePar }} le {{ signalement.signaleA | date: 'medium' }}</p>
            }

            @if (evenement.inscriptions.length > 0) {
              <h4 class="sous-titre">Suites ({{ evenement.inscriptions.length }})</h4>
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
              <h4 class="sous-titre">Rapport post-événement (10.23.05 c)</h4>
              <dl class="rubriques">
                <dt>i) Causes</dt>
                <dd>{{ rapport.causes }}</dd>
                <dt>ii) Actions entreprises</dt>
                <dd>{{ rapport.actions }}</dd>
                <dt>iii) Mesures contre la récurrence</dt>
                <dd>{{ rapport.mesuresDePrevention }}</dd>
              </dl>
              <p class="attenue">Produit par {{ rapport.produitPar }} le {{ rapport.produitA | date: 'medium' }}</p>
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
        <li class="attenue">Aucun événement de sécurité inscrit.</li>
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
  readonly evenements = input.required<readonly VueEvenementDeSecurite[]>();
  readonly libelle = input.required<string>();
  /** L'exploitation tient le registre; l'établissement le lit et y observe. */
  readonly exploitation = input(false);
  readonly action = output<DemandeDAction>();

  protected etape(evenement: VueEvenementDeSecurite): string {
    return ETAPES[evenement.etape];
  }

  protected ecart(evenement: VueEvenementDeSecurite): string {
    return formaterEcart(evenement.ecartDeSignalementSecondes);
  }

  protected nature(inscription: VueInscription): string {
    return NATURES[inscription.nature];
  }

  protected precision(inscription: VueInscription): string {
    switch (inscription.nature) {
      case 'MESURE':
        return `${inscription.precision === 'PRISE' ? 'prise le' : 'envisagée pour le'} ${inscription.date ?? ''}`;
      case 'COMPLEMENT':
        return libelleDeRubrique(inscription.precision);
      case 'PREUVE':
        return `conservée : ${inscription.precision ?? ''}`;
      default:
        return '';
    }
  }

  protected mesures(evenement: VueEvenementDeSecurite): string {
    const mesures = evenement.inscriptions.filter((inscription) => inscription.nature === 'MESURE');
    return mesures.length === 0
      ? 'Aucune mesure inscrite pour l’instant.'
      : mesures.map((mesure) => `${mesure.texte} (${this.precision(mesure)})`).join(' · ');
  }

  protected libelleDAction(cle: ActionSurEvenement): string {
    return LIBELLES_D_ACTION[cle];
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
