import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { DateRegionale } from '../../noyau/formats-regionaux';
import { LibellesDeLInterface, libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_REGISTRES_DU_PLAN } from './libelles-registres-du-plan';
import {
  ChampDuGabarit,
  GabaritDePlan,
  InscriptionSaisie,
  SectionDuGabarit,
  inscriptionVierge,
  selonLaLangue,
} from './service-gabarits-de-plan';

/**
 * Les rubriques en registre d'un plan normé, à la saisie (Devis 4.2, ADR-0142) : pour chaque rubrique du gabarit,
 * dans son ordre, les inscriptions des versions précédentes — relues, closes au besoin par une date et un paraphe —
 * et les inscriptions nouvelles, dont chaque champ suit la nature et l'obligation du gabarit.
 *
 * <p>Une inscription reprise ne se réécrit pas : ses valeurs se lisent, seule sa clôture se saisit. Le numéro d'une
 * inscription nouvelle est donné par le serveur. Tout est dans le flux du formulaire, sans rien recouvrir.
 */
@Component({
  selector: 'ts-registres-du-plan',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, FormsModule],
  template: `
    @for (section of registres(); track section.code) {
      <fieldset class="rubrique">
        <legend>{{ libelleDeSection(section) }}</legend>
        @for (inscription of de(section); track $index; let rang = $index) {
          <div class="inscription" role="group" [attr.aria-label]="titre(section, inscription)">
            <p class="inscription__titre">{{ titre(section, inscription) }}</p>
            @if (inscription.cle) {
              <dl class="proprietes">
                <dt>{{ t('ecran.registres-du-plan.inscrite') }}</dt>
                <dd>{{ t('ecran.registres-du-plan.le-par', { le: (inscription.inscriteLe | date: 'mediumDate'), par: inscription.initiales }) }}</dd>
                @for (champ of section.champs; track champ.code) {
                  @if (inscription.valeurs[champ.code]) {
                    <dt>{{ libelle(champ) }}</dt>
                    <dd>{{ inscription.valeurs[champ.code] }}</dd>
                  }
                }
                @if (inscription.closeAvant) {
                  <dt>{{ cloture(section) }}</dt>
                  <dd>{{ t('ecran.registres-du-plan.le-par', { le: (inscription.closeLe | date: 'mediumDate'), par: inscription.closePar }) }}</dd>
                }
              </dl>
            } @else {
              <div class="grille">
                <div class="champ">
                  <label [for]="id(section, rang, 'le')">{{ t('ecran.registres-du-plan.date-d-inscription') }}</label>
                  <input [id]="id(section, rang, 'le')" type="date" class="ts-champ__controle" required
                         [name]="id(section, rang, 'le')" [(ngModel)]="inscription.inscriteLe" />
                </div>
                <div class="champ">
                  <label [for]="id(section, rang, 'initiales')">{{ t('ecran.registres-du-plan.initiales') }}</label>
                  <input [id]="id(section, rang, 'initiales')" class="ts-champ__controle" required maxlength="8"
                         autocomplete="off" [name]="id(section, rang, 'initiales')"
                         [(ngModel)]="inscription.initiales" />
                </div>
                @for (champ of section.champs; track champ.code) {
                  <div class="champ">
                    <label [for]="id(section, rang, champ.code)">{{ libelleSaisi(champ) }}</label>
                    @if (champ.nature === 'TEXTE') {
                      <textarea [id]="id(section, rang, champ.code)" class="ts-champ__controle" rows="2"
                                maxlength="1000" [required]="champ.obligatoire" [name]="id(section, rang, champ.code)"
                                [(ngModel)]="inscription.valeurs[champ.code]"></textarea>
                    } @else if (champ.nature === 'DATE') {
                      <input [id]="id(section, rang, champ.code)" class="ts-champ__controle" type="date"
                             [required]="champ.obligatoire" [name]="id(section, rang, champ.code)"
                             [(ngModel)]="inscription.valeurs[champ.code]" />
                    } @else {
                      <input [id]="id(section, rang, champ.code)" class="ts-champ__controle" type="time"
                             [required]="champ.obligatoire" [name]="id(section, rang, champ.code)"
                             [(ngModel)]="inscription.valeurs[champ.code]" />
                    }
                  </div>
                }
              </div>
            }
            @if (section.cloture && !inscription.closeAvant) {
              <div class="grille">
                <div class="champ">
                  <label [for]="id(section, rang, 'close-le')">{{ t('ecran.registres-du-plan.date-de-cloture', { cloture: cloture(section) }) }}</label>
                  <input [id]="id(section, rang, 'close-le')" type="date" class="ts-champ__controle"
                         [name]="id(section, rang, 'close-le')" [(ngModel)]="inscription.closeLe" />
                </div>
                @if (inscription.closeLe) {
                  <div class="champ">
                    <label [for]="id(section, rang, 'close-par')">{{ t('ecran.registres-du-plan.initiales-de-cloture') }}</label>
                    <input [id]="id(section, rang, 'close-par')" class="ts-champ__controle" required maxlength="8"
                           autocomplete="off" [name]="id(section, rang, 'close-par')"
                           [(ngModel)]="inscription.closePar" />
                  </div>
                }
              </div>
            }
            @if (!inscription.cle) {
              <button type="button" class="ts-bouton ts-bouton--discret"
                      [attr.aria-label]="t('ecran.registres-du-plan.retirer-l-inscription', { titre: titre(section, inscription) })"
                      (click)="retirer(inscription)">
                {{ t('ecran.registres-du-plan.retirer') }}
              </button>
            }
          </div>
        } @empty {
          <p class="meta">{{ t('ecran.registres-du-plan.aucune-inscription') }}</p>
        }
        <button type="button" class="ts-bouton ts-bouton--discret" (click)="ajouter(section)">
          {{ t('ecran.registres-du-plan.ajouter', { section: selon(section.libelle, section.libelleAnglais) }) }}
        </button>
      </fieldset>
    }
  `,
  styles: `
    :host {
      display: grid;
      gap: var(--ts-espace-3);
      min-width: 0;
    }
    .rubrique {
      display: grid;
      gap: var(--ts-espace-3);
      margin: 0;
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
    }
    .rubrique legend {
      padding: 0 var(--ts-espace-1);
      font-weight: var(--ts-graisse-forte);
      overflow-wrap: anywhere;
    }
    .inscription {
      display: grid;
      gap: var(--ts-espace-2);
      padding-top: var(--ts-espace-2);
      border-top: 1px solid var(--ts-bordure);
      min-width: 0;
    }
    .inscription__titre {
      margin: 0;
      font-weight: var(--ts-graisse-moyenne);
      overflow-wrap: anywhere;
    }
    .grille {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(100%, 14rem), 1fr));
      gap: var(--ts-espace-3);
      min-width: 0;
    }
    .champ {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      min-width: 0;
    }
    .champ > label {
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }
    .champ .ts-champ__controle {
      min-height: 44px;
      box-sizing: border-box;
      inline-size: 100%;
      max-inline-size: 100%;
      min-inline-size: 0;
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
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }
    button {
      min-height: 44px;
      justify-self: start;
      max-width: 100%;
      white-space: normal;
    }
  `,
})
export class RegistresDuPlan {
  protected readonly t = libellesDeLEcran(LIBELLES_REGISTRES_DU_PLAN);
  private readonly langue = inject(LibellesDeLInterface).langueServie;

  readonly gabarit = input.required<GabaritDePlan>();
  /** Les inscriptions du formulaire, tenues par l'écran du plan, que ce composant complète sur place. */
  readonly inscriptions = input.required<InscriptionSaisie[]>();
  /** La date proposée pour une inscription nouvelle : celle de l'entrée en vigueur de la version. */
  readonly jour = input('');

  /** Change à chaque ajout ou retrait, pour que la liste se relise (les inscriptions sont modifiées sur place). */
  private readonly revision = signal(0);
  protected readonly registres = computed(() =>
    this.gabarit().sections.filter((section) => section.nature === 'REGISTRE'));

  protected selon(francais: string, anglais?: string | null): string {
    return selonLaLangue(this.langue(), francais, anglais);
  }

  protected de(section: SectionDuGabarit): InscriptionSaisie[] {
    this.revision();
    return this.inscriptions().filter((inscription) => inscription.section === section.code);
  }

  protected libelleDeSection(section: SectionDuGabarit): string {
    const libelle = this.selon(section.libelle, section.libelleAnglais);
    return section.obligatoire ? this.t('ecran.registres-du-plan.section-obligatoire', { libelle }) : libelle;
  }

  protected libelle(champ: ChampDuGabarit): string {
    return this.selon(champ.libelle, champ.libelleAnglais);
  }

  protected libelleSaisi(champ: ChampDuGabarit): string {
    return champ.obligatoire ? this.libelle(champ)
      : this.t('ecran.registres-du-plan.facultatif', { libelle: this.libelle(champ) });
  }

  protected cloture(section: SectionDuGabarit): string {
    return this.selon(section.cloture ?? '', section.clotureAnglais);
  }

  protected titre(section: SectionDuGabarit, inscription: InscriptionSaisie): string {
    const rubrique = this.selon(section.libelle, section.libelleAnglais);
    return inscription.numero
      ? this.t('ecran.registres-du-plan.inscription-numero', { rubrique, numero: inscription.numero })
      : this.t('ecran.registres-du-plan.inscription-nouvelle', { rubrique });
  }

  protected id(section: SectionDuGabarit, rang: number, champ: string): string {
    return `registre-${section.code}-${rang}-${champ}`;
  }

  protected ajouter(section: SectionDuGabarit): void {
    this.inscriptions().push(inscriptionVierge(section.code, this.jour()));
    this.revision.update((valeur) => valeur + 1);
  }

  protected retirer(inscription: InscriptionSaisie): void {
    const liste = this.inscriptions();
    liste.splice(liste.indexOf(inscription), 1);
    this.revision.update((valeur) => valeur + 1);
  }
}
