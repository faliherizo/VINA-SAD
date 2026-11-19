import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ServiceFicheUsager, VersionDeLaFiche } from './service-fiche-usager';

/**
 * Historique de la fiche (critère 3.4 du Devis, ADR-0018 et ADR-0026) : chaque modification de la
 * fiche ou de l'identité, avec son auteur, sa date et son heure, et chaque champ changé avant et
 * après. L'historique ne se corrige pas : il dit ce qui a été écrit, par qui et quand.
 *
 * <p>Avant et après sont posés en colonnes d'un tableau, non côte à côte en couleurs : la différence se
 * lit par l'intitulé de colonne, sans dépendre de la couleur.
 */
@Component({
  selector: 'ts-historique-de-la-fiche',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, RouterLink],
  styles: `
    .fil {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2);
      margin-bottom: var(--ts-espace-4);
      font-size: var(--ts-taille-s);
    }

    /* Cibles d'au moins 44 px, liens du fil d'Ariane compris. */
    .fil a {
      display: inline-flex;
      align-items: center;
      min-height: var(--ts-cible-min);
    }

    .ts-carte + .ts-carte {
      margin-top: var(--ts-espace-5);
    }

    .valeur {
      white-space: pre-line;
      overflow-wrap: anywhere;
    }

    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
    }
  `,
  template: `
    <nav class="fil" aria-label="Fil d'Ariane">
      <a routerLink="/registre-usagers">Usagers</a>
      <span aria-hidden="true">›</span>
      <a [routerLink]="['/usagers', identifiant(), 'fiche']">Fiche de l'usager</a>
      <span aria-hidden="true">›</span>
      <span>Historique</span>
    </nav>

    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Historique de la fiche</h1>
        <p class="ts-entete-page__precision">
          Chaque modification, la plus récente d'abord : qui, quand, et chaque champ avant et après.
        </p>
      </div>
    </header>

    @if (refus(); as raison) {
      <div class="ts-carte ts-etat-vide" role="status">
        <strong>Historique indisponible</strong>
        <span>{{ raison }}</span>
      </div>
    } @else if (versions(); as liste) {
      @for (version of liste; track version.numero) {
        <section class="ts-carte" [attr.aria-labelledby]="'version-' + version.numero">
          <div class="ts-carte__entete">
            <h2 [id]="'version-' + version.numero">
              Version {{ version.numero }} — {{ version.survenueA | date: 'd MMMM y, HH:mm' }}
            </h2>
            <span class="ts-etiquette">par {{ version.auteur }}</span>
          </div>
          <div class="ts-carte__corps">
            <div class="ts-tableau-cadre">
              <table class="ts-tableau">
                <caption class="ts-lecteur-ecran">Champs changés par la version {{ version.numero }}</caption>
                <thead>
                  <tr>
                    <th scope="col">Champ</th>
                    <th scope="col">Avant</th>
                    <th scope="col">Après</th>
                  </tr>
                </thead>
                <tbody>
                  @for (changement of version.changements; track changement.champ) {
                    <tr>
                      <th scope="row">{{ changement.libelle }}</th>
                      <td class="valeur">{{ changement.avant ?? '(vide)' }}</td>
                      <td class="valeur">{{ changement.apres ?? '(vide)' }}</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          </div>
        </section>
      } @empty {
        <p class="vide">Aucune modification depuis la création de la fiche.</p>
      }
    } @else {
      <div class="ts-squelette" aria-hidden="true"></div>
    }
  `,
})
export class HistoriqueDeLaFiche {
  private readonly service = inject(ServiceFicheUsager);

  /** Identifiant de l'usager, tiré de l'adresse. */
  readonly identifiant = input.required<string>();

  protected readonly versions = signal<readonly VersionDeLaFiche[] | null>(null);
  protected readonly refus = signal<string | null>(null);

  constructor() {
    effect(() => {
      void this.charger(this.identifiant());
    });
  }

  private async charger(identifiant: string): Promise<void> {
    try {
      this.versions.set(await this.service.historique(identifiant));
      this.refus.set(null);
    } catch {
      this.refus.set('L’historique de cette fiche ne peut pas être lu avec votre habilitation, ou elle n’existe pas.');
    }
  }
}
