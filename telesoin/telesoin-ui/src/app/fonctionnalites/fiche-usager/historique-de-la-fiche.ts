import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, effect, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';

import { ServiceFicheUsager, VersionDeLaFiche } from './service-fiche-usager';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_HISTORIQUE_DE_LA_FICHE } from './libelles-historique-de-la-fiche';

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
  imports: [DateRegionale, Pagination, RouterLink],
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
    <nav class="fil" [attr.aria-label]="t('ecran.historique-de-la-fiche.fil-d-ariane')">
      <a routerLink="/registre-usagers">{{ t('ecran.historique-de-la-fiche.usagers') }}</a>
      <span aria-hidden="true">›</span>
      <a [routerLink]="['/usagers', identifiant(), 'fiche']">{{ t('ecran.historique-de-la-fiche.fiche-de-l-usager') }}</a>
      <span aria-hidden="true">›</span>
      <span>{{ t('ecran.historique-de-la-fiche.historique') }}</span>
    </nav>

    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.historique-de-la-fiche.historique-de-la-fiche') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.historique-de-la-fiche.chaque-modification-la-plus-recente-d-abord') }}
        </p>
      </div>
    </header>

    @if (refus(); as raison) {
      <div class="ts-carte ts-etat-vide" role="status">
        <strong>{{ t('ecran.historique-de-la-fiche.historique-indisponible') }}</strong>
        <span>{{ raison }}</span>
      </div>
    } @else if (versions()) {
      @for (version of pagesDesVersions.elements(); track version.numero) {
        <section class="ts-carte" [attr.aria-labelledby]="'version-' + version.numero">
          <div class="ts-carte__entete">
            <h2 [id]="'version-' + version.numero">
              {{ t('ecran.historique-de-la-fiche.version', { numero: version.numero, survenueA: (version.survenueA | date: 'd MMMM y, HH:mm') }) }}
            </h2>
            <span class="ts-etiquette">{{ t('ecran.historique-de-la-fiche.par', { auteur: version.auteur }) }}</span>
          </div>
          <div class="ts-carte__corps">
            <div class="ts-tableau-cadre">
              <table class="ts-tableau">
                <caption class="ts-lecteur-ecran">{{ t('ecran.historique-de-la-fiche.champs-changes-par-la-version', { numero: version.numero }) }}</caption>
                <thead>
                  <tr>
                    <th scope="col">{{ t('ecran.historique-de-la-fiche.champ') }}</th>
                    <th scope="col">{{ t('ecran.historique-de-la-fiche.avant') }}</th>
                    <th scope="col">{{ t('ecran.historique-de-la-fiche.apres') }}</th>
                  </tr>
                </thead>
                <tbody>
                  @for (changement of version.changements; track changement.champ) {
                    <tr>
                      <th scope="row">{{ changement.libelle }}</th>
                      <td class="valeur">{{ changement.avant ?? t('ecran.historique-de-la-fiche.vide') }}</td>
                      <td class="valeur">{{ changement.apres ?? t('ecran.historique-de-la-fiche.vide') }}</td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          </div>
        </section>
      } @empty {
        <p class="vide">{{ t('ecran.historique-de-la-fiche.aucune-modification-depuis-la-creation') }}</p>
      }
      <ts-pagination [pagination]="pagesDesVersions" [objet]="t('ecran.historique-de-la-fiche.versions')" />
    } @else {
      <div class="ts-squelette" aria-hidden="true"></div>
    }
  `,
})
export class HistoriqueDeLaFiche {
  protected readonly t = libellesDeLEcran(LIBELLES_HISTORIQUE_DE_LA_FICHE);
  private readonly service = inject(ServiceFicheUsager);

  /** Identifiant de l'usager, tiré de l'adresse. */
  readonly identifiant = input.required<string>();

  protected readonly versions = signal<readonly VersionDeLaFiche[] | null>(null);
  /** Dix versions par page (ADR-0198) : l'historique d'une fiche suivie des années n'a pas de borne. */
  protected readonly pagesDesVersions = new PaginationLocale(() => this.versions());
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
      this.refus.set(this.t('ecran.historique-de-la-fiche.l-historique-de-cette-fiche-ne-peut-pas-etre'));
    }
  }
}
