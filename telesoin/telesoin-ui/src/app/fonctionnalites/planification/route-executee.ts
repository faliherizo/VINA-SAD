import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { Choix } from '../organisation/service-organisation';
import { ServicePlanification } from './service-planification';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_ROUTE_EXECUTEE } from './libelles-route-executee';
import { TraceComparee, VueTraceExecutee } from './trace-comparee';

/** Référentiel des motifs d'écart de route (critère 6.6, ADR-0070). */
export const MOTIF_D_ECART_DE_ROUTE = 'motif-d-ecart-de-route';

/** Une étape, prévue et réelle; les heures sont locales à l'établissement, nulles si non constatées. */
export interface VueEtapeExecutee {
  readonly occurrence: string;
  readonly lieu: string | null;
  readonly rangPrevu: number;
  readonly arriveePrevue: string;
  readonly departPrevu: string;
  readonly arriveeReelle: string | null;
  readonly departReel: string | null;
  readonly rangReel: number | null;
  readonly ponctualite: string;
  readonly enClair: string;
  readonly ecartMinutes: number;
  readonly horsSequence: boolean;
  readonly aJustifier: boolean;
  readonly justification: { motif: string; precision: string | null; par: string; le: string } | null;
}

/** Une route du plan, prévue et réelle; ses deux tracés (ADR-0207), nuls s'il n'y en a pas. */
export interface VueRouteExecutee {
  readonly intervenant: string;
  readonly etapes: readonly VueEtapeExecutee[];
  readonly ecartsNonJustifies: number;
  readonly tracePlanifie: string | null;
  readonly traceExecutee: VueTraceExecutee | null;
}

export interface VueExecution {
  readonly version: number;
  readonly jour: string;
  readonly toleranceMinutes: number;
  /** Vrai si l'établissement recueille le tracé de la route exécutée (réglage du module « terrain », ADR-0207). */
  readonly traceRecueillie: boolean;
  readonly routes: readonly VueRouteExecutee[];
}

/**
 * La route exécutée comparée au plan (critère 6.6, ADR-0070) : pour chaque étape, l'arrivée prévue et l'arrivée
 * réelle — le début du service rendu confirmé —, l'écart, la séquence, et le motif de l'écart. Le répartiteur
 * motive un écart; rien du plan ni du réalisé ne se réécrit. Le constat se dit en mots, jamais par la seule couleur.
 */
@Component({
  selector: 'ts-route-executee',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [TraceComparee],
  template: `
    <section class="ts-carte" aria-labelledby="titre-execution">
      <div class="ts-carte__entete"><h2 id="titre-execution">{{ t('ecran.route-executee.route-executee') }}</h2></div>
      <div class="ts-carte__corps">
        <p class="precision">
          {{ t('ecran.route-executee.compare-chaque-etape-du-plan-a-la-visite') }}
        </p>
        <div class="actions">
          <button type="button" class="ts-bouton" [disabled]="!equipe()" (click)="lire()">{{ t('ecran.route-executee.comparer-au-realise') }}</button>
        </div>
      </div>
      @if (execution(); as e) {
        <p role="status" class="ts-carte__corps etat">
          {{ t('ecran.route-executee.version-du-plan-tolerance-de-minutes-ecart', { version: e.version, toleranceMinutes: e.toleranceMinutes, nonJustifies: nonJustifies() }) }}
        </p>
        @if (!e.traceRecueillie) {
          <p class="ts-carte__corps etat trace-eteinte">{{ t('ecran.route-executee.trace-non-recueillie') }}</p>
        }
        @for (route of e.routes; track route.intervenant) {
          <div class="ts-carte__corps defilement">
            <table class="tableau">
              <caption>{{ t('ecran.route-executee.route-executee-2', { intervenant: route.intervenant }) }}</caption>
              <thead>
                <tr><th scope="col">{{ t('ecran.route-executee.rang-prevu') }}</th><th scope="col">{{ t('ecran.route-executee.lieu') }}</th><th scope="col">{{ t('ecran.route-executee.arrivee-prevue') }}</th>
                  <th scope="col">{{ t('ecran.route-executee.arrivee-reelle') }}</th><th scope="col">{{ t('ecran.route-executee.ecart') }}</th><th scope="col">{{ t('ecran.route-executee.constat') }}</th>
                  <th scope="col">{{ t('ecran.route-executee.motif-de-l-ecart') }}</th></tr>
              </thead>
              <tbody>
                @for (etape of route.etapes; track etape.occurrence) {
                  <tr>
                    <td data-intitule="Rang prévu">{{ etape.rangPrevu }}</td>
                    <td data-intitule="Lieu">{{ etape.lieu ?? t('ecran.route-executee.lieu-inconnu') }}</td>
                    <td data-intitule="Arrivée prévue">{{ heure(etape.arriveePrevue) }}</td>
                    <td data-intitule="Arrivée réelle">{{ etape.arriveeReelle ? heure(etape.arriveeReelle) : '—' }}</td>
                    <td data-intitule="Écart">{{ etape.arriveeReelle ? ecart(etape.ecartMinutes) : '—' }}</td>
                    <td data-intitule="Constat">
                      {{ etape.enClair }}{{ etape.horsSequence ? t('ecran.route-executee.faite-au-rang-hors-sequence', { rangReel: etape.rangReel }) : '' }}
                    </td>
                    <td data-intitule="Motif de l'écart">
                      @if (etape.justification; as j) {
                        {{ j.motif }}@if (j.precision) { — {{ j.precision }}} ({{ j.par }})
                      } @else if (etape.aJustifier) {
                        <strong>{{ t('ecran.route-executee.a-motiver') }}</strong>
                      } @else {
                        {{ t('ecran.route-executee.aucun-ecart') }}
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
          @if (e.traceRecueillie) {
            <div class="ts-carte__corps">
              <ts-trace-comparee [intervenant]="route.intervenant" [tracePlanifie]="route.tracePlanifie"
                                 [traceExecutee]="route.traceExecutee" />
            </div>
          }
        }
        @if (aMotiver().length) {
          <form class="ts-carte__corps grille" (submit)="$event.preventDefault(); justifier()">
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="ecart-visite">{{ t('ecran.route-executee.visite') }}</label>
              <select id="ecart-visite" class="ts-champ__controle" (change)="visite.set($any($event.target).value)">
                <option value="" [selected]="!visite()">{{ t('ecran.route-executee.choisir-une-visite') }}</option>
                @for (une of aMotiver(); track une.occurrence) {
                  <option [value]="une.occurrence" [selected]="une.occurrence === visite()">
                    {{ t('ecran.route-executee.rang', { intervenant: une.intervenant, rangPrevu: une.rangPrevu, lieu: une.lieu ?? t('ecran.route-executee.lieu-inconnu') }) }}
                  </option>
                }
              </select>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="ecart-motif">{{ t('ecran.route-executee.motif-de-l-ecart') }}</label>
              <select id="ecart-motif" class="ts-champ__controle" (change)="motif.set($any($event.target).value)">
                <option value="" [selected]="!motif()">{{ t('ecran.route-executee.choisir-un-motif') }}</option>
                @for (choix of motifs(); track choix.id) {
                  <option [value]="choix.id" [selected]="choix.id === motif()">{{ choix.libelle }}</option>
                }
              </select>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="ecart-precision">{{ t('ecran.route-executee.precision-sur-l-ecart-facultative') }}</label>
              <input id="ecart-precision" class="ts-champ__controle" maxlength="600" [value]="precision()"
                     (input)="precision.set($any($event.target).value)" />
            </div>
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!visite() || !motif() || enCours()">
                {{ t('ecran.route-executee.motiver-l-ecart') }}
              </button>
            </div>
          </form>
        }
      }
    </section>
  `,
  styles: `
    .precision { color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); margin: 0 0 var(--ts-espace-2); }
    .grille { display: grid; grid-template-columns: repeat(auto-fit, minmax(13rem, 1fr)); gap: var(--ts-espace-3); align-items: end; }
    .actions { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); }
    .etat { margin: 0; }
    .trace-eteinte { color: var(--ts-texte-attenue); }
    .defilement { overflow-x: auto; }
    .tableau { width: 100%; border-collapse: collapse; }
    .tableau caption { text-align: left; font-weight: 600; padding-bottom: var(--ts-espace-1); }
    .tableau th, .tableau td { text-align: left; padding: var(--ts-espace-1) var(--ts-espace-2); border-bottom: 1px solid var(--ts-bordure); }
    /* Sur un écran étroit, chaque étape devient une fiche : aucun défilement horizontal, chaque valeur dit sa colonne. */
    @media (max-width: 40rem) {
      .tableau, .tableau tbody, .tableau tr, .tableau td { display: block; width: 100%; }
      .tableau thead { position: absolute; width: 1px; height: 1px; overflow: hidden; clip-path: inset(50%); }
      .tableau tr { border-bottom: 1px solid var(--ts-bordure); padding: var(--ts-espace-2) 0; }
      .tableau td { border: 0; }
      .tableau td::before { content: attr(data-intitule) " : "; font-weight: 600; }
    }
    section { margin: var(--ts-espace-3) 0; }
  `,
})
export class RouteExecutee {
  protected readonly t = libellesDeLEcran(LIBELLES_ROUTE_EXECUTEE);
  private readonly http = inject(HttpClient);
  private readonly planification = inject(ServicePlanification);
  private readonly notifications = inject(Notifications);

  /** L'équipe et le jour dont le plan se compare au réalisé. */
  readonly equipe = input.required<string>();
  readonly jour = input.required<string>();

  protected readonly execution = signal<VueExecution | null>(null);
  protected readonly motifs = signal<readonly Choix[]>([]);
  protected readonly visite = signal('');
  protected readonly motif = signal('');
  protected readonly precision = signal('');
  protected readonly enCours = signal(false);
  protected readonly nonJustifies = computed(() =>
    (this.execution()?.routes ?? []).reduce((total, route) => total + route.ecartsNonJustifies, 0));
  protected readonly aMotiver = computed(() => (this.execution()?.routes ?? []).flatMap((route) =>
    route.etapes.filter((etape) => etape.aJustifier).map((etape) => ({ ...etape, intervenant: route.intervenant }))));

  private url(): string {
    return urlApi(`/api/planification/equipes/${encodeURIComponent(this.equipe())}/routes/execution`);
  }

  protected heure(local: string): string {
    return local.slice(11, 16);
  }

  protected ecart(minutes: number): string {
    return minutes > 0 ? this.t('ecran.route-executee.min', { minutes }) : this.t('ecran.route-executee.min-2', { minutes });
  }

  /** Les motifs se chargent à la première comparaison : l'écran des routes ne les demande pas pour rien. */
  protected async lire(): Promise<void> {
    if (this.motifs().length === 0) {
      this.motifs.set(await this.planification.referentiel(MOTIF_D_ECART_DE_ROUTE).catch(() => []));
    }
    try {
      this.execution.set(await firstValueFrom(this.http.get<VueExecution>(this.url(), { params: { jour: this.jour() } })));
    } catch {
      // Le refus du serveur (aucun plan ce jour-là) est affiché par l'intercepteur.
      this.execution.set(null);
    }
  }

  protected async justifier(): Promise<void> {
    this.enCours.set(true);
    try {
      this.execution.set(await firstValueFrom(this.http.post<VueExecution>(
        urlApi(`/api/planification/equipes/${encodeURIComponent(this.equipe())}/routes/execution/justifications`),
        { jour: this.jour(), occurrence: this.visite(), motif: this.motif(), precision: this.precision().trim() || null })));
      this.visite.set('');
      this.precision.set('');
      this.notifications.succes(this.t('ecran.route-executee.route-executee'), this.t('ecran.route-executee.le-motif-de-l-ecart-est-consigne'));
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    } finally {
      this.enCours.set(false);
    }
  }
}
