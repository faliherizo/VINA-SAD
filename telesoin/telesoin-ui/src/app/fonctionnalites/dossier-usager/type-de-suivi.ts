import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';
import { LIBELLES_TYPE_DE_SUIVI } from './libelles-type-de-suivi';

type Type = 'COURT_TERME' | 'LONG_TERME';

interface DeclarationDuType {
  readonly type: Type;
  readonly finPrevue?: string | null;
  readonly motif?: string | null;
  readonly auteur: string;
  readonly decideeLe: string;
}

/** Le type en vigueur de l'épisode ouvert, et son historique (US-630). */
export interface VueDuTypeDeSuivi {
  readonly episode: string;
  readonly debut: string;
  readonly type: Type;
  readonly declare: boolean;
  readonly finPrevue?: string | null;
  readonly historique: readonly DeclarationDuType[];
}

/**
 * Type de suivi court ou long terme de l'épisode ouvert (US-630, ADR-0250) : ce que la facturation des usagers lit.
 * La fin prévue le déduit; l'intervenante peut l'imposer, motif à l'appui.
 */
@Component({
  selector: 'ts-type-de-suivi',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, FormsModule, Pagination],
  styles: `
    :host {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: var(--ts-espace-2);
      margin-top: var(--ts-espace-4);
      min-width: 0;
    }

    h3,
    p {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .precision,
    .vide {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .formulaire {
      display: grid;
      grid-template-columns: repeat(2, minmax(0, 1fr));
      gap: var(--ts-espace-3);
      align-items: start;
    }

    @media (max-width: 48rem) {
      .formulaire {
        grid-template-columns: minmax(0, 1fr);
      }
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

    .large {
      grid-column: 1 / -1;
    }

    td,
    th {
      overflow-wrap: anywhere;
    }
  `,
  template: `
    <h3>{{ t('ecran.type-de-suivi.titre') }}</h3>
    <p class="precision">{{ t('ecran.type-de-suivi.precision') }}</p>
    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>
    @if (vue(); as laVue) {
      <p>
        {{ t('ecran.type-de-suivi.en-vigueur', { type: libelle(laVue.type) }) }}
        @if (!laVue.declare) {
          — {{ t('ecran.type-de-suivi.par-defaut') }}
        }
        @if (laVue.finPrevue) {
          · {{ t('ecran.type-de-suivi.fin-prevue-le', { finPrevue: (laVue.finPrevue | date: 'longDate') }) }}
        }
      </p>
      <form class="formulaire" (ngSubmit)="declarer()">
        <div class="champ">
          <label for="type-de-suivi-fin">{{ t('ecran.type-de-suivi.fin-prevue') }}</label>
          <input id="type-de-suivi-fin" class="ts-champ__controle" type="date" name="finPrevue" [(ngModel)]="finPrevue" />
        </div>
        <div class="champ">
          <label for="type-de-suivi-type">{{ t('ecran.type-de-suivi.type') }}</label>
          <select id="type-de-suivi-type" class="ts-champ__controle" name="type" [(ngModel)]="type">
            <option value="">{{ t('ecran.type-de-suivi.deduit') }}</option>
            <option value="COURT_TERME">{{ t('ecran.type-de-suivi.court-terme') }}</option>
            <option value="LONG_TERME">{{ t('ecran.type-de-suivi.long-terme') }}</option>
          </select>
        </div>
        <div class="champ large">
          <label for="type-de-suivi-motif">{{ t('ecran.type-de-suivi.motif') }}</label>
          <textarea id="type-de-suivi-motif" class="ts-champ__controle" name="motif" rows="2" maxlength="500"
            [(ngModel)]="motif"></textarea>
        </div>
        <div class="large">
          <button type="submit" class="ts-bouton ts-bouton--compact" [disabled]="envoi()">{{ t('ecran.type-de-suivi.declarer') }}</button>
        </div>
      </form>
      @if (laVue.historique.length > 0) {
        <div class="ts-tableau-cadre" tabindex="0" role="region" [attr.aria-label]="t('ecran.type-de-suivi.legende-historique')">
          <table class="ts-tableau">
            <caption class="ts-lecteur-ecran">{{ t('ecran.type-de-suivi.legende-historique') }}</caption>
            <thead>
              <tr>
                <th scope="col">{{ t('ecran.type-de-suivi.decidee-le') }}</th>
                <th scope="col">{{ t('ecran.type-de-suivi.type') }}</th>
                <th scope="col">{{ t('ecran.type-de-suivi.fin-prevue') }}</th>
                <th scope="col">{{ t('ecran.type-de-suivi.motif') }}</th>
                <th scope="col">{{ t('ecran.type-de-suivi.auteur') }}</th>
              </tr>
            </thead>
            <tbody>
              @for (declaration of pagesDeLHistorique.elements(); track declaration.decideeLe) {
                <tr>
                  <th scope="row">{{ declaration.decideeLe | date: 'medium' }}</th>
                  <td>{{ libelle(declaration.type) }}</td>
                  <td>{{ declaration.finPrevue }}</td>
                  <td>{{ declaration.motif }}</td>
                  <td>{{ declaration.auteur }}</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        <ts-pagination [pagination]="pagesDeLHistorique" [objet]="t('ecran.type-de-suivi.historique')" />
      }
    } @else {
      <p class="vide">{{ t('ecran.type-de-suivi.indisponible') }}</p>
    }
  `,
})
export class TypeDeSuivi {
  protected readonly t = libellesDeLEcran(LIBELLES_TYPE_DE_SUIVI);
  readonly usager = input.required<string>();
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  protected readonly vue = signal<VueDuTypeDeSuivi | null>(null);
  protected readonly envoi = signal(false);
  protected readonly annonce = signal('');
  protected readonly pagesDeLHistorique = new PaginationLocale(() => this.vue()?.historique);
  protected finPrevue = '';
  protected type: Type | '' = '';
  protected motif = '';

  constructor() {
    effect(() => {
      const usager = this.usager();
      untracked(() => void this.charger(usager));
    });
  }

  protected libelle(type: Type): string {
    return this.t(type === 'COURT_TERME' ? 'ecran.type-de-suivi.court-terme' : 'ecran.type-de-suivi.long-terme');
  }

  protected async declarer(): Promise<void> {
    this.envoi.set(true);
    try {
      const vue = await firstValueFrom(this.http.put<VueDuTypeDeSuivi>(this.adresse(this.usager()), {
        finPrevue: this.finPrevue || null,
        type: this.type || null,
        motif: this.motif.trim() || null,
      }));
      this.montrer(vue);
      const detail = this.t('ecran.type-de-suivi.declare-detail', { type: this.libelle(vue.type).toLowerCase() });
      this.notifications.succes(this.t('ecran.type-de-suivi.declare'), detail);
      this.annonce.set(detail);
    } catch {
      // Le refus du serveur (motif manquant, fin prévue passée) est annoncé par l'intercepteur.
    } finally {
      this.envoi.set(false);
    }
  }

  private adresse(usager: string): string {
    return urlApi(`/api/suivis/${usager}/type-de-suivi`);
  }

  private async charger(usager: string): Promise<void> {
    this.vue.set(null);
    try {
      this.montrer(await firstValueFrom(this.http.get<VueDuTypeDeSuivi>(this.adresse(usager))));
    } catch {
      // Sans épisode ouvert, le bloc le dit; un autre refus est annoncé par l'intercepteur.
    }
  }

  private montrer(vue: VueDuTypeDeSuivi): void {
    this.vue.set(vue);
    this.finPrevue = vue.finPrevue ?? '';
    this.type = '';
    this.motif = '';
  }
}
