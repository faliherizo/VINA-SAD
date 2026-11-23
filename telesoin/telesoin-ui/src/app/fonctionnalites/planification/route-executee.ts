import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { Choix } from '../organisation/service-organisation';
import { ServicePlanification } from './service-planification';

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

export interface VueExecution {
  readonly version: number;
  readonly jour: string;
  readonly toleranceMinutes: number;
  readonly routes: readonly { intervenant: string; etapes: readonly VueEtapeExecutee[]; ecartsNonJustifies: number }[];
}

/**
 * La route exécutée comparée au plan (critère 6.6, ADR-0070) : pour chaque étape, l'arrivée prévue et l'arrivée
 * réelle — le début du service rendu confirmé —, l'écart, la séquence, et le motif de l'écart. Le répartiteur
 * motive un écart; rien du plan ni du réalisé ne se réécrit. Le constat se dit en mots, jamais par la seule couleur.
 */
@Component({
  selector: 'ts-route-executee',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="ts-carte" aria-labelledby="titre-execution">
      <div class="ts-carte__entete"><h2 id="titre-execution">Route exécutée</h2></div>
      <div class="ts-carte__corps">
        <p class="precision">
          Compare chaque étape du plan à la visite réellement faite (début du service rendu confirmé). Un écart hors
          tolérance, une visite non constatée ou faite dans un autre ordre se motive.
        </p>
        <div class="actions">
          <button type="button" class="ts-bouton" [disabled]="!equipe()" (click)="lire()">Comparer au réalisé</button>
        </div>
      </div>
      @if (execution(); as e) {
        <p role="status" class="ts-carte__corps etat">
          Version {{ e.version }} du plan — tolérance de {{ e.toleranceMinutes }} minutes;
          {{ nonJustifies() }} écart(s) à motiver.
        </p>
        @for (route of e.routes; track route.intervenant) {
          <div class="ts-carte__corps defilement">
            <table class="tableau">
              <caption>Route exécutée de {{ route.intervenant }}</caption>
              <thead>
                <tr><th scope="col">Rang prévu</th><th scope="col">Lieu</th><th scope="col">Arrivée prévue</th>
                  <th scope="col">Arrivée réelle</th><th scope="col">Écart</th><th scope="col">Constat</th>
                  <th scope="col">Motif de l'écart</th></tr>
              </thead>
              <tbody>
                @for (etape of route.etapes; track etape.occurrence) {
                  <tr>
                    <td data-intitule="Rang prévu">{{ etape.rangPrevu }}</td>
                    <td data-intitule="Lieu">{{ etape.lieu ?? 'Lieu inconnu' }}</td>
                    <td data-intitule="Arrivée prévue">{{ heure(etape.arriveePrevue) }}</td>
                    <td data-intitule="Arrivée réelle">{{ etape.arriveeReelle ? heure(etape.arriveeReelle) : '—' }}</td>
                    <td data-intitule="Écart">{{ etape.arriveeReelle ? ecart(etape.ecartMinutes) : '—' }}</td>
                    <td data-intitule="Constat">
                      {{ etape.enClair }}@if (etape.horsSequence) {; faite au rang {{ etape.rangReel }}, hors séquence}
                    </td>
                    <td data-intitule="Motif de l'écart">
                      @if (etape.justification; as j) {
                        {{ j.motif }}@if (j.precision) { — {{ j.precision }}} ({{ j.par }})
                      } @else if (etape.aJustifier) {
                        <strong>À motiver</strong>
                      } @else {
                        Aucun écart
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
        @if (aMotiver().length) {
          <form class="ts-carte__corps grille" (submit)="$event.preventDefault(); justifier()">
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="ecart-visite">Visite</label>
              <select id="ecart-visite" class="ts-champ__controle" (change)="visite.set($any($event.target).value)">
                <option value="" [selected]="!visite()">Choisir une visite</option>
                @for (une of aMotiver(); track une.occurrence) {
                  <option [value]="une.occurrence" [selected]="une.occurrence === visite()">
                    {{ une.intervenant }}, rang {{ une.rangPrevu }} — {{ une.lieu ?? 'Lieu inconnu' }}
                  </option>
                }
              </select>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="ecart-motif">Motif de l'écart</label>
              <select id="ecart-motif" class="ts-champ__controle" (change)="motif.set($any($event.target).value)">
                <option value="" [selected]="!motif()">Choisir un motif</option>
                @for (choix of motifs(); track choix.id) {
                  <option [value]="choix.id" [selected]="choix.id === motif()">{{ choix.libelle }}</option>
                }
              </select>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="ecart-precision">Précision sur l'écart (facultative)</label>
              <input id="ecart-precision" class="ts-champ__controle" maxlength="600" [value]="precision()"
                     (input)="precision.set($any($event.target).value)" />
            </div>
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="!visite() || !motif() || enCours()">
                Motiver l’écart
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
    return minutes > 0 ? `+${minutes} min` : `${minutes} min`;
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
      this.notifications.succes('Route exécutée', 'Le motif de l’écart est consigné.');
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    } finally {
      this.enCours.set(false);
    }
  }
}
