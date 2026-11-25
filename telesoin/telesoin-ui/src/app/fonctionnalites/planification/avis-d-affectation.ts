import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { libellesDeLEcran, Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_AVIS_D_AFFECTATION } from './libelles-avis-d-affectation';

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
export function enClair(instantLocal: string, traduire: Traduction<keyof typeof LIBELLES_AVIS_D_AFFECTATION> = livre(LIBELLES_AVIS_D_AFFECTATION)): string {
  const [jour, heure] = instantLocal.split('T');
  const [heures, minutes] = (heure ?? '').split(':');
  return traduire('ecran.avis-d-affectation.a-h', { jour, heures: heures || '00', minutes: minutes || '00' });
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
          <h2 id="titre-avis">{{ t('ecran.avis-d-affectation.changements-a-mes-interventions') }}</h2>
          <p class="precision">{{ t('ecran.avis-d-affectation.avis-a-lire', { nonLus: nonLus() }) }}</p>
        </div>
        <ul class="ts-carte__corps liste" [attr.aria-label]="t('ecran.avis-d-affectation.avis-d-affectation')">
          @for (un of avis(); track un.identifiant) {
            <li class="avis" [class.avis--lu]="un.prisEnConnaissance">
              <div>
                <p class="titre">{{ un.natureEnClair }} — {{ debut(un.debut) }}</p>
                <p class="precision">{{ t('ecran.avis-d-affectation.par', { motif: un.motif, par: un.par, debut: debut(un.le) }) }}</p>
              </div>
              @if (un.prisEnConnaissance) {
                <p class="precision">{{ t('ecran.avis-d-affectation.lu') }}</p>
              } @else {
                <button type="button" class="ts-bouton" (click)="prendreConnaissance(un)"
                        [attr.aria-label]="t('ecran.avis-d-affectation.j-en-prends-connaissance', { natureEnClair: un.natureEnClair, debut: debut(un.debut) })">
                  {{ t('ecran.avis-d-affectation.j-en-prends-connaissance-2') }}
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
  protected readonly t = libellesDeLEcran(LIBELLES_AVIS_D_AFFECTATION);
  private readonly http = inject(HttpClient);

  protected readonly avis = signal<readonly AvisDAffectation[]>([]);
  protected readonly nonLus = computed(() => this.avis().filter((un) => !un.prisEnConnaissance).length);
  protected readonly debut = (valeur: Parameters<typeof enClair>[0]) => enClair(valeur, this.t);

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
