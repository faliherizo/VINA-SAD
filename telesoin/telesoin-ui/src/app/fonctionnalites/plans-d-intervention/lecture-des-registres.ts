import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';

import { DateRegionale } from '../../noyau/formats-regionaux';
import { LibellesDeLInterface, libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_LECTURE_DES_REGISTRES } from './libelles-lecture-des-registres';
import { GabaritDePlan, InscriptionLue, SectionDuGabarit, selonLaLangue } from './service-gabarits-de-plan';

/**
 * Les rubriques en registre d'une version de plan, à la lecture (Devis 4.2, ADR-0142) : chaque rubrique du gabarit
 * dans son ordre, chaque inscription avec son numéro, sa date, son paraphe, ses champs et sa clôture — « ouverte »
 * ou « Résolu / satisfait le … » dit en mots, jamais par la couleur seule.
 */
@Component({
  selector: 'ts-lecture-des-registres',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale],
  template: `
    @for (section of registres(); track section.code) {
      <section class="rubrique" [attr.aria-labelledby]="'lecture-' + section.code">
        <h4 [id]="'lecture-' + section.code">{{ selon(section.libelle, section.libelleAnglais) }}</h4>
        <ol class="inscriptions">
          @for (inscription of de(section); track inscription.cle) {
            <li class="inscription">
              <p class="inscription__titre">{{ t('ecran.lecture-des-registres.numero', { numero: inscription.numero }) }}</p>
              <dl class="proprietes">
                <dt>{{ t('ecran.lecture-des-registres.inscrite') }}</dt>
                <dd>{{ t('ecran.lecture-des-registres.le-par', { le: (inscription.inscriteLe | date: 'mediumDate'), par: inscription.initiales }) }}</dd>
                @for (champ of section.champs; track champ.code) {
                  @if (inscription.valeurs[champ.code]) {
                    <dt>{{ selon(champ.libelle, champ.libelleAnglais) }}</dt>
                    <dd>{{ inscription.valeurs[champ.code] }}</dd>
                  }
                }
                @if (section.cloture) {
                  <dt>{{ selon(section.cloture, section.clotureAnglais) }}</dt>
                  <dd>{{ inscription.closeLe ? t('ecran.lecture-des-registres.le-par', { le: (inscription.closeLe | date: 'mediumDate'), par: inscription.closePar ?? '' }) : t('ecran.lecture-des-registres.ouverte') }}</dd>
                }
              </dl>
            </li>
          } @empty {
            <li class="meta">{{ t('ecran.lecture-des-registres.aucune-inscription') }}</li>
          }
        </ol>
      </section>
    }
  `,
  styles: `
    :host {
      display: grid;
      gap: var(--ts-espace-3);
      min-width: 0;
    }
    .rubrique {
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
    }
    h4 {
      margin: 0 0 var(--ts-espace-2);
      overflow-wrap: anywhere;
    }
    .inscriptions {
      list-style: none;
      margin: 0;
      padding: 0;
      display: grid;
      gap: var(--ts-espace-2);
    }
    .inscription {
      padding-top: var(--ts-espace-2);
      border-top: 1px solid var(--ts-bordure);
      min-width: 0;
    }
    .inscription__titre {
      margin: 0 0 var(--ts-espace-1);
      font-weight: var(--ts-graisse-moyenne);
    }
    .proprietes {
      display: grid;
      grid-template-columns: minmax(0, max-content) minmax(0, 1fr);
      gap: var(--ts-espace-1) var(--ts-espace-3);
      margin: 0;
      font-size: var(--ts-taille-s);
    }
    .proprietes dt {
      font-weight: var(--ts-graisse-moyenne);
    }
    .proprietes dd {
      margin: 0;
      overflow-wrap: anywhere;
      white-space: pre-line;
    }
    .meta {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }
  `,
})
export class LectureDesRegistres {
  protected readonly t = libellesDeLEcran(LIBELLES_LECTURE_DES_REGISTRES);
  private readonly langue = inject(LibellesDeLInterface).langueServie;

  readonly gabarit = input.required<GabaritDePlan>();
  readonly inscriptions = input<readonly InscriptionLue[] | undefined>([]);

  protected readonly registres = computed(() =>
    this.gabarit().sections.filter((section) => section.nature === 'REGISTRE'));

  protected selon(francais: string, anglais?: string | null): string {
    return selonLaLangue(this.langue(), francais, anglais);
  }

  protected de(section: SectionDuGabarit): readonly InscriptionLue[] {
    return (this.inscriptions() ?? []).filter((inscription) => inscription.section === section.code);
  }
}
