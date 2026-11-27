import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, OnInit, inject } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ChargeurProgressif } from '../../partage/chargeur-progressif';
import { TuileIndicateur } from '../../partage/tuile-indicateur';
import { EtatSuivi, ServiceCohorte } from './service-cohorte';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_COHORTE } from './libelles-cohorte';

/**
 * Cohorte suivie — écran manquant du volet « gestion clinique et populationnelle » (section 10.1).
 *
 * <p>Le tableau de bord ne montrait que les alertes, c'est-à-dire les usagers qui vont mal. Or
 * l'usager le plus préoccupant est parfois celui dont on n'entend plus parler : il ne déclenche rien
 * précisément parce qu'il ne transmet plus. Cet écran donne la vue complète, avec recherche,
 * filtrage par état et parcours progressif.
 *
 * <p>Aucune liste n'est chargée intégralement : le serveur pagine, l'écran accumule à la demande.
 */
@Component({
  selector: 'ts-cohorte',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, TuileIndicateur, ChargeurProgressif, DateRegionale],
  template: `
    <section class="entete">
      <div>
        <h1>{{ t('ecran.cohorte.cohorte-suivie') }}</h1>
        <p class="sous-titre">
          {{ t('ecran.cohorte.usagers-de-votre-etablissement-quel-que-soit') }}
        </p>
      </div>

      <div class="indicateurs">
        <ts-tuile-indicateur [intitule]="t('ecran.cohorte.usagers-listes')" [valeur]="service.total()" />
        <ts-tuile-indicateur
          [intitule]="t('ecran.cohorte.suivis-interrompus')"
          [valeur]="service.nombreInterrompus()"
          [precision]="t('ecran.cohorte.parmi-les-lignes-chargees')"
          [saillante]="service.nombreInterrompus() > 0"
        />
      </div>
    </section>

    <section class="barre-outils" [attr.aria-label]="t('ecran.cohorte.filtres-de-la-cohorte')">
      <div class="filtres" role="group" [attr.aria-label]="t('ecran.cohorte.filtrer-par-etat-de-suivi')">
        @for (filtre of filtres; track filtre.libelle) {
          <button
            type="button"
            class="ts-bouton ts-bouton--compact filtre"
            [class.filtre--actif]="estActif(filtre.etats)"
            [attr.aria-pressed]="estActif(filtre.etats)"
            (click)="service.filtrerParEtats(filtre.etats)"
          >
            {{ filtre.libelle }}
          </button>
        }
      </div>

      <label class="recherche">
        <span class="ts-lecteur-ecran">{{ t('ecran.cohorte.rechercher-un-usager-ou-un-protocole') }}</span>
        <input
          type="search"
          class="ts-champ__controle"
          [attr.placeholder]="t('ecran.cohorte.rechercher-un-usager-ou-un-protocole')"
          [value]="service.termeRecherche()"
          (change)="rechercher($event)"
        />
      </label>
    </section>

    <section [attr.aria-label]="t('ecran.cohorte.liste-des-usagers-suivis')">
      @if (service.enChargement() && service.elements().length === 0) {
        @for (rang of squelettes; track rang) {
          <div class="ts-squelette squelette-ligne"></div>
        }
      } @else if (service.elements().length === 0) {
        <div class="ts-carte ts-etat-vide">
          <strong>{{ t('ecran.cohorte.aucun-usager') }}</strong>
          <span>{{ t('ecran.cohorte.aucun-suivi-ne-correspond-aux-criteres') }}</span>
        </div>
      } @else {
        <div class="ts-carte">
          <div class="tableau-defilant">
            <table>
              <caption class="ts-lecteur-ecran">
                {{ t('ecran.cohorte.usagers-suivis-lignes-chargees', { nombreCharges: service.nombreCharges(), total: service.total() }) }}
              </caption>
              <thead>
                <tr>
                  <th scope="col">{{ t('ecran.cohorte.usager') }}</th>
                  <th scope="col">{{ t('ecran.cohorte.protocole') }}</th>
                  <th scope="col">{{ t('ecran.cohorte.etat-du-suivi') }}</th>
                  <th scope="col" class="numerique">{{ t('ecran.cohorte.jours') }}</th>
                  <th scope="col">{{ t('ecran.cohorte.depuis') }}</th>
                  <th scope="col"><span class="ts-lecteur-ecran">{{ t('ecran.cohorte.actions') }}</span></th>
                </tr>
              </thead>
              <tbody>
                @for (ligne of service.elements(); track ligne.identifiantEpisode) {
                  <tr>
                    <!-- Le nom d'abord, l'identifiant en second : une liste de quatre cents
                         « 1111…1111 » ne se parcourt pas, et l'on n'y reconnaît personne. -->
                    <th scope="row" class="usager">
                      {{ ligne.nomAffichage ?? t('ecran.cohorte.sans-fiche-au-registre') }}
                      <span class="ts-chiffres identifiant">{{ abreger(ligne.usager) }}</span>
                    </th>
                    <td>{{ ligne.codeProtocole }}</td>
                    <td>
                      <span
                        class="ts-badge"
                        [class.ts-badge--succes]="ligne.etat === 'ACTIF'"
                        [class.ts-badge--vigilance]="ligne.etat === 'SUSPENDU'"
                        [class.ts-badge--neutre]="ligne.etat === 'TERMINE_COMME_PREVU'"
                        [class.ts-badge--urgente]="ligne.suiviInterrompu"
                      >
                        {{ ligne.libelleEtat }}
                      </span>
                    </td>
                    <td class="ts-chiffres numerique">{{ ligne.joursDeSuivi }}</td>
                    <td>{{ ligne.activeA | date: 'mediumDate' }}</td>
                    <td>
                      <a
                        class="ts-bouton ts-bouton--compact"
                        [routerLink]="['/usagers', ligne.usager]"
                      >
                        {{ t('ecran.cohorte.ouvrir') }}<span class="ts-lecteur-ecran"> {{ t('ecran.cohorte.le-dossier-de-l-usager') }}</span>
                      </a>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>

          <ts-chargeur-progressif
            [charges]="service.nombreCharges()"
            [total]="service.total()"
            libelle="usagers"
            [resteACharger]="service.resteACharger()"
            [enChargement]="service.enChargement()"
            (chargerLaSuite)="service.chargerLaSuite()"
          />
        </div>
      }
    </section>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

    /* Chaque section doit pouvoir descendre sous la largeur de son contenu. Un enfant de conteneur
       flexible a « min-width: auto » par défaut : la section s'élargissait donc jusqu'à la table,
       et le cadre défilant intérieur ne servait à rien puisqu'il n'avait rien à contenir. */
    :host > * {
      min-width: 0;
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

    .indicateurs {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
    }

    .barre-outils {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-3);
    }

    .filtres {
      display: flex;
      /* Passe à la ligne sous l'espacement de texte de 1.4.12 (sinon 30 px de débordement à 320 px);
         8 px entre filtres et jusqu'au bord du bandeau (ADR-0146). */
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      padding: var(--ts-espace-2);
      background: var(--ts-surface-attenuee);
      border-radius: var(--ts-rayon-m);
    }

    .filtre {
      border-color: transparent;
      background: transparent;
    }

    .filtre--actif {
      background: var(--ts-surface);
      border-color: var(--ts-bordure-forte);
      box-shadow: var(--ts-ombre-1);
    }

    .recherche {
      flex: 1 1 18rem;
      display: flex;
    }

    .recherche input {
      width: 100%;
    }

    .ts-carte {
      padding: var(--ts-espace-4) var(--ts-espace-5) var(--ts-espace-4);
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
      padding: var(--ts-espace-3);
      border-bottom: 1px solid var(--ts-bordure);
      vertical-align: middle;
    }

    tbody tr:last-child td {
      border-bottom: none;
    }

    tbody tr:hover td {
      background: var(--ts-surface-attenuee);
    }

    .numerique {
      text-align: right;
    }

    .usager {
      font-weight: var(--ts-graisse-moyenne);
      white-space: nowrap;
    }

    .identifiant {
      display: block;
      font-size: var(--ts-taille-xs);
      font-weight: var(--ts-graisse-normale);
      color: var(--ts-texte-attenue);
    }

    .squelette-ligne {
      height: 3rem;
      margin-bottom: var(--ts-espace-2);
    }
  `,
})
export class Cohorte implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_COHORTE);
  protected readonly service = inject(ServiceCohorte);

  protected readonly squelettes = [1, 2, 3, 4, 5, 6] as const;

  protected readonly filtres: readonly { libelle: string; etats: readonly EtatSuivi[] }[] = ((t) => ([
    { get libelle() { return t('ecran.cohorte.suivis-en-cours'); }, etats: ['ACTIF', 'SUSPENDU'] },
    { get libelle() { return t('ecran.cohorte.actifs'); }, etats: ['ACTIF'] },
    { get libelle() { return t('ecran.cohorte.suspendus'); }, etats: ['SUSPENDU'] },
    { get libelle() { return t('ecran.cohorte.tous'); }, etats: [] },
  ]))(this.t);

  ngOnInit(): void {
    void this.service.rafraichir();
  }

  protected estActif(etats: readonly EtatSuivi[]): boolean {
    const courants = this.service.etats();
    return courants.length === etats.length && etats.every((etat) => courants.includes(etat));
  }

  protected rechercher(evenement: Event): void {
    this.service.rechercher((evenement.target as HTMLInputElement).value);
  }

  /** L'identifiant technique est long : on n'en montre que le début, le dossier porte le reste. */
  protected abreger(identifiant: string): string {
    return identifiant.slice(0, 8);
  }
}
