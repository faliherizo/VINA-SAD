import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

export interface AvisDAffectation {
  readonly identifiant: string;
  readonly occurrence: string;
  readonly debut: string;
  readonly nature: 'CONFIEE' | 'RETIREE';
  readonly natureEnClair: string;
  readonly motif: string;
  readonly par: string;
  readonly le: string;
  readonly prisEnConnaissance: boolean;
}

const URL_DES_AVIS = '/api/planification/mes-avis-d-affectation';

/** « 2026-11-24T10:00 » en « 2026-11-24 à 10 h 00 » : l'heure de l'établissement, telle que le serveur la donne. */
export function enClair(instantLocal: string): string {
  const [jour, heure] = instantLocal.split('T');
  const [heures, minutes] = (heure ?? '').split(':');
  return `${jour} à ${heures || '00'} h ${minutes || '00'}`;
}

/**
 * Les avis d'affectation de l'intervenant connecté (critère 6.5, ADR-0069) : les interventions qui lui ont été
 * confiées ou retirées par l'application d'un plan de routes, depuis trente jours. Il en prend connaissance d'un
 * geste; un avis lu reste lisible. Rien ne s'affiche tant qu'il n'en a aucun.
 */
@Component({
  selector: 'ts-avis-d-affectation',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (avis().length) {
      <section class="ts-carte" aria-labelledby="titre-avis">
        <div class="ts-carte__entete">
          <h2 id="titre-avis">Changements à mes interventions</h2>
          <p class="precision">{{ nonLus() }} avis à lire</p>
        </div>
        <ul class="ts-carte__corps liste" aria-label="Avis d'affectation">
          @for (un of avis(); track un.identifiant) {
            <li class="avis" [class.avis--lu]="un.prisEnConnaissance">
              <div>
                <p class="titre">{{ un.natureEnClair }} — {{ debut(un.debut) }}</p>
                <p class="precision">{{ un.motif }} (par {{ un.par }}, le {{ debut(un.le) }})</p>
              </div>
              @if (un.prisEnConnaissance) {
                <p class="precision">Lu</p>
              } @else {
                <button type="button" class="ts-bouton" (click)="prendreConnaissance(un)"
                        [attr.aria-label]="'J’en prends connaissance : ' + un.natureEnClair + ', ' + debut(un.debut)">
                  J’en prends connaissance
                </button>
              }
            </li>
          }
        </ul>
      </section>
    }
  `,
  styles: `
    .liste { list-style: none; margin: 0; display: grid; gap: var(--ts-espace-2); }
    .avis { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: var(--ts-espace-2);
      border-left: 4px solid var(--ts-bordure-forte, currentColor); padding-left: var(--ts-espace-2); }
    .avis--lu { border-left-color: var(--ts-bordure); }
    .titre { margin: 0; font-weight: 600; }
    .precision { margin: 0; color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); }
    .ts-bouton { min-height: 44px; }
  `,
})
export class AvisDAffectationEncart implements OnInit {
  private readonly http = inject(HttpClient);

  protected readonly avis = signal<readonly AvisDAffectation[]>([]);
  protected readonly nonLus = computed(() => this.avis().filter((un) => !un.prisEnConnaissance).length);
  protected readonly debut = enClair;

  async ngOnInit(): Promise<void> {
    try {
      this.avis.set(await firstValueFrom(this.http.get<AvisDAffectation[]>(urlApi(URL_DES_AVIS))));
    } catch {
      this.avis.set([]);
    }
  }

  protected async prendreConnaissance(lu: AvisDAffectation): Promise<void> {
    try {
      const mis = await firstValueFrom(this.http.post<AvisDAffectation>(
        urlApi(`${URL_DES_AVIS}/${encodeURIComponent(lu.identifiant)}/prise-de-connaissance`), {}));
      this.avis.update((tous) => tous.map((un) => (un.identifiant === mis.identifiant ? mis : un)));
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }
}
