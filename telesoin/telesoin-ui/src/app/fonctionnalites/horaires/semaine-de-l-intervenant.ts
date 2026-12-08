import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

import {
  HAUTEUR_MINIMALE_DE_LECTURE,
  PIXELS_PAR_HEURE,
  PlageAPlacer,
  Placement,
  bornesDe,
  couvreLaJournee,
  hauteurDe,
  placer,
  reperesDHeure,
} from '../../partage/calendrier';
import { STYLES_DU_CALENDRIER } from '../../partage/styles-du-calendrier';
import { Jour, periodesEnClair } from './service-horaires';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SEMAINE_DE_L_INTERVENANT } from './libelles-semaine-de-l-intervenant';

/** Une plage du calendrier d'un jour : une période disponible, ou une absence. */
interface PlageDuJour extends PlageAPlacer {
  readonly absence: boolean;
  /** Avec ses heures, pour la rangée « Toute la journée »; sans, sur la grille où l'heure est déjà écrite. */
  readonly libelle: string;
  readonly libelleCourt: string;
}

/**
 * La semaine d'un intervenant en calendrier (critère 5.1, ADR-0033; ADR-0199) : au large, une grille horaire où
 * chaque période disponible et chaque absence se placent à leur heure, les absences d'une journée entière dans la
 * rangée « Toute la journée »; à l'étroit, un jour sous l'autre. Chaque jour dit son statut en toutes lettres et ses
 * heures disponibles; les heures sont celles du fuseau de l'établissement.
 */
@Component({
  selector: 'ts-semaine-de-l-intervenant',
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: [
    STYLES_DU_CALENDRIER,
    `
      .calendrier__heure,
      .calendrier__principal {
        display: block;
      }
    `,
  ],
  template: `
    <div class="calendrier">
      <div class="calendrier__defilement">
        <ol class="calendrier__grille" [attr.aria-label]="libelle() ?? t('ecran.semaine-de-l-intervenant.jours-de-la-semaine')"
            [style.--colonnes]="jours().length" [style.--hauteur]="hauteur() + 'px'"
            [style.--pixels-par-heure]="pixelsParHeure + 'px'">
          <li class="calendrier__gouttiere" aria-hidden="true">
            @for (repere of reperes(); track repere.libelle) {
              <span class="calendrier__repere" [style.--haut]="repere.haut + 'px'">{{ repere.libelle }}</span>
            }
          </li>
          @for (jour of jours(); track jour.date) {
            <li class="calendrier__colonne" [attr.data-statut]="jour.statut">
              <div class="calendrier__entete">
                <h3 class="calendrier__titre">
                  {{ jour.libelle }}
                  <span class="calendrier__precision">{{ jour.libelleStatut }}</span>&ngsp;
                  <span class="calendrier__precision calendrier__redondant">{{ t('ecran.semaine-de-l-intervenant.heures-disponibles', { heures: heures(jour) }) }}</span>
                </h3>
              </div>
              <ul class="calendrier__entiere">
                @for (plage of entieres(jour); track plage.cle) {
                  <li class="calendrier__plage calendrier__plage--absence">
                    <span class="calendrier__principal">{{ plage.libelle }}</span>
                  </li>
                }
              </ul>
              <ul class="calendrier__plages">
                @for (plage of placees(jour); track plage.cle) {
                  @let place = placementDe(jour.date, plage.cle);
                  <li [style.--haut]="place.haut + 'px'" [style.--hauteur-plage]="place.hauteur + 'px'"
                      [style.--voie]="place.voie" [style.--voies]="place.voies">
                    <div class="calendrier__plage" [class.calendrier__plage--absence]="plage.absence"
                         [class.calendrier__plage--breve]="place.hauteur < 44">
                      <span class="calendrier__heure">{{ plage.debut }}<span aria-hidden="true"> – </span><span class="ts-lecteur-ecran"> {{ t('ecran.semaine-de-l-intervenant.a') }} </span>{{ plage.fin }}</span>&ngsp;
                      <span class="calendrier__principal">{{ plage.libelleCourt }}</span>
                    </div>
                  </li>
                }
              </ul>
            </li>
          }
        </ol>
      </div>
    </div>
  `,
})
export class SemaineDeLIntervenant {
  protected readonly t = libellesDeLEcran(LIBELLES_SEMAINE_DE_L_INTERVENANT);
  readonly jours = input.required<readonly Jour[]>();
  readonly libelle = input<string>();

  protected readonly pixelsParHeure = PIXELS_PAR_HEURE;

  private readonly plages = computed(() => new Map(this.jours().map((jour) => [jour.date, this.plagesDu(jour)])));
  private readonly bornes = computed(() => bornesDe([...this.plages().values()].flat()));
  protected readonly hauteur = computed(() => hauteurDe(this.bornes()));
  protected readonly reperes = computed(() => reperesDHeure(this.bornes()));
  private readonly placements = computed(() =>
    new Map([...this.plages()].map(([date, plages]) => [date, placer(plages, this.bornes(), HAUTEUR_MINIMALE_DE_LECTURE)])));

  protected heures(jour: Jour): string {
    return periodesEnClair(jour.disponibles);
  }

  protected entieres(jour: Jour): readonly PlageDuJour[] {
    return (this.plages().get(jour.date) ?? []).filter(couvreLaJournee);
  }

  protected placees(jour: Jour): readonly PlageDuJour[] {
    return (this.plages().get(jour.date) ?? []).filter((plage) => !couvreLaJournee(plage));
  }

  protected placementDe(date: string, cle: string): Placement {
    return this.placements().get(date)?.get(cle) ?? { haut: 0, hauteur: 44, voie: 0, voies: 1 };
  }

  /** Dans l'ordre de la journée : à l'étroit, c'est l'ordre de lecture. */
  private plagesDu(jour: Jour): readonly PlageDuJour[] {
    const plages: PlageDuJour[] = [
      ...jour.disponibles.map((periode, rang) => ({
        cle: `disponible-${rang}`, debut: periode.debut, fin: periode.fin, absence: false,
        libelle: this.t('ecran.semaine-de-l-intervenant.disponible'),
        libelleCourt: this.t('ecran.semaine-de-l-intervenant.disponible'),
      })),
      ...jour.absences.map((absence, rang) => ({
        cle: `absence-${rang}`, debut: absence.debut, fin: absence.fin, absence: true,
        libelle: this.t('ecran.semaine-de-l-intervenant.absence', { type: absence.type, debut: absence.debut, fin: absence.fin }),
        libelleCourt: this.t('ecran.semaine-de-l-intervenant.absence-courte', { type: absence.type }),
      })),
    ];
    return plages.sort((a, b) => a.debut.localeCompare(b.debut));
  }
}
