import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';

import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_GRILLE_DE_L_AGENDA } from './libelles-grille-de-l-agenda';
import { Agenda as VueAgenda, Occurrence } from './service-planification';

/** Une colonne de la grille : un jour, ou, dans la vue Jour d'une équipe, « À assigner » puis un intervenant. */
export interface ColonneDeLAgenda {
  readonly cle: string;
  readonly titre: string;
  readonly precision: string;
  readonly aAssigner: boolean;
  readonly occurrences: readonly Occurrence[];
}

/**
 * La grille de l'agenda (US-575, maquette E09 ⑤; ADR-0181, note 8). Ce n'est pas un tableau de cellules vides :
 * chaque colonne est une région nommée (« inf.tremblay, 3 intervention(s), 2 h 15 prévue(s) ») qui tient une liste
 * ordonnée de boutons, chacun au nom complet — heures, usager, service, mode, priorité, état en mots. Vue Jour d'une
 * équipe : la colonne « À assigner » (bordure tiretée, « Non assignée » écrit), puis une colonne par intervenant;
 * sinon, une colonne par jour. Les colonnes passent à la ligne plutôt que de faire défiler la page de côté.
 */
@Component({
  selector: 'ts-grille-de-l-agenda',
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    :host {
      display: block;
      min-width: 0;
    }

    .colonnes {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(min(100%, 12.5rem), 1fr));
      gap: var(--ts-espace-3);
      align-items: start;
    }

    .colonne {
      min-width: 0;
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
    }

    .colonne--a-assigner {
      border: 2px dashed var(--ts-bordure-forte);
    }

    .colonne__titre {
      margin: 0 0 var(--ts-espace-2);
      font-size: var(--ts-taille-m);
      overflow-wrap: anywhere;
    }

    .colonne__precision {
      display: block;
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-normale);
      color: var(--ts-texte-attenue);
    }

    .blocs {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .bloc {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      gap: 2px;
      width: 100%;
      min-height: 44px;
      padding: var(--ts-espace-2) var(--ts-espace-3);
      border: 1px solid var(--ts-accent-contour);
      border-left: 4px solid var(--ts-accent);
      border-radius: var(--ts-rayon-s);
      background: var(--ts-accent-doux);
      color: var(--ts-texte);
      font: inherit;
      text-align: left;
      cursor: pointer;
      overflow-wrap: anywhere;
    }

    .bloc--non-assignee {
      border: 2px dashed var(--ts-bordure-forte);
      background: var(--ts-surface);
    }

    .bloc[data-statut='ANNULEE'] {
      background: var(--ts-surface-attenuee);
      border-left-style: double;
    }

    .bloc[data-statut='ANNULEE'] .bloc__heure,
    .bloc[data-statut='ANNULEE'] .bloc__usager {
      text-decoration: line-through;
    }

    .bloc[data-statut='DEPLACEE'] {
      border-left-style: dashed;
    }

    .bloc[aria-current='true'] {
      outline: 3px solid var(--ts-accent-fort);
      outline-offset: 1px;
    }

    .bloc:focus-visible {
      outline: 3px solid var(--ts-texte);
      outline-offset: 1px;
    }

    .bloc__heure,
    .bloc__usager {
      font-weight: var(--ts-graisse-forte);
    }

    .bloc__detail {
      font-size: var(--ts-taille-s);
    }

    .bloc__etat {
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-forte);
    }

    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }
  `,
  template: `
    <div class="colonnes" role="group"
         [attr.aria-label]="t('ecran.grille-de-l-agenda.grille', { colonne: t(parIntervenantDuJour() ? 'ecran.grille-de-l-agenda.par-intervenant' : 'ecran.grille-de-l-agenda.par-jour') })">
      @for (colonne of colonnes(); track colonne.cle; let rang = $index) {
        <section class="colonne" [class.colonne--a-assigner]="colonne.aAssigner"
                 [attr.aria-labelledby]="'colonne-de-l-agenda-' + rang">
          <h3 class="colonne__titre" [id]="'colonne-de-l-agenda-' + rang">
            {{ colonne.titre }}
            <span class="colonne__precision">{{ colonne.precision }}</span>
          </h3>
          @if (colonne.occurrences.length > 0) {
            <ol class="blocs" [attr.aria-label]="t('ecran.grille-de-l-agenda.interventions-de', { colonne: colonne.titre })">
              @for (occurrence of colonne.occurrences; track occurrence.identifiant) {
                <li>
                  <button type="button" class="bloc" [class.bloc--non-assignee]="estNonAssignee(occurrence)"
                          [attr.data-occurrence]="occurrence.identifiant" [attr.data-statut]="occurrence.statut"
                          [attr.aria-current]="occurrence.identifiant === choisie() ? 'true' : null"
                          (click)="choisir.emit(occurrence)">
                    <span class="bloc__heure">{{ occurrence.debut }}<span class="ts-lecteur-ecran"> {{ t('ecran.grille-de-l-agenda.a') }} </span><span aria-hidden="true">–</span>{{ occurrence.fin }}</span>
                    <span class="bloc__usager">{{ occurrence.usager?.nom ?? t('ecran.grille-de-l-agenda.sans-usager') }}</span>
                    <span class="bloc__detail">{{ occurrence.service.libelle }} · {{ occurrence.mode.libelle }} · {{ t('ecran.grille-de-l-agenda.priorite', { priorite: occurrence.priorite.libelle }) }}</span>
                    @for (etat of etatsDe(occurrence); track etat) {
                      <span class="bloc__etat">{{ etat }}</span>
                    }
                  </button>
                </li>
              }
            </ol>
          } @else {
            <p class="vide">{{ t('ecran.grille-de-l-agenda.aucune-intervention') }}</p>
          }
        </section>
      }
    </div>
  `,
})
export class GrilleDeLAgenda {
  protected readonly t = libellesDeLEcran(LIBELLES_GRILLE_DE_L_AGENDA);

  readonly agenda = input.required<VueAgenda>();
  /** Les membres de l'équipe affichée : chacun a sa colonne dans la vue Jour, même sans intervention. */
  readonly membres = input<readonly string[]>([]);
  /** Vue d'une équipe : sur un seul jour, une colonne par intervenant. */
  readonly parIntervenant = input(false);
  /** L'identifiant de l'occurrence ouverte dans le panneau. */
  readonly choisie = input<string | null>(null);
  readonly choisir = output<Occurrence>();

  protected readonly parIntervenantDuJour = computed(() => this.parIntervenant() && this.agenda().jours.length === 1);

  readonly colonnes = computed<readonly ColonneDeLAgenda[]>(() => {
    const agenda = this.agenda();
    if (!this.parIntervenantDuJour()) {
      return agenda.jours.map((jour) => ({
        cle: jour.date, titre: jour.libelle, aAssigner: false, occurrences: jour.occurrences,
        precision: this.t('ecran.grille-de-l-agenda.interventions', { nombre: jour.occurrences.length }),
      }));
    }
    const occurrences = agenda.jours[0].occurrences;
    const intervenants = [...new Set([
      ...this.membres(), ...occurrences.flatMap((occurrence) => occurrence.participants.map((un) => un.intervenant)),
    ])].sort();
    return [
      this.colonne('', this.t('ecran.grille-de-l-agenda.a-assigner'), occurrences.filter((occurrence) => occurrence.participants.length === 0)),
      ...intervenants.map((intervenant) => this.colonne(intervenant, intervenant, occurrences.filter((occurrence) =>
        occurrence.participants.some((participant) => participant.intervenant === intervenant)))),
    ];
  });

  protected estNonAssignee(occurrence: Occurrence): boolean {
    return occurrence.participants.length === 0 && occurrence.statut !== 'ANNULEE';
  }

  /** L'état en mots : la couleur, le tireté ou le trait barré ne font que le redoubler. */
  protected etatsDe(occurrence: Occurrence): readonly string[] {
    const etats: string[] = [];
    if (occurrence.statut !== 'PREVUE') {
      etats.push(occurrence.motifAnnulation ? `${occurrence.libelleStatut} : ${occurrence.motifAnnulation}` : occurrence.libelleStatut);
    }
    if (this.estNonAssignee(occurrence)) {
      etats.push(this.t('ecran.grille-de-l-agenda.non-assignee'));
    }
    if (occurrence.participants.some((participant) => participant.motifDAcceptation)) {
      etats.push(this.t('ecran.grille-de-l-agenda.avertissement-accepte'));
    }
    if (occurrence.consignes?.length) {
      etats.push(this.t('ecran.grille-de-l-agenda.consigne'));
    }
    return etats;
  }

  private colonne(cle: string, titre: string, occurrences: readonly Occurrence[]): ColonneDeLAgenda {
    const minutes = occurrences.filter((occurrence) => occurrence.statut !== 'ANNULEE')
      .reduce((total, occurrence) => total + occurrence.dureeMinutes, 0);
    const duree = this.t('ecran.grille-de-l-agenda.duree', {
      heures: Math.floor(minutes / 60), minutes: String(minutes % 60).padStart(2, '0'),
    });
    return {
      cle: cle || 'a-assigner', titre, aAssigner: cle === '', occurrences,
      precision: this.t('ecran.grille-de-l-agenda.heures-prevues', { nombre: occurrences.length, duree }),
    };
  }
}
