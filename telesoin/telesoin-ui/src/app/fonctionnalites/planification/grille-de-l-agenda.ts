import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';

import { libellesDeLEcran } from '../../noyau/libelles';
import {
  PIXELS_PAR_HEURE,
  Placement,
  bornesDe,
  hauteurDe,
  placer,
  reperesDHeure,
} from '../../partage/calendrier';
import { STYLES_DU_CALENDRIER } from '../../partage/styles-du-calendrier';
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
 * La grille de l'agenda en calendrier (US-575, maquette E09 ⑤; ADR-0181 note 8; ADR-0199) : au large, une grille
 * horaire — les heures en gouttière, chaque intervention placée à son heure, côte à côte quand elles se chevauchent;
 * à l'étroit, un jour sous l'autre. Ce n'est pas un tableau de cellules vides :
 * chaque colonne est une région nommée (« inf.tremblay, 3 intervention(s), 2 h 15 prévue(s) ») qui tient une liste
 * ordonnée de boutons, chacun au nom complet — heures, usager, service, mode, priorité, état en mots. Vue Jour d'une
 * équipe : la colonne « À assigner » (bordure tiretée, « Non assignée » écrit), puis une colonne par intervenant;
 * sinon, une colonne par jour. Les colonnes passent à la ligne plutôt que de faire défiler la page de côté.
 */
/** Largeur minimale d'une voie quand des interventions se chevauchent : un nom courant y tient sur une ligne. */
const LARGEUR_D_UNE_VOIE_EN_REM = 7.5;
/** Largeur minimale de toute colonne : son titre et son décompte y tiennent sans déborder sur la voisine. */
const LARGEUR_MINIMALE_D_UNE_COLONNE_EN_REM = 7;
/** Au-delà de six voies côte à côte, la colonne ne s'élargit plus. */
const VOIES_ELARGIES_AU_PLUS = 6;

@Component({
  selector: 'ts-grille-de-l-agenda',
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: [
    STYLES_DU_CALENDRIER,
    `
      :host {
        display: block;
        min-width: 0;
      }

      .calendrier__heure,
      .calendrier__principal {
        display: block;
      }

      .calendrier__plage[data-statut='DEPLACEE'] {
        border-left-style: dashed;
      }
    `,
  ],
  template: `
    <div class="calendrier">
      <div class="calendrier__defilement" role="group"
           [attr.aria-label]="t('ecran.grille-de-l-agenda.grille', { colonne: t(parIntervenantDuJour() ? 'ecran.grille-de-l-agenda.par-intervenant' : 'ecran.grille-de-l-agenda.par-jour') })">
        <div class="calendrier__grille" [style.--colonnes]="colonnes().length" [style.--hauteur]="hauteur() + 'px'"
             [style.--pixels-par-heure]="pixelsParHeure + 'px'" [style.--gabarit]="gabarit()">
          <div class="calendrier__gouttiere" aria-hidden="true">
            @for (repere of reperes(); track repere.libelle) {
              <span class="calendrier__repere" [style.--haut]="repere.haut + 'px'">{{ repere.libelle }}</span>
            }
          </div>
          @for (colonne of colonnes(); track colonne.cle; let rang = $index) {
            <section class="calendrier__colonne" [class.calendrier__colonne--tiretee]="colonne.aAssigner"
                     [attr.aria-labelledby]="'colonne-de-l-agenda-' + rang">
              <div class="calendrier__entete">
                <h3 class="calendrier__titre" [id]="'colonne-de-l-agenda-' + rang">
                  {{ colonne.titre }}
                  <span class="calendrier__precision">{{ colonne.precision }}</span>
                </h3>
              </div>
              <div class="calendrier__entiere"></div>
              <ol class="calendrier__plages" [attr.aria-hidden]="colonne.occurrences.length === 0 ? 'true' : null" [attr.aria-label]="t('ecran.grille-de-l-agenda.interventions-de', { colonne: colonne.titre })">
                @for (occurrence of colonne.occurrences; track occurrence.identifiant) {
                  @let place = placementDe(colonne.cle, occurrence.identifiant);
                  <li [style.--haut]="place.haut + 'px'" [style.--hauteur-plage]="place.hauteur + 'px'"
                      [style.--voie]="place.voie" [style.--voies]="place.voies">
                    <button type="button" class="calendrier__plage"
                            [class.calendrier__plage--tiretee]="estNonAssignee(occurrence)"
                            [class.calendrier__plage--barree]="occurrence.statut === 'ANNULEE'"
                            [attr.data-occurrence]="occurrence.identifiant" [attr.data-statut]="occurrence.statut"
                            [attr.aria-current]="occurrence.identifiant === choisie() ? 'true' : null"
                            (click)="choisir.emit(occurrence)">
                      <span class="calendrier__heure">{{ occurrence.debut }}<span class="ts-lecteur-ecran"> {{ t('ecran.grille-de-l-agenda.a') }} </span><span aria-hidden="true">–</span>{{ occurrence.fin }}</span>&ngsp;
                      <span class="calendrier__principal">{{ occurrence.usager?.nom ?? t('ecran.grille-de-l-agenda.sans-usager') }}</span>&ngsp;
                      <span class="calendrier__secondaire">{{ occurrence.service.libelle }} · {{ occurrence.mode.libelle }} · {{ t('ecran.grille-de-l-agenda.priorite', { priorite: occurrence.priorite.libelle }) }}</span>
                      @for (etat of etatsDe(occurrence); track etat) {
                        <span class="calendrier__secondaire calendrier__etat">{{ etat }}</span>
                      }
                    </button>
                  </li>
                }
              </ol>
              @if (colonne.occurrences.length === 0) {
                <p class="calendrier__vide">{{ t('ecran.grille-de-l-agenda.aucune-intervention') }}</p>
              }
            </section>
          }
        </div>
      </div>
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

  protected readonly pixelsParHeure = PIXELS_PAR_HEURE;

  /** Une seule plage horaire pour toutes les colonnes : les heures s'alignent d'un jour à l'autre. */
  private readonly bornes = computed(() => bornesDe(this.colonnes().flatMap((colonne) =>
    colonne.occurrences.map((occurrence) => ({ cle: occurrence.identifiant, debut: occurrence.debut, fin: occurrence.fin })))));

  protected readonly hauteur = computed(() => hauteurDe(this.bornes()));
  protected readonly reperes = computed(() => reperesDHeure(this.bornes()));

  private readonly placements = computed(() => new Map(this.colonnes().map((colonne) => [colonne.cle, placer(
    colonne.occurrences.map((occurrence) => ({ cle: occurrence.identifiant, debut: occurrence.debut, fin: occurrence.fin })),
    this.bornes(),
  )])));

  /**
   * Largeur minimale de chaque colonne (ADR-0199) : 7,5 rem par voie, pour qu'un nom tienne dans un bloc posé à côté
   * d'un autre, et 7 rem pour toute colonne — sans ce plancher, une journée chargée prenait toute la place et les
   * autres, réduites à rien, empilaient leurs en-têtes les uns sur les autres. L'élargissement s'arrête à six voies :
   * au-delà, les blocs se partagent la colonne et se lisent au focus et au panneau, plutôt que d'étirer la grille sur
   * plusieurs écrans. Quand la place manque, le calendrier défile de côté en lui-même; la page, jamais.
   */
  protected readonly gabarit = computed(() => {
    return this.colonnes().map((colonne) => {
      const voies = Math.max(1, ...[...(this.placements().get(colonne.cle)?.values() ?? [])].map((place) => place.voies));
      const minimum = voies > 1 ? Math.min(voies, VOIES_ELARGIES_AU_PLUS) * LARGEUR_D_UNE_VOIE_EN_REM : 0;
      return `minmax(${Math.max(LARGEUR_MINIMALE_D_UNE_COLONNE_EN_REM, minimum)}rem, 1fr)`;
    }).join(' ');
  });

  protected placementDe(colonne: string, occurrence: string): Placement {
    return this.placements().get(colonne)?.get(occurrence) ?? { haut: 0, hauteur: 44, voie: 0, voies: 1 };
  }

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
