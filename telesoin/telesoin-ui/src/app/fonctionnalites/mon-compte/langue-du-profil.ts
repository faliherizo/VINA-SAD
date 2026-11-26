import { ChangeDetectionStrategy, Component, inject } from '@angular/core';

import { CodeDeLangue, LANGUES_OFFERTES } from '../../noyau/langues';
import { LibellesDeLInterface, libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_LANGUE_DU_PROFIL } from './libelles-langue-du-profil';

/**
 * La langue de l'interface, retenue au profil de la personne (critère 1.2, ADR-0120).
 *
 * <p>Un groupe de boutons radio plutôt qu'une liste déroulante : deux langues se voient d'un coup d'œil.
 * Chaque langue est nommée et annoncée dans sa propre langue (WCAG 3.1.2) — c'est ainsi qu'on reconnaît la
 * sienne dans une interface qu'on ne lit pas.
 */
@Component({
  selector: 'ts-langue-du-profil',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <fieldset class="langues">
      <legend>{{ t('ecran.langue-du-profil.titre') }}</legend>
      <p class="explication" id="explication-langue">{{ t('ecran.langue-du-profil.explication') }}</p>
      @for (langue of langues; track langue.code) {
        <label class="langue" [attr.lang]="langue.code">
          <input
            type="radio"
            name="langue-du-profil"
            aria-describedby="explication-langue"
            [value]="langue.code"
            [checked]="libelles.langueChoisie() === langue.code"
            (change)="choisir(langue.code)"
          />
          {{ langue.nom }}
        </label>
      }
    </fieldset>
  `,
  styles: `
    .langues {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
      margin: 0;
      padding: 0;
      border: 0;
    }

    legend {
      font-weight: var(--ts-graisse-moyenne);
      padding: 0;
    }

    .explication {
      flex-basis: 100%;
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .langue {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-2);
      /* Cible confortable : l'écran sert aussi aux usagers. */
      min-height: 44px;
      cursor: pointer;
    }

    /* Cible d'au moins 24 px (WCAG 2.5.8), en plus de l'intitulé qui l'agrandit. */
    .langue input {
      width: 24px;
      height: 24px;
      margin: 0;
    }
  `,
})
export class LangueDuProfil {
  protected readonly t = libellesDeLEcran(LIBELLES_LANGUE_DU_PROFIL);
  protected readonly libelles = inject(LibellesDeLInterface);
  protected readonly langues = LANGUES_OFFERTES;

  protected choisir(langue: CodeDeLangue): void {
    void this.libelles.choisirLaLangue(langue);
  }
}
