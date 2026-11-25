import { NgTemplateOutlet } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, input, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_DISPONIBILITES_DU_PARTENAIRE } from './libelles-disponibilites-du-partenaire';

export interface VueDisponibilite {
  readonly du: string;
  readonly au: string;
  readonly places: number;
  readonly precision: string | null;
  readonly par: string;
  readonly le: string;
}

export interface VueDisponibilites {
  readonly partenaire: string;
  readonly aujourdhui: VueDisponibilite | null;
  readonly declarees: readonly VueDisponibilite[];
}

/**
 * Les disponibilités d'un partenaire (critère 8.4, ADR-0077) : au portail, le partenaire déclare combien de nouvelles
 * prises en charge il peut accepter sur une période; au répertoire, l'établissement lit celle du jour avant d'orienter.
 * La plus récente déclaration qui couvre un jour fait foi.
 */
@Component({
  selector: 'ts-disponibilites-du-partenaire',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (mode() === 'portail') {
      <section class="ts-carte" aria-labelledby="titre-disponibilites">
        <div class="ts-carte__entete"><h2 id="titre-disponibilites">{{ t('ecran.disponibilites-du-partenaire.mes-disponibilites') }}</h2></div>
        <div class="ts-carte__corps">
          <p class="precision">
            {{ t('ecran.disponibilites-du-partenaire.combien-de-nouvelles-prises-en-charge-pouvez') }}
          </p>
          <form class="grille" (submit)="$event.preventDefault(); declarer()">
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="dispo-du">{{ t('ecran.disponibilites-du-partenaire.du') }}</label>
              <input id="dispo-du" type="date" class="ts-champ__controle" [value]="du()"
                     (input)="du.set($any($event.target).value)" />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="dispo-au">{{ t('ecran.disponibilites-du-partenaire.au') }}</label>
              <input id="dispo-au" type="date" class="ts-champ__controle" [value]="au()"
                     (input)="au.set($any($event.target).value)" />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="dispo-places">{{ t('ecran.disponibilites-du-partenaire.places-disponibles') }}</label>
              <input id="dispo-places" type="number" min="0" max="10000" class="ts-champ__controle" [value]="places()"
                     (input)="places.set($any($event.target).value)" />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="dispo-precision">{{ t('ecran.disponibilites-du-partenaire.precision-facultative') }}</label>
              <input id="dispo-precision" class="ts-champ__controle" maxlength="500" [value]="precision()"
                     (input)="precision.set($any($event.target).value)" />
            </div>
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal"
                      [disabled]="!du() || !au() || places() === '' || enCours()">{{ t('ecran.disponibilites-du-partenaire.declarer') }}</button>
            </div>
          </form>
          <ng-container *ngTemplateOutlet="liste" />
        </div>
      </section>
    } @else {
      <ng-container *ngTemplateOutlet="liste" />
    }

    <ng-template #liste>
      @if (vue(); as v) {
        <p class="etat" role="status">
          @if (v.aujourdhui; as a) {
            {{ t('ecran.disponibilites-du-partenaire.disponibilite-aujourd-hui-place-s-jusqu', { places: a.places, au: a.au }) }}@if (a.precision) { — {{ a.precision }}}.
          } @else {
            {{ t('ecran.disponibilites-du-partenaire.aucune-disponibilite-declaree-pour-aujourd-hui') }}
          }
        </p>
        @if (v.declarees.length) {
          <ul class="declarees" [attr.aria-label]="t('ecran.disponibilites-du-partenaire.disponibilites-declarees')">
            @for (une of v.declarees; track une.le + une.du) {
              <li>{{ t('ecran.disponibilites-du-partenaire.du-au-place', { du: une.du, au: une.au, places: une.places }) }}@if (une.precision) { — {{ une.precision }}}
                {{ t('ecran.disponibilites-du-partenaire.declaree', { par: une.par }) }}</li>
            }
          </ul>
        }
      }
    </ng-template>
  `,
  styles: `
    .precision { color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); margin: 0 0 var(--ts-espace-2); }
    .grille { display: grid; grid-template-columns: repeat(auto-fit, minmax(11rem, 1fr)); gap: var(--ts-espace-3); align-items: end; }
    .actions { display: flex; gap: var(--ts-espace-2); }
    .etat { margin: var(--ts-espace-2) 0 0; }
    .declarees { margin: var(--ts-espace-2) 0 0; padding-left: var(--ts-espace-4); overflow-wrap: anywhere; }
    section { margin: var(--ts-espace-3) 0; }
  `,
  imports: [NgTemplateOutlet],
})
export class DisponibilitesDuPartenaire implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_DISPONIBILITES_DU_PARTENAIRE);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  /** « portail » : le partenaire déclare les siennes; « repertoire » : l'établissement lit celles d'un partenaire. */
  readonly mode = input<'portail' | 'repertoire'>('portail');
  readonly partenaire = input<string>('');

  protected readonly vue = signal<VueDisponibilites | null>(null);
  protected readonly du = signal('');
  protected readonly au = signal('');
  protected readonly places = signal('');
  protected readonly precision = signal('');
  protected readonly enCours = signal(false);

  private url(): string {
    return this.mode() === 'portail' ? urlApi('/api/portail-partenaire/disponibilites')
      : urlApi(`/api/partenaires/${encodeURIComponent(this.partenaire())}/disponibilites`);
  }

  async ngOnInit(): Promise<void> {
    try {
      this.vue.set(await firstValueFrom(this.http.get<VueDisponibilites>(this.url())));
    } catch {
      // Sans portail ni droit au répertoire, rien ne s'affiche.
      this.vue.set(null);
    }
  }

  protected async declarer(): Promise<void> {
    this.enCours.set(true);
    try {
      this.vue.set(await firstValueFrom(this.http.post<VueDisponibilites>(urlApi('/api/portail-partenaire/disponibilites'),
        { du: this.du(), au: this.au(), places: Number(this.places()), precision: this.precision().trim() || null })));
      this.precision.set('');
      this.notifications.succes(this.t('ecran.disponibilites-du-partenaire.disponibilite-declaree'), this.t('ecran.disponibilites-du-partenaire.l-etablissement-la-verra-au-repertoire'));
    } catch {
      // Le refus du serveur (période passée, places hors bornes) est affiché par l'intercepteur.
    } finally {
      this.enCours.set(false);
    }
  }
}
