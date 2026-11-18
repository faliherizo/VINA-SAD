import { DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, inject } from '@angular/core';

import { TuileIndicateur } from '../../partage/tuile-indicateur';
import { ServiceUtilisation } from './service-utilisation';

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
  imports: [TuileIndicateur, DatePipe, DecimalPipe],
  template: `
    <section class="entete">
      <div>
        <h1>Utilisation de la plateforme</h1>
        <p class="sous-titre">
          Mesurée depuis le journal des actes, pour la période de référence choisie.
        </p>
      </div>

      <div class="periodes" role="group" aria-label="Période de référence">
        @for (periode of periodes; track periode.jours) {
          <button
            type="button"
            class="ts-bouton ts-bouton--compact periode"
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
      <section class="indicateurs" aria-label="Indicateurs d'utilisation">
        <ts-tuile-indicateur
          intitule="Intervenants actifs"
          [valeur]="utilisation.intervenantsActifs"
          precision="section 12"
        />
        <ts-tuile-indicateur
          intitule="Actes cliniques"
          [valeur]="(utilisation.actesCliniques | number: '1.0-0') ?? 0"
        />
        <ts-tuile-indicateur
          intitule="Actes journalisés"
          [valeur]="(utilisation.actesTotaux | number: '1.0-0') ?? 0"
          precision="consultations comprises"
        />
      </section>

      @if (service.chargeDIntervention(); as charge) {
        <section class="indicateurs" aria-label="Charge d'intervention">
          <ts-tuile-indicateur
            intitule="Notes d'intervention"
            [valeur]="charge.nombreDeNotes"
            precision="documentées sur la période"
          />
          <ts-tuile-indicateur
            intitule="Temps d'intervention"
            [valeur]="charge.dureeTotaleMinutes + ' min'"
            precision="cumulé, section 12"
          />
          <ts-tuile-indicateur
            intitule="Usagers rejoints"
            [valeur]="charge.usagersRejoints"
            precision="personnes distinctes"
          />
        </section>
      }

      <!--
        Les appels ont leur propre section : imbriqués dans la charge d'intervention, ils
        disparaissaient avec elle, alors qu'ils relèvent d'une autre permission.
      -->
      @if (service.compteursDAppels(); as appels) {
        <section class="indicateurs" aria-label="Appels">
          <ts-tuile-indicateur
            intitule="Appels aboutis"
            [valeur]="appels.aboutis"
            precision="sur {{ appels.ouverts }} ouverts"
          />
          <ts-tuile-indicateur
            intitule="Appels manqués"
            [valeur]="appels.manques"
            [saillante]="appels.manques > appels.aboutis"
            precision="sans réponse ou annulés"
          />
          <ts-tuile-indicateur
            intitule="Temps d'appel"
            [valeur]="appels.dureeTotaleMinutes + ' min'"
            precision="cumulé sur la période"
          />
        </section>
      }

      @if (service.compteursIncomplets()) {
        <p class="definition" role="note">
          Certains compteurs ne sont pas affichés : ils relèvent d'une fonction qui n'est pas
          offerte à votre établissement ou que votre habilitation n'ouvre pas.
        </p>
      }

      <!--
        Le décompte des licences ferme la section 12 de l'avis.

        Il est affiché avec les postes inutilisés, et non seulement avec les postes ouverts : le
        chiffre qui appelle une décision est celui des accès payés que personne n'utilise, et il
        n'apparaît nulle part si l'on ne montre que le total.
      -->
      @if (service.licences(); as licences) {
        <section class="indicateurs" aria-label="Licences d'intervenants">
          <ts-tuile-indicateur
            intitule="Postes ouverts"
            [valeur]="licences.postesOuverts"
            precision="Comptes actifs portant un rôle professionnel"
          />
          <ts-tuile-indicateur
            intitule="Postes occupés"
            [valeur]="licences.postesOccupes"
            [precision]="'Connectés dans les ' + licences.joursDeReference + ' derniers jours'"
          />
          <ts-tuile-indicateur
            intitule="Postes inutilisés"
            [valeur]="licences.postesInutilises"
            precision="Licences qui pourraient être rendues"
            [saillante]="licences.postesInutilises > 0"
          />
          <ts-tuile-indicateur
            intitule="Postes suspendus"
            [valeur]="licences.postesSuspendus"
            precision="Comptes désactivés, comptés à part"
          />
        </section>

        <p class="definition">
          <strong>Licences :</strong> {{ licences.definitionRetenue }}
        </p>
      }

      <!--
        Les six compteurs que la section 12 exige « en temps réel ». Ils disent l'état du moment
        et ne suivent pas la période choisie : un usager suivi aujourd'hui l'est, quelle que soit
        la fenêtre du relevé.
      -->
      @if (service.volumetrie(); as volumetrie) {
        <section class="indicateurs" aria-label="Volumétrie de l'établissement">
          <ts-tuile-indicateur
            intitule="Usagers recrutés"
            [valeur]="volumetrie.usagersUniquesRecrutes"
            precision="Usagers uniques depuis le début"
          />
          <ts-tuile-indicateur
            intitule="Usagers suivis"
            [valeur]="volumetrie.usagersActifsSimultanement"
            precision="Suivis actifs en ce moment"
          />
          @if (volumetrie.compteursDeParcDisponibles) {
            <ts-tuile-indicateur
              intitule="Appareils actifs"
              [valeur]="volumetrie.appareilsActifs"
              [precision]="'Sur ' + volumetrie.appareilsTotal + ' au parc'"
            />
            <ts-tuile-indicateur
              intitule="Appareils en réserve"
              [valeur]="volumetrie.appareilsEnReserve"
              precision="Prêts à être attribués"
            />
            <ts-tuile-indicateur
              intitule="Réattributions"
              [valeur]="volumetrie.appareilsReattribues"
              precision="Appareils remis à un autre usager"
            />
            <ts-tuile-indicateur
              intitule="Appareils indisponibles"
              [valeur]="volumetrie.appareilsIndisponibles"
              precision="En défaut ou perdus"
              [saillante]="volumetrie.appareilsIndisponibles > 0"
            />
          }
        </section>

        <p class="definition">
          <strong>Volumétrie :</strong> état de l'établissement au moment de l'affichage, indépendant
          de la période choisie.
        </p>
      }

      <p class="definition">
        <strong>Définition retenue :</strong> {{ utilisation.definitionRetenue }}
        <span class="definition__periode">
          Période : du {{ utilisation.debut | date: 'medium' }} au
          {{ utilisation.fin | date: 'medium' }}.
        </span>
      </p>

      <section class="ts-carte bloc" aria-label="Répartition des actes">
        <h2>Répartition des actes</h2>
        @if (service.repartitionTriee().length === 0) {
          <p class="vide">Aucun acte journalisé sur la période.</p>
        } @else {
          <ul class="repartition">
            @for (ligne of service.repartitionTriee(); track ligne.acte) {
              <li class="acte">
                <span class="acte__intitule">
                  {{ ligne.libelle }}
                  @if (ligne.clinique) {
                    <span class="ts-badge ts-badge--information">clinique</span>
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
        }
      </section>

      <section class="ts-carte bloc" aria-label="Activité par intervenant">
        <h2>Activité par intervenant</h2>
        @if (utilisation.auteurs.length === 0) {
          <p class="vide">Aucun intervenant n'a agi sur la période.</p>
        } @else {
          <div class="tableau-defilant">
            <table>
              <caption class="ts-lecteur-ecran">
                Actes par intervenant sur {{ utilisation.joursDeReference }} jours
              </caption>
              <thead>
                <tr>
                  <th scope="col">Intervenant</th>
                  <th scope="col" class="numerique">Actes cliniques</th>
                  <th scope="col" class="numerique">Actes journalisés</th>
                </tr>
              </thead>
              <tbody>
                @for (auteur of utilisation.auteurs; track auteur.auteur) {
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
          </div>
        }
      </section>
    } @else {
      <div class="ts-carte ts-etat-vide">
        <strong>Utilisation indisponible</strong>
        <span>Ce relevé est réservé aux profils de pilotage et d'évaluation.</span>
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
      gap: var(--ts-espace-1);
      padding: var(--ts-espace-1);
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
