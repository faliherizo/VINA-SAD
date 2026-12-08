import { DateRegionale, NombreRegional } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, OnInit, inject } from '@angular/core';

import { TuileIndicateur } from '../../partage/tuile-indicateur';
import { ServiceUtilisation } from './service-utilisation';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_UTILISATION } from './libelles-utilisation';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';

/**
 * Utilisation de la plateforme — section 12 de l'avis (lot A).
 *
 * <p>Le compteur d'intervenants actifs y est mesuré depuis le journal, jamais déclaré. La définition
 * retenue est affichée avec le chiffre : un indicateur dont on ignore la règle de calcul se prête à
 * toutes les lectures, et donc à aucune décision.
 */
@Component({
  selector: 'ts-utilisation',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Pagination, TuileIndicateur, DateRegionale, NombreRegional],
  template: `
    <section class="entete">
      <div>
        <h1>{{ t('ecran.utilisation.utilisation-de-la-plateforme') }}</h1>
        <p class="sous-titre">
          {{ t('ecran.utilisation.mesuree-depuis-le-journal-des-actes') }}
        </p>
      </div>

      <div class="periodes" role="group" [attr.aria-label]="t('ecran.utilisation.periode-de-reference')">
        @for (periode of periodes; track periode.jours) {
          <button
            type="button"
            class="ts-bouton periode"
            [class.periode--active]="service.joursDeReference() === periode.jours"
            [attr.aria-pressed]="service.joursDeReference() === periode.jours"
            (click)="service.changerLaPeriode(periode.jours)"
          >
            {{ periode.libelle }}
          </button>
        }
      </div>
    </section>

    @if (service.enChargement() && !service.utilisation()) {
      <div class="ts-squelette squelette-bloc"></div>
    } @else if (service.utilisation(); as utilisation) {
      <section class="indicateurs" [attr.aria-label]="t('ecran.utilisation.indicateurs-d-utilisation')">
        <ts-tuile-indicateur
          [intitule]="t('ecran.utilisation.intervenants-actifs')"
          [valeur]="utilisation.intervenantsActifs"
          precision="section 12"
        />
        <ts-tuile-indicateur
          [intitule]="t('ecran.utilisation.actes-cliniques')"
          [valeur]="(utilisation.actesCliniques | number: '1.0-0') ?? 0"
        />
        <ts-tuile-indicateur
          [intitule]="t('ecran.utilisation.actes-journalises')"
          [valeur]="(utilisation.actesTotaux | number: '1.0-0') ?? 0"
          [precision]="t('ecran.utilisation.consultations-comprises')"
        />
      </section>

      @if (service.chargeDIntervention(); as charge) {
        <section class="indicateurs" [attr.aria-label]="t('ecran.utilisation.charge-d-intervention')">
          <ts-tuile-indicateur
            [intitule]="t('ecran.utilisation.notes-d-intervention')"
            [valeur]="charge.nombreDeNotes"
            [precision]="t('ecran.utilisation.documentees-sur-la-periode')"
          />
          <ts-tuile-indicateur
            [intitule]="t('ecran.utilisation.temps-d-intervention')"
            [valeur]="t('ecran.utilisation.min', { dureeTotaleMinutes: charge.dureeTotaleMinutes })"
            [precision]="t('ecran.utilisation.cumule-section-12')"
          />
          <ts-tuile-indicateur
            [intitule]="t('ecran.utilisation.usagers-rejoints')"
            [valeur]="charge.usagersRejoints"
            [precision]="t('ecran.utilisation.personnes-distinctes')"
          />
        </section>
      }

      <!--
        Les appels ont leur propre section : imbriqués dans la charge d'intervention, ils
        disparaissaient avec elle, alors qu'ils relèvent d'une autre permission.
      -->
      @if (service.compteursDAppels(); as appels) {
        <section class="indicateurs" [attr.aria-label]="t('ecran.utilisation.appels')">
          <ts-tuile-indicateur
            [intitule]="t('ecran.utilisation.appels-aboutis')"
            [valeur]="appels.aboutis"
            precision="sur {{ appels.ouverts }} ouverts"
          />
          <ts-tuile-indicateur
            [intitule]="t('ecran.utilisation.appels-manques')"
            [valeur]="appels.manques"
            [saillante]="appels.manques > appels.aboutis"
            [precision]="t('ecran.utilisation.sans-reponse-ou-annules')"
          />
          <ts-tuile-indicateur
            [intitule]="t('ecran.utilisation.temps-d-appel')"
            [valeur]="t('ecran.utilisation.min', { dureeTotaleMinutes: appels.dureeTotaleMinutes })"
            [precision]="t('ecran.utilisation.cumule-sur-la-periode')"
          />
        </section>
      }

      @if (service.compteursIncomplets()) {
        <p class="definition" role="note">
          {{ t('ecran.utilisation.certains-compteurs-ne-sont-pas-affiches-ils') }}
        </p>
      }

      <!--
        Le décompte des licences ferme la section 12 de l'avis.

        Il est affiché avec les postes inutilisés, et non seulement avec les postes ouverts : le
        chiffre qui appelle une décision est celui des accès payés que personne n'utilise, et il
        n'apparaît nulle part si l'on ne montre que le total.
      -->
      @if (service.licences(); as licences) {
        <section class="indicateurs" [attr.aria-label]="t('ecran.utilisation.licences-d-intervenants')">
          <ts-tuile-indicateur
            [intitule]="t('ecran.utilisation.postes-ouverts')"
            [valeur]="licences.postesOuverts"
            [precision]="t('ecran.utilisation.comptes-actifs-portant-un-role-professionnel')"
          />
          <ts-tuile-indicateur
            [intitule]="t('ecran.utilisation.postes-occupes')"
            [valeur]="licences.postesOccupes"
            [precision]="t('ecran.utilisation.connectes-dans-les-derniers-jours', { joursDeReference: licences.joursDeReference })"
          />
          <ts-tuile-indicateur
            [intitule]="t('ecran.utilisation.postes-inutilises')"
            [valeur]="licences.postesInutilises"
            [precision]="t('ecran.utilisation.licences-qui-pourraient-etre-rendues')"
            [saillante]="licences.postesInutilises > 0"
          />
          <ts-tuile-indicateur
            [intitule]="t('ecran.utilisation.postes-suspendus')"
            [valeur]="licences.postesSuspendus"
            [precision]="t('ecran.utilisation.comptes-desactives-comptes-a-part')"
          />
        </section>

        <p class="definition">
          <strong>{{ t('ecran.utilisation.licences') }}</strong> {{ licences.definitionRetenue }}
        </p>
      }

      <!--
        Les six compteurs que la section 12 exige « en temps réel ». Ils disent l'état du moment
        et ne suivent pas la période choisie : un usager suivi aujourd'hui l'est, quelle que soit
        la fenêtre du relevé.
      -->
      @if (service.volumetrie(); as volumetrie) {
        <section class="indicateurs" [attr.aria-label]="t('ecran.utilisation.volumetrie-de-l-etablissement')">
          <ts-tuile-indicateur
            [intitule]="t('ecran.utilisation.usagers-recrutes')"
            [valeur]="volumetrie.usagersUniquesRecrutes"
            [precision]="t('ecran.utilisation.usagers-uniques-depuis-le-debut')"
          />
          <ts-tuile-indicateur
            [intitule]="t('ecran.utilisation.usagers-suivis')"
            [valeur]="volumetrie.usagersActifsSimultanement"
            [precision]="t('ecran.utilisation.suivis-actifs-en-ce-moment')"
          />
          @if (volumetrie.compteursDeParcDisponibles) {
            <ts-tuile-indicateur
              [intitule]="t('ecran.utilisation.appareils-actifs')"
              [valeur]="volumetrie.appareilsActifs"
              [precision]="t('ecran.utilisation.sur-au-parc', { appareilsTotal: volumetrie.appareilsTotal })"
            />
            <ts-tuile-indicateur
              [intitule]="t('ecran.utilisation.appareils-en-reserve')"
              [valeur]="volumetrie.appareilsEnReserve"
              [precision]="t('ecran.utilisation.prets-a-etre-attribues')"
            />
            <ts-tuile-indicateur
              [intitule]="t('ecran.utilisation.reattributions')"
              [valeur]="volumetrie.appareilsReattribues"
              [precision]="t('ecran.utilisation.appareils-remis-a-un-autre-usager')"
            />
            <ts-tuile-indicateur
              [intitule]="t('ecran.utilisation.appareils-indisponibles')"
              [valeur]="volumetrie.appareilsIndisponibles"
              [precision]="t('ecran.utilisation.en-defaut-ou-perdus')"
              [saillante]="volumetrie.appareilsIndisponibles > 0"
            />
          }
        </section>

        <p class="definition">
          <strong>{{ t('ecran.utilisation.volumetrie') }}</strong> {{ t('ecran.utilisation.etat-de-l-etablissement-au-moment') }}
        </p>
      }

      <p class="definition">
        <strong>{{ t('ecran.utilisation.definition-retenue') }}</strong> {{ utilisation.definitionRetenue }}
        <span class="definition__periode">
          {{ t('ecran.utilisation.periode', { debut: (utilisation.debut | date: 'medium'), fin: (utilisation.fin | date: 'medium') }) }}
        </span>
      </p>

      <section class="ts-carte bloc" [attr.aria-label]="t('ecran.utilisation.repartition-des-actes')">
        <h2>{{ t('ecran.utilisation.repartition-des-actes') }}</h2>
        @if (service.repartitionTriee().length === 0) {
          <p class="vide">{{ t('ecran.utilisation.aucun-acte-journalise-sur-la-periode') }}</p>
        } @else {
          <ul class="repartition">
            @for (ligne of pagesDeLaRepartition.elements(); track ligne.acte) {
              <li class="acte">
                <span class="acte__intitule">
                  {{ ligne.libelle }}
                  @if (ligne.clinique) {
                    <span class="ts-badge ts-badge--information">{{ t('ecran.utilisation.clinique') }}</span>
                  }
                </span>
                <span class="acte__barre" aria-hidden="true">
                  <span class="acte__remplissage" [style.width.%]="proportion(ligne.occurrences)">
                  </span>
                </span>
                <span class="acte__valeur ts-chiffres">
                  {{ ligne.occurrences | number: '1.0-0' }}
                </span>
              </li>
            }
          </ul>
          <ts-pagination [pagination]="pagesDeLaRepartition" [objet]="t('ecran.utilisation.repartition-des-actes')" />
        }
      </section>

      <section class="ts-carte bloc" [attr.aria-label]="t('ecran.utilisation.activite-par-intervenant')">
        <h2>{{ t('ecran.utilisation.activite-par-intervenant') }}</h2>
        @if (utilisation.auteurs.length === 0) {
          <p class="vide">{{ t('ecran.utilisation.aucun-intervenant-n-a-agi-sur-la-periode') }}</p>
        } @else {
          <div class="tableau-defilant">
            <table>
              <caption class="ts-lecteur-ecran">
                {{ t('ecran.utilisation.actes-par-intervenant-sur-jours', { joursDeReference: utilisation.joursDeReference }) }}
              </caption>
              <thead>
                <tr>
                  <th scope="col">{{ t('ecran.utilisation.intervenant') }}</th>
                  <th scope="col" class="numerique">{{ t('ecran.utilisation.actes-cliniques') }}</th>
                  <th scope="col" class="numerique">{{ t('ecran.utilisation.actes-journalises') }}</th>
                </tr>
              </thead>
              <tbody>
                @for (auteur of pagesDesAuteurs.elements(); track auteur.auteur) {
                  <tr>
                    <td>{{ auteur.auteur }}</td>
                    <td class="ts-chiffres numerique">
                      {{ auteur.actesCliniques | number: '1.0-0' }}
                    </td>
                    <td class="ts-chiffres numerique">
                      {{ auteur.actesTotaux | number: '1.0-0' }}
                    </td>
                  </tr>
                }
              </tbody>
            </table>
            <ts-pagination [pagination]="pagesDesAuteurs" [objet]="t('ecran.utilisation.activite-par-intervenant')" />
          </div>
        }
      </section>
    } @else {
      <div class="ts-carte ts-etat-vide">
        <strong>{{ t('ecran.utilisation.utilisation-indisponible') }}</strong>
        <span>{{ t('ecran.utilisation.ce-releve-est-reserve-aux-profils-de-pilotage') }}</span>
      </div>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

    .entete {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-start;
      justify-content: space-between;
      gap: var(--ts-espace-5);
    }

    .sous-titre {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
    }

    .periodes {
      display: flex;
      flex-wrap: wrap;
      /* 8 px entre périodes et jusqu'au bord du bandeau (ADR-0146). */
      gap: var(--ts-espace-2);
      padding: var(--ts-espace-2);
      background: var(--ts-surface-attenuee);
      border-radius: var(--ts-rayon-m);
    }

    .periode {
      border-color: transparent;
      background: transparent;
    }

    .periode--active {
      background: var(--ts-surface);
      border-color: var(--ts-bordure-forte);
      box-shadow: var(--ts-ombre-1);
    }

    .indicateurs {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
    }

    .definition {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .definition__periode {
      display: block;
      color: var(--ts-texte-discret);
    }

    .ts-carte {
      padding: var(--ts-espace-4) var(--ts-espace-5);
    }

    .bloc {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
    }

    .bloc h2 {
      margin: 0;
      font-size: var(--ts-taille-m);
    }

    .repartition {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .acte {
      display: grid;
      grid-template-columns: minmax(min(10rem, 100%), 18rem) minmax(0, 1fr) 5rem;
      align-items: center;
      gap: var(--ts-espace-3);
      font-size: var(--ts-taille-s);
    }

    .acte__intitule {
      display: flex;
      /* Le badge « clinique » passe sous le libellé quand la colonne manque de place : sous l'espacement
         de texte de 1.4.12, à 320 px, il débordait sur le nombre d'occurrences (ADR-0146). */
      flex-wrap: wrap;
      min-width: 0;
      align-items: center;
      gap: var(--ts-espace-2);
    }

    .acte__barre {
      height: 0.5rem;
      background: var(--ts-surface-attenuee);
      border-radius: var(--ts-rayon-s);
      overflow: hidden;
    }

    .acte__remplissage {
      display: block;
      height: 100%;
      background: var(--ts-accent);
    }

    .acte__valeur {
      text-align: right;
    }

    /* Le tableau défile dans son propre cadre : la page ne défile jamais latéralement.

       « contain: paint » est indispensable, et non décoratif : avec « overflow-x: auto » seul, le
       débordement du tableau remontait jusqu'à la racine du document, qui se mettait à défiler
       horizontalement — 458 px de dérive sur un téléphone, alors que le cadre, lui, était bien
       dimensionné. Déclarer que la peinture est confinée à la boîte supprime cette propagation
       sans rien retirer au défilement intérieur. */
    .tableau-defilant {
      overflow-x: auto;
      contain: paint;
      min-width: 0;
      max-width: 100%;
    }

    table {
      width: 100%;
      border-collapse: collapse;
      font-size: var(--ts-taille-s);
    }

    th {
      padding: var(--ts-espace-2) var(--ts-espace-3);
      text-align: left;
      font-size: var(--ts-taille-xs);
      font-weight: var(--ts-graisse-moyenne);
      color: var(--ts-texte-discret);
      text-transform: uppercase;
      letter-spacing: 0.04em;
      border-bottom: 1px solid var(--ts-bordure);
      white-space: nowrap;
    }

    td {
      padding: var(--ts-espace-2) var(--ts-espace-3);
      border-bottom: 1px solid var(--ts-bordure);
    }

    tbody tr:last-child td {
      border-bottom: none;
    }

    .numerique {
      text-align: right;
    }

    .vide {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .squelette-bloc {
      height: 14rem;
    }

    @media (max-width: 48rem) {
      .acte {
        grid-template-columns: minmax(0, 1fr) 4rem;
      }

      .acte__barre {
        grid-column: 1 / -1;
        order: 3;
      }
    }
  `,
})
export class Utilisation implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_UTILISATION);
  protected readonly pagesDesAuteurs = new PaginationLocale(() => this.service.utilisation()?.auteurs);
  protected readonly pagesDeLaRepartition = new PaginationLocale(() => this.service.repartitionTriee());
  protected readonly service = inject(ServiceUtilisation);

  protected readonly periodes: readonly { jours: number; libelle: string }[] = [
    { jours: 7, libelle: '7 jours' },
    { jours: 30, libelle: '30 jours' },
    { jours: 90, libelle: '90 jours' },
  ];

  ngOnInit(): void {
    void this.service.rafraichir();
  }

  protected proportion(occurrences: number): number {
    const maximum = this.service.occurrencesMaximales();
    return maximum === 0 ? 0 : Math.round((occurrences / maximum) * 100);
  }
}
