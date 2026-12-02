import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { EcransOuverts } from '../../noyau/ecrans-ouverts';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_ONGLET_DE_RENVOI } from './libelles-onglet-de-renvoi';
import { ecranOffert } from './routage-de-l-espace';

type Cle = keyof typeof LIBELLES_ONGLET_DE_RENVOI;

/** Les onglets qui renvoient, en attendant leur écran propre, aux écrans transversaux de l'équipe. */
export type Renvoi = 'services' | 'partenaires';

interface Destination {
  readonly chemin: string;
  readonly cle: Cle;
}

const RENVOIS: Readonly<Record<Renvoi, { titre: Cle; precision: Cle; destinations: readonly Destination[] }>> = {
  services: {
    titre: 'ecran.onglet-de-renvoi.services',
    precision: 'ecran.onglet-de-renvoi.services-precision',
    destinations: [
      { chemin: '/agenda', cle: 'ecran.onglet-de-renvoi.agenda' },
      { chemin: '/services-rendus', cle: 'ecran.onglet-de-renvoi.services-rendus' },
      { chemin: '/suivi-des-interventions', cle: 'ecran.onglet-de-renvoi.suivi-des-interventions' },
    ],
  },
  partenaires: {
    titre: 'ecran.onglet-de-renvoi.partenaires',
    precision: 'ecran.onglet-de-renvoi.partenaires-precision',
    destinations: [
      { chemin: '/mandats-partenaires', cle: 'ecran.onglet-de-renvoi.mandats-des-partenaires' },
      { chemin: '/partenaires', cle: 'ecran.onglet-de-renvoi.repertoire-des-partenaires' },
    ],
  },
};

/**
 * Onglets « Services » et « Partenaires » de l'espace de l'usager (US-569).
 *
 * <p>Aucun écran actuel ne montre les services ni les mandats d'un seul usager : ils vivent dans les écrans
 * transversaux de l'équipe, que les stories US-577 et US-578 refondent. L'onglet existe déjà, à son adresse, et dit
 * honnêtement où lire ces informations aujourd'hui — en ne proposant que les écrans ouverts à la personne.
 */
@Component({
  selector: 'ts-onglet-de-renvoi',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  template: `
    <section class="ts-carte" aria-labelledby="titre-du-renvoi">
      <div class="ts-carte__entete">
        <h2 id="titre-du-renvoi">{{ t(definition().titre) }}</h2>
      </div>
      <div class="ts-carte__corps corps">
        <p class="precision">{{ t(definition().precision) }}</p>
        <ul class="liens">
          @for (destination of destinations(); track destination.chemin) {
            <li>
              <a class="ts-bouton" [routerLink]="destination.chemin">{{ t(destination.cle) }}</a>
            </li>
          }
        </ul>
      </div>
    </section>
  `,
  styles: `
    .corps {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
    }

    .precision {
      margin: 0;
    }

    .liens {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      margin: 0;
      padding: 0;
      list-style: none;
    }
  `,
})
export class OngletDeRenvoi {
  protected readonly t = libellesDeLEcran(LIBELLES_ONGLET_DE_RENVOI);
  private readonly ecrans = inject(EcransOuverts);
  private readonly contexte = inject(ContexteUtilisateur);

  /** Donné par la route de l'onglet (`data.renvoi`). */
  readonly renvoi = input.required<Renvoi>();

  protected readonly definition = computed(() => RENVOIS[this.renvoi()]);
  protected readonly destinations = computed(() =>
    this.definition().destinations.filter((destination) => ecranOffert(this.ecrans, this.contexte, destination.chemin)),
  );

  constructor() {
    void this.ecrans.charger();
  }
}
