import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { RegistreIa, VueGouvernanceIa } from './registre-ia';

/**
 * Gouvernance de l'IA, côté établissement (FONC-S13, Contrat 10.26) — ce que l'organisme a autorisé,
 * restreint ou retiré, et les systèmes d'IA en service.
 *
 * <p>En lecture seule : l'autorisation lie l'organisme au fournisseur, qui la tient au registre; c'est
 * à l'établissement de pouvoir constater ce qui a été inscrit en son nom.
 */
@Component({
  selector: 'ts-gouvernance-ia',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RegistreIa],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Gouvernance de l'IA</h1>
        <p class="ts-entete-page__precision">
          Les autorisations écrites de l'organisme d'utiliser l'intelligence artificielle, leurs conditions, et
          les systèmes d'IA en service. Pour les modifier, adressez l'écrit de l'organisme à l'exploitation.
        </p>
      </div>
    </header>

    <section class="ts-carte" aria-labelledby="titre-gouvernance">
      <div class="ts-carte__entete"><h2 id="titre-gouvernance">Registre</h2></div>
      <div class="ts-carte__corps">
        @if (gouvernance(); as vue) {
          <ts-registre-ia [gouvernance]="vue" prefixe="gouvernance-etablissement" />
        } @else {
          <p class="attenue">{{ chargement() ? 'Chargement…' : 'Le registre est indisponible pour le moment.' }}</p>
        }
      </div>
    </section>
  `,
  styles: `
    .attenue {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }
  `,
})
export class GouvernanceIa implements OnInit {
  private readonly http = inject(HttpClient);

  protected readonly gouvernance = signal<VueGouvernanceIa | null>(null);
  protected readonly chargement = signal(true);

  ngOnInit(): void {
    void this.charger();
  }

  private async charger(): Promise<void> {
    try {
      this.gouvernance.set(await firstValueFrom(this.http.get<VueGouvernanceIa>(urlApi('/api/gouvernance-ia'))));
    } catch {
      this.gouvernance.set(null);
    } finally {
      this.chargement.set(false);
    }
  }
}
