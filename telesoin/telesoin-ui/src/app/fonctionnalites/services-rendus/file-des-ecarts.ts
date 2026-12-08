import { ChangeDetectionStrategy, Component, inject, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';
import { libellesDeLEcran } from '../../noyau/libelles';
import { STYLES_DES_DEMANDES } from '../demandes/styles-demandes';
import { LIBELLES_DES_SERVICES_RENDUS } from './libelles-des-services-rendus';
import { LIBELLES_SERVICE_SERVICES_RENDUS } from './libelles-service-services-rendus';
import { FileDesEcarts as File, LigneDEcart, LigneFacturee, ServiceServicesRendus, heureEnClair, refusEnClair } from './service-services-rendus';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';

/** Ce que la file affiche : en lecture, lue, ou en panne (filtres conservés). */
type EtatDeLaFile = 'lecture' | 'lue' | 'erreur';

/**
 * Vue « File des écarts » de la page Services rendus (critères 7.4 et 9.1 du Devis, ADR-0043 et ADR-0071; maquette
 * E12 ④ ⑤) : période d'au plus 31 jours et équipe, totaux, puis le tableau des occurrences où autorisé, planifié,
 * rendu et facturé ne concordent pas, et celui du facturé sans occurrence planifiée.
 *
 * <p>Chaque écart est écrit tel que le serveur le nomme (« Durée différente du planifié : +25 min »), jamais porté par
 * la seule couleur. Chaque rangée tient un bouton « Voir l'occurrence du … » : la rangée entière n'est pas un piège
 * à clic, et la rangée choisie porte `aria-current`. Le tableau devient des cartes quand sa colonne est étroite
 * (requête de conteneur) : à côté du panneau comme sous 1024 px, rien ne défile à l'horizontale.
 */
@Component({
  selector: 'ts-file-des-ecarts',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Pagination, AnnonceDuRefus, FormsModule],
  styles: [
    STYLES_DES_DEMANDES,
    `
      :host {
        display: block;
        container-type: inline-size;
        min-width: 0;
      }

      .ecarts td[data-titre]::before {
        display: none;
      }

      .ecarts tr[aria-current='true'] {
        outline: 3px solid var(--ts-accent);
        outline-offset: -3px;
      }

      .ecarts__mots {
        margin: 0;
        padding-left: var(--ts-espace-4);
      }

      .ecarts__voir {
        min-height: var(--ts-cible-min);
        text-align: start;
      }

      .sous-titre {
        margin: var(--ts-espace-5) 0 var(--ts-espace-2);
        font-size: var(--ts-taille-m);
      }

      .erreur {
        margin: 0 0 var(--ts-espace-3);
        padding: var(--ts-espace-3);
        border: 1px solid var(--ts-critique);
        border-radius: var(--ts-rayon-m);
        overflow-wrap: anywhere;
      }

      @container (max-width: 47.9375rem) {
        .ecarts thead {
          position: absolute;
          width: 1px;
          height: 1px;
          overflow: hidden;
          clip: rect(0 0 0 0);
          white-space: nowrap;
        }

        .ecarts,
        .ecarts tbody,
        .ecarts tr,
        .ecarts td {
          display: block;
          width: 100%;
        }

        .ecarts tr {
          padding: var(--ts-espace-3);
          margin-bottom: var(--ts-espace-2);
          border: 1px solid var(--ts-bordure);
          border-radius: var(--ts-rayon-m);
          background: var(--ts-surface);
        }

        .ecarts td {
          border: 0;
          padding: var(--ts-espace-1) 0;
        }

        .ecarts td[data-titre]::before {
          content: attr(data-titre);
          display: block;
          font-size: var(--ts-taille-s);
          color: var(--ts-texte-attenue);
        }
      }
    `,
  ],
  template: `
    <section class="ts-carte" aria-labelledby="titre-file-des-ecarts">
      <div class="ts-carte__entete">
        <h2 id="titre-file-des-ecarts">{{ t('ecran.services-rendus.file') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="barre" (ngSubmit)="lire()" [attr.aria-label]="t('ecran.services-rendus.filtrer')">
          <div class="champ">
            <label for="ecarts-du">{{ t('ecran.services-rendus.du') }}</label>
            <input id="ecarts-du" class="ts-champ__controle" type="date" name="du" [(ngModel)]="du" />
          </div>
          <div class="champ">
            <label for="ecarts-au">{{ t('ecran.services-rendus.au') }}</label>
            <input id="ecarts-au" class="ts-champ__controle" type="date" name="au" [(ngModel)]="au" />
          </div>
          <div class="champ">
            <label for="ecarts-equipe">{{ t('ecran.services-rendus.equipe') }}</label>
            <select id="ecarts-equipe" class="ts-champ__controle" name="equipe" [(ngModel)]="equipe">
              <option value="">{{ t('ecran.services-rendus.toutes-mes-equipes') }}</option>
              @for (choix of file()?.equipes ?? []; track choix.id) {
                <option [value]="choix.id">{{ choix.libelle }}</option>
              }
            </select>
          </div>
          <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.services-rendus.afficher') }}</button>
        </form>

        <p class="aide" role="status">{{ resultat() }}</p>

        @if (erreur()) {
          <p class="erreur" role="alert" [tsRefusDuServeur]="erreur()">{{ erreur() }}</p>
        }

        @if (file(); as f) {
          @if (f.lignes.length === 0) {
            <p class="vide">{{ t('ecran.services-rendus.aucun-ecart') }}</p>
          } @else {
            <table class="ts-tableau ecarts">
              <caption class="ts-lecteur-ecran">{{ t('ecran.services-rendus.legende', { du: f.du, au: f.au }) }}</caption>
              <thead>
                <tr>
                  <th scope="col">{{ t('ecran.services-rendus.colonne.quand') }}</th>
                  <th scope="col">{{ t('ecran.services-rendus.colonne.usager-et-service') }}</th>
                  <th scope="col">{{ t('ecran.services-rendus.colonne.planifie') }}</th>
                  <th scope="col">{{ t('ecran.services-rendus.colonne.rendu') }}</th>
                  <th scope="col">{{ t('ecran.services-rendus.colonne.facture') }}</th>
                  <th scope="col">{{ t('ecran.services-rendus.colonne.ecart') }}</th>
                </tr>
              </thead>
              <tbody>
                @for (ligne of pagesDesEcarts.elements(); track ligne.occurrence) {
                  <tr [attr.aria-current]="ligne.occurrence === choisie() ? 'true' : null">
                    <td [attr.data-titre]="t('ecran.services-rendus.colonne.quand')">
                      <button type="button" class="ts-bouton ts-bouton--discret ecarts__voir"
                              [attr.data-occurrence]="ligne.occurrence" (click)="voir.emit(ligne.occurrence)">
                        {{ t('ecran.services-rendus.voir-l-occurrence', { jour: heure(ligne.debut) }) }}
                      </button>
                    </td>
                    <td [attr.data-titre]="t('ecran.services-rendus.colonne.usager-et-service')">
                      {{ ligne.usager ?? t('ecran.services-rendus.sans-usager') }} · {{ ligne.service.libelle }}
                    </td>
                    <td [attr.data-titre]="t('ecran.services-rendus.colonne.planifie')">{{ planifie(ligne) }}</td>
                    <td [attr.data-titre]="t('ecran.services-rendus.colonne.rendu')">
                      {{ ligne.statut ?? t('ecran.services-rendus.non-confirme') }}
                    </td>
                    <td [attr.data-titre]="t('ecran.services-rendus.colonne.facture')">
                      @if (ligne.facturees?.length) {
                        <ul class="ecarts__mots">
                          @for (facturee of ligne.facturees; track facturee.facture + facturee.rang) {
                            <li>{{ factureeEnClair(facturee) }}</li>
                          }
                        </ul>
                      } @else {
                        {{ t('ecran.services-rendus.non-facture') }}
                      }
                    </td>
                    <td [attr.data-titre]="t('ecran.services-rendus.colonne.ecart')">
                      <ul class="ecarts__mots">
                        @for (ecart of ligne.ecarts; track ecart.nature) {
                          <li>{{ ecart.libelle }}</li>
                        }
                      </ul>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
            <ts-pagination [pagination]="pagesDesEcarts" [objet]="t('ecran.services-rendus.legende', { du: f.du, au: f.au })" />
          }

          @if (f.factureesSansOccurrence?.length) {
            <h3 class="sous-titre" id="titre-facture-sans-occurrence">{{ t('ecran.services-rendus.facture-sans-occurrence') }}</h3>
            <table class="ts-tableau ecarts" aria-labelledby="titre-facture-sans-occurrence">
              <thead>
                <tr>
                  <th scope="col">{{ t('ecran.services-rendus.colonne.jour') }}</th>
                  <th scope="col">{{ t('ecran.services-rendus.colonne.usager') }}</th>
                  <th scope="col">{{ t('ecran.services-rendus.colonne.service') }}</th>
                  <th scope="col">{{ t('ecran.services-rendus.colonne.facture') }}</th>
                </tr>
              </thead>
              <tbody>
                @for (facturee of pagesDesFactureesSeules.elements(); track facturee.facture + facturee.rang) {
                  <tr>
                    <td [attr.data-titre]="t('ecran.services-rendus.colonne.jour')">{{ facturee.jour }}</td>
                    <td [attr.data-titre]="t('ecran.services-rendus.colonne.usager')">{{ facturee.usager }}</td>
                    <td [attr.data-titre]="t('ecran.services-rendus.colonne.service')">{{ facturee.service }}</td>
                    <td [attr.data-titre]="t('ecran.services-rendus.colonne.facture')">{{ factureeEnClair(facturee, true) }}</td>
                  </tr>
                }
              </tbody>
            </table>
            <ts-pagination [pagination]="pagesDesFactureesSeules" [objet]="t('ecran.services-rendus.facture-sans-occurrence')" />
          }
        }
      </div>
    </section>
  `,
})
export class FileDesEcarts {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_DES_SERVICES_RENDUS, ...LIBELLES_SERVICE_SERVICES_RENDUS });
  protected readonly pagesDesFactureesSeules = new PaginationLocale(() => this.file()?.factureesSansOccurrence);
  protected readonly pagesDesEcarts = new PaginationLocale(() => this.file()?.lignes);
  private readonly service = inject(ServiceServicesRendus);

  /** L'occurrence ouverte dans le panneau de la page : sa rangée porte `aria-current`. */
  readonly choisie = input<string | null>(null);
  /** « Voir l'occurrence du … » : la page ouvre son panneau. */
  readonly voir = output<string>();

  protected readonly heure = heureEnClair;
  protected readonly file = signal<File | null>(null);
  protected readonly etat = signal<EtatDeLaFile>('lecture');
  protected readonly erreur = signal('');

  protected du = '';
  protected au = '';
  protected equipe = '';

  constructor() {
    void this.lire();
  }

  /** Relit la file avec les filtres saisis; une panne garde les filtres et la dernière file lue. */
  async lire(): Promise<void> {
    this.etat.set('lecture');
    this.erreur.set('');
    try {
      const file = await this.service.ecarts(this.du || undefined, this.au || undefined, this.equipe || undefined);
      this.file.set(file);
      this.du = file.du;
      this.au = file.au;
      this.etat.set('lue');
    } catch (erreur) {
      this.erreur.set(refusEnClair(erreur, this.t));
      this.etat.set('erreur');
    }
  }

  protected resultat(): string {
    const file = this.file();
    if (this.etat() === 'lecture') {
      return this.t('ecran.services-rendus.chargement');
    }
    return file && this.etat() === 'lue'
      ? this.t('ecran.services-rendus.totaux', {
          du: file.du, au: file.au, ecarts: '' + file.lignes.length, rapprochees: '' + file.occurrencesRapprochees,
        })
      : '';
  }

  protected planifie(ligne: LigneDEcart): string {
    const intervenants = ligne.intervenants.length ? ligne.intervenants.join(', ') : this.t('ecran.services-rendus.a-assigner');
    return this.t('ecran.services-rendus.equipe-et-intervenants', { equipe: ligne.equipe, intervenants });
  }

  protected factureeEnClair(facturee: LigneFacturee, majuscule = false): string {
    const concorde = this.t(majuscule ? 'ecran.services-rendus.concorde-majuscule' : 'ecran.services-rendus.concorde');
    return this.t('ecran.services-rendus.ligne-facturee', {
      facture: facturee.facture,
      prestataire: facturee.prestataire,
      rang: '' + facturee.rang,
      ecarts: facturee.ecarts.length ? facturee.ecarts.join('; ') : concorde,
    });
  }
}
