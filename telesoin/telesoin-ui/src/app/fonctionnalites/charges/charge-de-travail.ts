import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { STYLES_DES_HORAIRES } from '../horaires/styles-horaires';
import { ChargeDeTravail, Heures, ServiceCharges, enHeures, refusEnClair, tauxEnClair } from './service-charges';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_CHARGE_DE_TRAVAIL } from './libelles-charge-de-travail';
import { LIBELLES_SERVICE_CHARGES } from './libelles-service-charges';
import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';

/** Mise en page commune aux deux écrans des charges : un tableau défile dans son cadre, jamais la page. */
export const STYLES_DES_CHARGES = `
  .erreur {
    margin: 0 0 var(--ts-espace-3);
    padding: var(--ts-espace-3);
    border: 1px solid var(--ts-critique);
    border-radius: var(--ts-rayon-m);
    overflow-wrap: anywhere;
  }

  .ts-tableau td.nombre,
  .ts-tableau th.nombre {
    text-align: right;
    white-space: nowrap;
  }

  .note {
    margin: var(--ts-espace-3) 0 0;
    color: var(--ts-texte-attenue);
    font-size: var(--ts-taille-s);
    overflow-wrap: anywhere;
  }

  .ts-champ__controle {
    min-height: 44px;
  }

  .barre .ts-bouton {
    min-height: 44px;
  }
`;

/**
 * La charge de travail d'une équipe et de chacun de ses intervenants (critère 5.9 du Devis, ADR-0045) : sur une
 * période d'au plus 92 jours, ce qui a été planifié contre ce qui a été rendu, par intervenant et par type
 * d'activité (mode d'intervention), filtrable par territoire de résidence de l'usager. Les heures directes avec
 * l'usager sont celles des types d'activité que l'établissement marque « direct » à son référentiel.
 */
@Component({
  selector: 'ts-charge-de-travail',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Pagination, AnnonceDuRefus, FormsModule],
  styles: [STYLES_DES_HORAIRES, STYLES_DES_CHARGES],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.charge-de-travail.charge-de-travail') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.charge-de-travail.heures-planifiees-et-heures-realisees') }}
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-filtres">
      <div class="ts-carte__entete">
        <h2 id="titre-filtres">{{ t('ecran.charge-de-travail.periode-et-filtres') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="barre" (ngSubmit)="charger()" [attr.aria-label]="t('ecran.charge-de-travail.choisir-la-periode-et-les-filtres')">
          <div class="champ">
            <label for="travail-equipe">{{ t('ecran.charge-de-travail.equipe') }}</label>
            <select id="travail-equipe" class="ts-champ__controle" name="equipe" [(ngModel)]="equipe">
              @for (choix of charge()?.equipes ?? []; track choix.id) {
                <option [value]="choix.id">{{ choix.libelle }}</option>
              }
            </select>
          </div>
          <div class="champ">
            <label for="travail-du">{{ t('ecran.charge-de-travail.du') }}</label>
            <input id="travail-du" class="ts-champ__controle" type="date" name="du" [(ngModel)]="du" />
          </div>
          <div class="champ">
            <label for="travail-au">{{ t('ecran.charge-de-travail.au') }}</label>
            <input id="travail-au" class="ts-champ__controle" type="date" name="au" [(ngModel)]="au" />
          </div>
          <div class="champ">
            <label for="travail-territoire">{{ t('ecran.charge-de-travail.territoire-de-l-usager') }}</label>
            <select id="travail-territoire" class="ts-champ__controle" name="territoire" [(ngModel)]="territoire">
              <option value="">{{ t('ecran.charge-de-travail.tous-les-territoires') }}</option>
              @for (choix of charge()?.territoires ?? []; track choix.id) {
                <option [value]="choix.id">{{ choix.libelle }}</option>
              }
            </select>
          </div>
          <div class="champ">
            <label for="travail-mode">{{ t('ecran.charge-de-travail.type-d-activite') }}</label>
            <select id="travail-mode" class="ts-champ__controle" name="mode" [(ngModel)]="mode">
              <option value="">{{ t('ecran.charge-de-travail.tous-les-types') }}</option>
              @for (choix of charge()?.modes ?? []; track choix.id) {
                <option [value]="choix.id">{{ choix.libelle }}</option>
              }
            </select>
          </div>
          <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.charge-de-travail.afficher') }}</button>
        </form>
        @if (erreur()) {
          <p class="erreur" role="alert" [tsRefusDuServeur]="erreur()">{{ erreur() }}</p>
        }
        @if (charge(); as c) {
          <p class="totaux">
            {{ t('ecran.charge-de-travail.du-au-equipe-activites-sans-intervenant', { du: c.du, au: c.au, resume: resume(c.deLEquipe), resume2: resume(c.nonAssignees) }) }}
          </p>
          <p class="note">
            {{ t('ecran.charge-de-travail.heures-directes-avec-l-usager-celles-des-types') }}
          </p>
        }
      </div>
    </section>

    @if (charge(); as c) {
      <section class="ts-carte" aria-labelledby="titre-intervenants">
        <div class="ts-carte__entete">
          <h2 id="titre-intervenants">{{ t('ecran.charge-de-travail.par-intervenant') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <div class="ts-tableau-cadre" tabindex="0" role="region" aria-labelledby="titre-intervenants">
            <table class="ts-tableau">
              <caption class="ts-lecteur-ecran">{{ t('ecran.charge-de-travail.heures-planifiees-et-realisees-par-intervenant') }}</caption>
              <thead>
                <tr>
                  <th scope="col">{{ t('ecran.charge-de-travail.intervenant') }}</th>
                  <th scope="col" class="nombre">{{ t('ecran.charge-de-travail.planifie') }}</th>
                  <th scope="col" class="nombre">{{ t('ecran.charge-de-travail.realise') }}</th>
                  <th scope="col" class="nombre">{{ t('ecran.charge-de-travail.ecart') }}</th>
                  <th scope="col" class="nombre">{{ t('ecran.charge-de-travail.taux') }}</th>
                  <th scope="col" class="nombre">{{ t('ecran.charge-de-travail.direct-planifie') }}</th>
                  <th scope="col" class="nombre">{{ t('ecran.charge-de-travail.direct-realise') }}</th>
                  <th scope="col" class="nombre">{{ t('ecran.charge-de-travail.activites') }}</th>
                </tr>
              </thead>
              <tbody>
                @for (ligne of pagesDesIntervenants.elements(); track ligne.intervenant) {
                  <tr>
                    <th scope="row">
                      {{ ligne.intervenant }}{{ (ligne.membre ? '' : ' ' + t('ecran.charge-de-travail.hors-equipe')) }}
                    </th>
                    <td class="nombre">{{ duree(ligne.heures.minutesPlanifiees) }}</td>
                    <td class="nombre">{{ duree(ligne.heures.minutesRealisees) }}</td>
                    <td class="nombre">{{ duree(ligne.heures.ecartMinutes) }}</td>
                    <td class="nombre">{{ taux(ligne.heures.tauxDeRealisation) }}</td>
                    <td class="nombre">{{ duree(ligne.heures.directesPlanifiees) }}</td>
                    <td class="nombre">{{ duree(ligne.heures.directesRealisees) }}</td>
                    <td class="nombre">{{ ligne.heures.activites }}</td>
                  </tr>
                } @empty {
                  <tr><td colspan="8">{{ t('ecran.charge-de-travail.aucun-intervenant-dans-cette-equipe') }}</td></tr>
                }
              </tbody>
            </table>
          </div>
          <ts-pagination [pagination]="pagesDesIntervenants" [objet]="t('ecran.charge-de-travail.heures-planifiees-et-realisees-par-intervenant')" />
          <p class="note">
            {{ t('ecran.charge-de-travail.chaque-intervenant-compte-toutes-les-activites') }}
          </p>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-modes">
        <div class="ts-carte__entete">
          <h2 id="titre-modes">{{ t('ecran.charge-de-travail.par-type-d-activite') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste" [attr.aria-label]="t('ecran.charge-de-travail.heures-par-type-d-activite')">
            @for (ligne of c.parMode; track ligne.mode.id) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ ligne.mode.libelle }}</p>
                  <p class="detail">{{ resume(ligne.heures) }}</p>
                </div>
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.charge-de-travail.aucune-activite-sur-cette-periode') }}</li>
            }
          </ul>
        </div>
      </section>
    }
  `,
})
export class ChargeDeTravailEcran {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_CHARGE_DE_TRAVAIL, ...LIBELLES_SERVICE_CHARGES });
  protected readonly pagesDesIntervenants = new PaginationLocale(() => this.charge()?.intervenants);
  private readonly service = inject(ServiceCharges);

  protected readonly duree = enHeures;
  protected readonly taux = tauxEnClair;
  protected readonly charge = signal<ChargeDeTravail | null>(null);
  protected readonly erreur = signal('');
  protected readonly annonce = signal('');

  protected equipe = '';
  protected du = '';
  protected au = '';
  protected territoire = '';
  protected mode = '';

  constructor() {
    void this.charger();
  }

  protected resume(heures: Heures): string {
    return this.t('ecran.charge-de-travail.planifiees-realisees-activite-s-directes', { enHeures: enHeures(heures.minutesPlanifiees), enHeures2: enHeures(heures.minutesRealisees), tauxEnClair: tauxEnClair(heures.tauxDeRealisation), activites: heures.activites, enHeures3: enHeures(heures.directesPlanifiees), enHeures4: enHeures(heures.directesRealisees) });
  }

  protected async charger(): Promise<void> {
    this.erreur.set('');
    try {
      const charge = await this.service.travail({
        equipe: this.equipe || undefined, du: this.du || undefined, au: this.au || undefined,
        territoire: this.territoire || undefined, mode: this.mode || undefined,
      });
      this.charge.set(charge);
      this.equipe = charge.equipe ?? '';
      this.du = charge.du;
      this.au = charge.au;
      this.annonce.set(this.t('ecran.charge-de-travail.charge-de-travail-du-au-affichee', { du: charge.du, au: charge.au }));
    } catch (erreur) {
      this.erreur.set(refusEnClair(erreur, this.t));
    }
  }
}
