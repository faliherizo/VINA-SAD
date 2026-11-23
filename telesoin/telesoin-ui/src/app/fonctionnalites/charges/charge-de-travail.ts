import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { STYLES_DES_HORAIRES } from '../horaires/styles-horaires';
import { ChargeDeTravail, Heures, ServiceCharges, enHeures, refusEnClair, tauxEnClair } from './service-charges';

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
  imports: [FormsModule],
  styles: [STYLES_DES_HORAIRES, STYLES_DES_CHARGES],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Charge de travail</h1>
        <p class="ts-entete-page__precision">
          Heures planifiées et heures réalisées d'une équipe et de chacun de ses intervenants.
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-filtres">
      <div class="ts-carte__entete">
        <h2 id="titre-filtres">Période et filtres</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="barre" (ngSubmit)="charger()" aria-label="Choisir la période et les filtres">
          <div class="champ">
            <label for="travail-equipe">Équipe</label>
            <select id="travail-equipe" class="ts-champ__controle" name="equipe" [(ngModel)]="equipe">
              @for (choix of charge()?.equipes ?? []; track choix.id) {
                <option [value]="choix.id">{{ choix.libelle }}</option>
              }
            </select>
          </div>
          <div class="champ">
            <label for="travail-du">Du</label>
            <input id="travail-du" class="ts-champ__controle" type="date" name="du" [(ngModel)]="du" />
          </div>
          <div class="champ">
            <label for="travail-au">Au</label>
            <input id="travail-au" class="ts-champ__controle" type="date" name="au" [(ngModel)]="au" />
          </div>
          <div class="champ">
            <label for="travail-territoire">Territoire de l'usager</label>
            <select id="travail-territoire" class="ts-champ__controle" name="territoire" [(ngModel)]="territoire">
              <option value="">Tous les territoires</option>
              @for (choix of charge()?.territoires ?? []; track choix.id) {
                <option [value]="choix.id">{{ choix.libelle }}</option>
              }
            </select>
          </div>
          <div class="champ">
            <label for="travail-mode">Type d'activité</label>
            <select id="travail-mode" class="ts-champ__controle" name="mode" [(ngModel)]="mode">
              <option value="">Tous les types</option>
              @for (choix of charge()?.modes ?? []; track choix.id) {
                <option [value]="choix.id">{{ choix.libelle }}</option>
              }
            </select>
          </div>
          <button type="submit" class="ts-bouton ts-bouton--principal">Afficher</button>
        </form>
        @if (erreur()) {
          <p class="erreur" role="alert">{{ erreur() }}</p>
        }
        @if (charge(); as c) {
          <p class="totaux">
            Du {{ c.du }} au {{ c.au }} — équipe : {{ resume(c.deLEquipe) }}.
            Activités sans intervenant assigné : {{ resume(c.nonAssignees) }}.
          </p>
          <p class="note">
            Heures directes avec l'usager : celles des types d'activité marqués « direct » au référentiel des modes
            d'intervention (visite, appel, téléconsultation…); les autres sont indirectes.
          </p>
        }
      </div>
    </section>

    @if (charge(); as c) {
      <section class="ts-carte" aria-labelledby="titre-intervenants">
        <div class="ts-carte__entete">
          <h2 id="titre-intervenants">Par intervenant</h2>
        </div>
        <div class="ts-carte__corps">
          <div class="ts-tableau-cadre" tabindex="0" role="region" aria-labelledby="titre-intervenants">
            <table class="ts-tableau">
              <caption class="ts-lecteur-ecran">Heures planifiées et réalisées par intervenant</caption>
              <thead>
                <tr>
                  <th scope="col">Intervenant</th>
                  <th scope="col" class="nombre">Planifié</th>
                  <th scope="col" class="nombre">Réalisé</th>
                  <th scope="col" class="nombre">Écart</th>
                  <th scope="col" class="nombre">Taux</th>
                  <th scope="col" class="nombre">Direct planifié</th>
                  <th scope="col" class="nombre">Direct réalisé</th>
                  <th scope="col" class="nombre">Activités</th>
                </tr>
              </thead>
              <tbody>
                @for (ligne of c.intervenants; track ligne.intervenant) {
                  <tr>
                    <th scope="row">
                      {{ ligne.intervenant }}{{ ligne.membre ? '' : ' (hors équipe)' }}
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
                  <tr><td colspan="8">Aucun intervenant dans cette équipe.</td></tr>
                }
              </tbody>
            </table>
          </div>
          <p class="note">
            Chaque intervenant compte toutes les activités où il est assigné, celles d'une autre équipe comprises;
            une intervention conjointe compte pour chacun.
          </p>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-modes">
        <div class="ts-carte__entete">
          <h2 id="titre-modes">Par type d'activité</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste" aria-label="Heures par type d'activité">
            @for (ligne of c.parMode; track ligne.mode.id) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ ligne.mode.libelle }}</p>
                  <p class="detail">{{ resume(ligne.heures) }}</p>
                </div>
              </li>
            } @empty {
              <li class="vide">Aucune activité sur cette période.</li>
            }
          </ul>
        </div>
      </section>
    }
  `,
})
export class ChargeDeTravailEcran {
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
    return `${enHeures(heures.minutesPlanifiees)} planifiées, ${enHeures(heures.minutesRealisees)} réalisées `
      + `(${tauxEnClair(heures.tauxDeRealisation)}), ${heures.activites} activité(s); directes avec l'usager : `
      + `${enHeures(heures.directesPlanifiees)} planifiées, ${enHeures(heures.directesRealisees)} réalisées`;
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
      this.annonce.set(`Charge de travail du ${charge.du} au ${charge.au} affichée.`);
    } catch (erreur) {
      this.erreur.set(refusEnClair(erreur));
    }
  }
}
