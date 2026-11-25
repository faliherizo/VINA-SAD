import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { libellesDeLEcran, Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SERVICES_DECLARES } from './libelles-services-declares';

export interface VueServiceDeclare {
  readonly identifiant: string;
  readonly mandat: string;
  readonly rendu: string;
  readonly dureeEnMinutes: number;
  readonly description: string;
  readonly declarePar: string;
  readonly declareLe: string;
  readonly etat: 'A_DECIDER' | 'RECONNU' | 'CONTESTE';
  readonly motif: string | null;
  readonly decidePar: string | null;
  readonly decideLe: string | null;
}

const ETATS = (traduire: Traduction<keyof typeof LIBELLES_SERVICES_DECLARES> = livre(LIBELLES_SERVICES_DECLARES)): Record<VueServiceDeclare['etat'], string> => ({
  get A_DECIDER() { return traduire('ecran.services-declares.en-attente-de-l-etablissement'); },
  RECONNU: 'reconnu',
  get CONTESTE() { return traduire('ecran.services-declares.conteste'); },
});

/**
 * Les services rendus hors plan, déclarés par le partenaire (critère 8.5, ADR-0081) : au portail, le partenaire
 * déclare sur son mandat en cours un service que l'établissement n'avait pas planifié; sur le mandat, l'équipe le
 * reconnaît ou le conteste, motivé, une seule fois.
 */
@Component({
  selector: 'ts-services-declares',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="services">
      <p class="sous-titre" [id]="'titre-services-' + mandat()">{{ t('ecran.services-declares.services-rendus-hors-plan') }}</p>
      <ul class="liste" [attr.aria-labelledby]="'titre-services-' + mandat()">
        @for (un of duMandat(); track un.identifiant) {
          <li class="ligne">
            <span>{{ t('ecran.services-declares.min', { rendu: un.rendu, dureeEnMinutes: un.dureeEnMinutes, description: un.description, etat: etat(un) }) }}@if (un.motif) { : {{ un.motif }}})</span>
            @if (mode() === 'mandat' && un.etat === 'A_DECIDER') {
              <span class="boutons">
                <button type="button" class="ts-bouton" [attr.aria-label]="t('ecran.services-declares.reconnaitre-le-service', { rendu: un.rendu })"
                        (click)="decider(un, true)">{{ t('ecran.services-declares.reconnaitre') }}</button>
                <button type="button" class="ts-bouton" [attr.aria-expanded]="contestation() === un.identifiant"
                        [attr.aria-label]="t('ecran.services-declares.contester-le-service', { rendu: un.rendu })"
                        (click)="contestation.set(contestation() === un.identifiant ? '' : un.identifiant)">{{ t('ecran.services-declares.contester') }}</button>
              </span>
            }
            @if (contestation() === un.identifiant) {
              <form class="formulaire" (submit)="$event.preventDefault(); decider(un, false)">
                <div class="ts-champ">
                  <label class="ts-champ__intitule" [for]="'service-motif-' + un.identifiant">{{ t('ecran.services-declares.motif-de-la-contestation') }}</label>
                  <input [id]="'service-motif-' + un.identifiant" class="ts-champ__controle" maxlength="2000" [value]="motif()"
                         (input)="motif.set($any($event.target).value)" />
                </div>
                <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!motif().trim()">{{ t('ecran.services-declares.contester') }}</button>
              </form>
            }
          </li>
        } @empty {
          <li>{{ t('ecran.services-declares.aucun-service-declare-hors-plan') }}</li>
        }
      </ul>
      @if (mode() === 'portail' && enCours()) {
        <form class="formulaire" (submit)="$event.preventDefault(); declarer()">
          <div class="ts-champ">
            <label class="ts-champ__intitule" [for]="'service-rendu-' + mandat()">{{ t('ecran.services-declares.jour-du-service') }}</label>
            <input [id]="'service-rendu-' + mandat()" type="date" class="ts-champ__controle" [value]="rendu()"
                   (input)="rendu.set($any($event.target).value)" />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" [for]="'service-duree-' + mandat()">{{ t('ecran.services-declares.duree-minutes') }}</label>
            <input [id]="'service-duree-' + mandat()" type="number" min="1" max="720" class="ts-champ__controle" [value]="duree()"
                   (input)="duree.set($any($event.target).value)" />
          </div>
          <div class="ts-champ ts-champ--large">
            <label class="ts-champ__intitule" [for]="'service-description-' + mandat()">{{ t('ecran.services-declares.ce-qui-a-ete-fait') }}</label>
            <input [id]="'service-description-' + mandat()" class="ts-champ__controle" maxlength="2000" [value]="description()"
                   (input)="description.set($any($event.target).value)" />
          </div>
          <button type="submit" class="ts-bouton ts-bouton--principal"
                  [disabled]="!rendu() || !duree() || !description().trim() || enCoursDEnvoi()">{{ t('ecran.services-declares.declarer-le-service') }}</button>
        </form>
      }
    </div>
  `,
  styles: `
    :host { display: block; min-width: 0; grid-column: 1 / -1; }
    .sous-titre { font-weight: 600; margin: var(--ts-espace-2) 0; }
    .liste { list-style: none; margin: 0; padding: 0; min-width: 0; display: grid; gap: var(--ts-espace-2); }
    .liste > li { min-width: 0; overflow-wrap: anywhere; }
    .ligne { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); align-items: center; justify-content: space-between; }
    .boutons { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); }
    .ts-bouton { min-height: 44px; }
    .formulaire { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); align-items: end; margin-top: var(--ts-espace-2); width: 100%; }
    .formulaire .ts-champ { flex: 1 1 10rem; min-width: 0; }
    .formulaire .ts-champ--large { flex: 2 1 14rem; }
    .formulaire input { width: 100%; max-width: 100%; min-width: 0; }
  `,
})
export class ServicesDeclares implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_SERVICES_DECLARES);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  /** « portail » : le partenaire déclare; « mandat » : l'équipe reconnaît ou conteste. */
  readonly mode = input<'portail' | 'mandat'>('mandat');
  readonly mandat = input<string>('');
  readonly enCours = input<boolean>(false);

  protected readonly services = signal<readonly VueServiceDeclare[]>([]);
  protected readonly duMandat = computed(() => this.services().filter((un) => un.mandat === this.mandat()));
  protected readonly rendu = signal('');
  protected readonly duree = signal('');
  protected readonly description = signal('');
  protected readonly motif = signal('');
  protected readonly contestation = signal('');
  protected readonly enCoursDEnvoi = signal(false);

  private urlDuMandat(): string {
    return urlApi(`/api/mandats-partenaires/${encodeURIComponent(this.mandat())}/services-declares`);
  }

  async ngOnInit(): Promise<void> {
    try {
      this.services.set(await firstValueFrom(this.http.get<VueServiceDeclare[]>(this.mode() === 'portail'
        ? urlApi('/api/portail-partenaire/services-declares') : this.urlDuMandat())));
    } catch {
      // Sans droit sur le mandat ni portail, la liste reste vide.
      this.services.set([]);
    }
  }

  protected etat(un: VueServiceDeclare): string {
    return ETATS(this.t)[un.etat];
  }

  protected async declarer(): Promise<void> {
    this.enCoursDEnvoi.set(true);
    try {
      this.services.set(await firstValueFrom(this.http.post<VueServiceDeclare[]>(
        urlApi(`/api/portail-partenaire/mandats/${encodeURIComponent(this.mandat())}/services-declares`),
        { rendu: this.rendu(), dureeEnMinutes: Number(this.duree()), description: this.description().trim() })));
      this.description.set('');
      this.notifications.succes(this.t('ecran.services-declares.service-declare'), this.t('ecran.services-declares.l-etablissement-le-reconnaitra'));
    } catch {
      // Le refus du serveur (jour à venir, mandat terminé) est affiché par l'intercepteur.
    } finally {
      this.enCoursDEnvoi.set(false);
    }
  }

  protected async decider(un: VueServiceDeclare, reconnu: boolean): Promise<void> {
    try {
      this.services.set(await firstValueFrom(this.http.post<VueServiceDeclare[]>(
        `${this.urlDuMandat()}/${encodeURIComponent(un.identifiant)}/decision`,
        { reconnu, motif: reconnu ? null : this.motif().trim() })));
      this.contestation.set('');
      this.motif.set('');
      this.notifications.succes(this.t(reconnu ? 'ecran.services-declares.service-reconnu' : 'ecran.services-declares.service-conteste'), this.t('ecran.services-declares.service', { rendu: un.rendu }));
    } catch {
      // L'intercepteur d'erreurs a déjà dit pourquoi.
    }
  }
}
