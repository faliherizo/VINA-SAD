import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { HttpClient, HttpParams } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { Page, aUnePageSuivante, pageVide } from '../../partage/modeles-pagination';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_JOURNAL } from './libelles-journal';

interface VueEntree {
  readonly survenuA: string;
  readonly auteur: string;
  readonly roles: readonly string[];
  readonly acte: string;
  readonly libelleActe: string;
  readonly usager: string | null;
  readonly reussi: boolean;
  readonly dureeMillisecondes: number;
  /** Acte de l'exploitation de la plateforme sur cet établissement (DYN-SA-09). */
  readonly parLaPlateforme?: boolean;
  /** Ce que l'acte a produit, s'il le précise : la clé d'un export chiffré, par exemple (ADR-0083). */
  readonly precision?: string | null;
}

/** État de la chaîne d'empreintes du journal (ADR-0013). */
export interface VueIntegrite {
  readonly integre: boolean;
  readonly entreesVerifiees: number;
  readonly entreesAnterieures: number;
  readonly empreinteDeTete: string;
  readonly rupture?: {
    readonly rang: number;
    readonly motif: string;
    readonly libelleMotif: string;
    readonly survenuA?: string | null;
  } | null;
}

/** Confrontation du journal aux témoins du coffre externe (Devis 16.14, ADR-0115). */
export interface VueAncrages {
  readonly etat: 'NON_CONFIGURE' | 'INJOIGNABLE' | 'AUCUN_TEMOIN' | 'CONCORDANT' | 'DISCORDANT';
  readonly temoinsDeTete: number;
  readonly temoinsDEpuration: number;
  readonly dernierRang: number;
  readonly ecarts: readonly { readonly rang: number; readonly motif: string; readonly libelle: string }[];
}

type EtatAncrages =
  | { readonly etat: 'a-faire' }
  | { readonly etat: 'en-cours' }
  | { readonly etat: 'indisponible' }
  | { readonly etat: 'connu'; readonly vue: VueAncrages };

type EtatIntegrite = { readonly etat: 'en-cours' } | { readonly etat: 'indisponible' } | { readonly etat: 'connu'; readonly vue: VueIntegrite };

/**
 * Journal des accès (FONC-S02, Contrat 10.12).
 *
 * <p>Ce que l'établissement doit pouvoir démontrer sans rien demander au fournisseur : qui a fait
 * quoi, quand, sur quel dossier, et si l'accès a été accordé. Un refus y figure comme un succès —
 * c'est souvent lui qu'on cherche. Le dossier n'est nommé que par son identifiant.
 *
 * <p>Deux preuves s'y ajoutent : l'état de la chaîne d'empreintes, vérifié à chaque affichage, et
 * l'export de la période, à remettre à l'organisme sur demande (10.12.02).
 */
@Component({
  selector: 'ts-journal',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.journal.journal-des-acces') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.journal.chaque-acte-journalise-de-l-etablissement') }}
        </p>
      </div>
    </header>

    <section class="ts-carte" aria-labelledby="titre-periode">
      <div class="ts-carte__entete">
        <h2 id="titre-periode">{{ t('ecran.journal.periode') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="rangee" (submit)="afficher($event)">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="journal-du">{{ t('ecran.journal.du') }}</label>
            <input id="journal-du" class="ts-champ__controle" type="date" [value]="du()"
                   (input)="du.set($any($event.target).value)" />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="journal-au">{{ t('ecran.journal.au-inclus') }}</label>
            <input id="journal-au" class="ts-champ__controle" type="date" [value]="au()"
                   (input)="au.set($any($event.target).value)" />
          </div>
          <div class="actions">
            <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.journal.afficher') }}</button>
            <button type="button" class="ts-bouton" [disabled]="exportEnCours()" (click)="exporter()">
              {{ t(exportEnCours() ? 'ecran.journal.export-en-cours' : 'ecran.journal.exporter-la-periode-csv') }}
            </button>
          </div>
          <!-- Durable, non passagère : une confirmation qui s'efface d'elle-même peut disparaître
               avant d'être lue (WCAG 2.2.1). -->
          <p class="precision" role="status">{{ dernierExport() }}</p>
        </form>
        <p class="precision">
          {{ t('ecran.journal.sans-date-les-sept-derniers-jours-au-plus-400') }}
        </p>
      </div>
    </section>

    <section class="ts-carte bloc" aria-labelledby="titre-integrite">
      <div class="ts-carte__entete">
        <h2 id="titre-integrite">{{ t('ecran.journal.integrite-du-journal') }}</h2>
      </div>
      <div class="ts-carte__corps">
        @switch (integrite().etat) {
          @case ('en-cours') {
            <p role="status">{{ t('ecran.journal.verification-de-la-chaine-d-empreintes') }}</p>
          }
          @case ('indisponible') {
            <p role="status">{{ t('ecran.journal.la-verification-n-a-pas-pu-etre-faite') }}</p>
          }
          @case ('connu') {
            @let vue = vueIntegrite()!;
            @if (vue.integre) {
              <p class="constat" role="status">
                <span class="ts-badge ts-badge--succes">{{ t('ecran.journal.verifiee') }}</span>
                <span>{{ t('ecran.journal.entree-s-scellee-s-verifiee-s-aucune-n-a-ete', { entreesVerifiees: vue.entreesVerifiees }) }}</span>
              </p>
            } @else {
              <p class="constat" role="alert">
                <span class="ts-badge ts-badge--critique">{{ t('ecran.journal.rompue') }}</span>
                <span>
                  {{ t('ecran.journal.rompue-a-l-entree-n-les-entree', { rang: vue.rupture?.rang, survenuA: (vue.rupture?.survenuA ? t('ecran.journal.du-2', { survenuA: (vue.rupture?.survenuA | date: 'yyyy-MM-dd HH:mm:ss') }) : ''), libelleMotif: vue.rupture?.libelleMotif, entreesVerifiees: vue.entreesVerifiees }) }}
                </span>
              </p>
            }
            @if (vue.entreesAnterieures > 0) {
              <p class="precision">
                {{ t('ecran.journal.entree-s-anterieure-s-au-scellement-presentes', { entreesAnterieures: vue.entreesAnterieures }) }}
              </p>
            }
            <p class="precision">
              {{ t('ecran.journal.empreinte-de-tete-a-noter-hors') }} <code class="empreinte">{{ vue.empreinteDeTete }}</code>
            </p>
          }
        }
        <button type="button" class="ts-bouton ts-bouton--compact relancer" (click)="verifier()">
          {{ t('ecran.journal.verifier-de-nouveau') }}
        </button>
        <h3 class="sous-titre">{{ t('ecran.journal.temoins-externes') }}</h3>
        <p class="precision">{{ t('ecran.journal.temoins-explication') }}</p>
        <div class="temoins">
          @switch (ancrages().etat) {
            @case ('en-cours') {
              <p role="status">{{ t('ecran.journal.confrontation-en-cours') }}</p>
            }
            @case ('indisponible') {
              <p role="status">{{ t('ecran.journal.temoins-indisponible') }}</p>
            }
            @case ('connu') {
              @let temoins = vueAncrages()!;
              @switch (temoins.etat) {
                @case ('CONCORDANT') {
                  <p class="constat" role="status">
                    <span class="ts-badge ts-badge--succes">{{ t('ecran.journal.temoins-concordants') }}</span>
                    <span>{{ t('ecran.journal.temoins-concordants-detail', { tete: temoins.temoinsDeTete, epuration: temoins.temoinsDEpuration, rang: temoins.dernierRang }) }}</span>
                  </p>
                }
                @case ('DISCORDANT') {
                  <div role="alert">
                    <p class="constat">
                      <span class="ts-badge ts-badge--critique">{{ t('ecran.journal.temoins-discordants') }}</span>
                      <span>{{ t('ecran.journal.temoins-signaler') }}</span>
                    </p>
                    <ul class="ecarts">
                      @for (ecart of temoins.ecarts; track ecart.rang) {
                        <li>{{ t('ecran.journal.temoins-ecart', { rang: ecart.rang, libelle: ecart.libelle }) }}</li>
                      }
                    </ul>
                  </div>
                }
                @case ('NON_CONFIGURE') {
                  <p role="status">{{ t('ecran.journal.temoins-non-configure') }}</p>
                }
                @case ('INJOIGNABLE') {
                  <p role="status">{{ t('ecran.journal.temoins-injoignable') }}</p>
                }
                @default {
                  <p role="status">{{ t('ecran.journal.temoins-aucun') }}</p>
                }
              }
            }
          }
        </div>
        <button type="button" class="ts-bouton ts-bouton--compact relancer" (click)="confronter()">
          {{ t('ecran.journal.confronter-aux-temoins') }}
        </button>
      </div>
    </section>

    <section class="ts-carte bloc" aria-labelledby="titre-actes">
      <div class="ts-carte__entete">
        <h2 id="titre-actes">{{ t('ecran.journal.actes') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>
        @if (page().elements.length === 0) {
          <p class="vide">{{ t('ecran.journal.aucun-acte-sur-cette-periode') }}</p>
        } @else {
          <div class="tableau-defilant">
            <table>
              <caption class="ts-lecteur-ecran">{{ t('ecran.journal.actes-journalises-page', { numeroPage: page().numeroPage + 1 }) }}</caption>
              <thead>
                <tr>
                  <th scope="col">{{ t('ecran.journal.date') }}</th>
                  <th scope="col">{{ t('ecran.journal.auteur') }}</th>
                  <th scope="col">{{ t('ecran.journal.acte') }}</th>
                  <th scope="col">{{ t('ecran.journal.dossier') }}</th>
                  <th scope="col">{{ t('ecran.journal.issue') }}</th>
                </tr>
              </thead>
              <tbody>
                @for (entree of page().elements; track $index) {
                  <tr>
                    <td class="ts-chiffres">{{ entree.survenuA | date: 'yyyy-MM-dd HH:mm:ss' }}</td>
                    <td>
                      {{ entree.auteur }}
                      @if (entree.parLaPlateforme) {
                        <span class="ts-badge ts-badge--information">{{ t('ecran.journal.plateforme') }}</span>
                      }
                    </td>
                    <td>
                      {{ entree.libelleActe }}
                      @if (entree.precision) {
                        <span class="precision-de-l-acte">{{ entree.precision }}</span>
                      }
                    </td>
                    <td class="ts-chiffres">{{ entree.usager ?? '—' }}</td>
                    <td>
                      <span class="ts-badge" [class.ts-badge--urgente]="!entree.reussi">
                        {{ t(entree.reussi ? 'ecran.journal.accorde' : 'ecran.journal.refuse') }}
                      </span>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
          <p class="precision">{{ t('ecran.journal.plateforme-acte-de-l-exploitation') }}</p>
          <nav class="pagination" [attr.aria-label]="t('ecran.journal.pages-du-journal')">
            <button type="button" class="ts-bouton ts-bouton--compact" [disabled]="page().numeroPage === 0"
                    (click)="allerA(page().numeroPage - 1)">{{ t('ecran.journal.page-precedente') }}</button>
            <span>{{ t('ecran.journal.page-acte', { numeroPage: page().numeroPage + 1, total: page().total }) }}</span>
            <button type="button" class="ts-bouton ts-bouton--compact" [disabled]="!aUneSuite()"
                    (click)="allerA(page().numeroPage + 1)">{{ t('ecran.journal.page-suivante') }}</button>
          </nav>
        }
      </div>
    </section>
  `,
  styles: `
    .bloc {
      margin-top: var(--ts-espace-5);
    }

    /* Une empreinte de clé est un mot de 40 signes : sans coupure, elle déborderait sur téléphone. */
    .precision-de-l-acte {
      display: block;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .rangee {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-end;
      gap: var(--ts-espace-3);
    }

    .rangee .ts-champ {
      flex: 1 1 12rem;
      min-width: 0;
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .precision,
    .vide {
      margin: var(--ts-espace-3) 0 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .constat {
      display: flex;
      flex-wrap: wrap;
      align-items: baseline;
      gap: var(--ts-espace-2);
      margin: 0;
    }

    /* Une empreinte est un seul mot de 64 signes : sans coupure, elle déborderait sur téléphone. */
    .empreinte {
      overflow-wrap: anywhere;
    }

    .relancer {
      margin-top: var(--ts-espace-3);
    }

    .sous-titre {
      margin: var(--ts-espace-5) 0 0;
      font-size: var(--ts-taille-m);
    }

    .temoins {
      margin-top: var(--ts-espace-3);
    }

    .ecarts {
      margin: var(--ts-espace-2) 0 0;
      padding-left: var(--ts-espace-5);
    }

    .pagination {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-2);
      margin-top: var(--ts-espace-3);
    }

    .tableau-defilant {
      overflow-x: auto;
      contain: paint;
      min-width: 0;
      max-width: 100%;
    }
  `,
})
export class Journal implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_JOURNAL);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  protected readonly du = signal('');
  protected readonly au = signal('');
  protected readonly page = signal<Page<VueEntree>>(pageVide());
  protected readonly annonce = signal('');
  protected readonly integrite = signal<EtatIntegrite>({ etat: 'en-cours' });
  protected readonly exportEnCours = signal(false);
  protected readonly ancrages = signal<EtatAncrages>({ etat: 'a-faire' });

  ngOnInit(): void {
    void this.charger(0);
    void this.verifier();
  }

  protected aUneSuite(): boolean {
    return aUnePageSuivante(this.page());
  }

  protected vueIntegrite(): VueIntegrite | null {
    const etat = this.integrite();
    return etat.etat === 'connu' ? etat.vue : null;
  }

  protected vueAncrages(): VueAncrages | null {
    const etat = this.ancrages();
    return etat.etat === 'connu' ? etat.vue : null;
  }

  /** Sur demande : la confrontation relit tout le coffre, ce qu'un simple affichage ne justifie pas. */
  protected async confronter(): Promise<void> {
    this.ancrages.set({ etat: 'en-cours' });
    try {
      const vue = await firstValueFrom(this.http.get<VueAncrages>(urlApi('/api/utilisation/journal/ancrages')));
      this.ancrages.set({ etat: 'connu', vue });
    } catch {
      this.ancrages.set({ etat: 'indisponible' });
    }
  }

  protected afficher(evenement: Event): void {
    evenement.preventDefault();
    void this.charger(0);
  }

  protected allerA(numero: number): void {
    void this.charger(numero);
  }

  protected async verifier(): Promise<void> {
    this.integrite.set({ etat: 'en-cours' });
    try {
      const vue = await firstValueFrom(this.http.get<VueIntegrite>(urlApi('/api/utilisation/journal/integrite')));
      this.integrite.set({ etat: 'connu', vue });
    } catch {
      this.integrite.set({ etat: 'indisponible' });
    }
  }

  protected readonly dernierExport = signal('');

  protected async exporter(): Promise<void> {
    this.exportEnCours.set(true);
    try {
      const contenu = await firstValueFrom(
        this.http.get(urlApi('/api/utilisation/journal/export'), { params: this.periode(), responseType: 'blob' }),
      );
      this.enregistrer(contenu, this.nomDuFichier());
      this.dernierExport.set(this.t('ecran.journal.journal-exporte', { nomDuFichier: this.nomDuFichier() }));
      this.notifications.succes(this.t('ecran.journal.journal-exporte-2'), this.t('ecran.journal.le-fichier-reprend-la-periode-choisie-l-export'));
    } catch {
      // L'intercepteur d'erreurs a déjà informé l'utilisateur.
    } finally {
      this.exportEnCours.set(false);
    }
  }

  private periode(): HttpParams {
    let parametres = new HttpParams();
    if (this.du()) {
      parametres = parametres.set('du', this.du());
    }
    if (this.au()) {
      parametres = parametres.set('au', this.au());
    }
    return parametres;
  }

  private nomDuFichier(): string {
    return `journal${this.du() ? `-du-${this.du()}` : ''}${this.au() ? `-au-${this.au()}` : ''}.csv`;
  }

  private enregistrer(contenu: Blob, nomDuFichier: string): void {
    const url = URL.createObjectURL(contenu);
    try {
      const lien = document.createElement('a');
      lien.href = url;
      lien.download = nomDuFichier;
      lien.click();
    } finally {
      URL.revokeObjectURL(url);
    }
  }

  private async charger(numeroPage: number): Promise<void> {
    const parametres = this.periode().set('page', numeroPage);
    this.page.set(
      await firstValueFrom(
        this.http.get<Page<VueEntree>>(urlApi('/api/utilisation/journal'), { params: parametres }),
      ).catch(() => pageVide<VueEntree>()),
    );
    this.annonce.set(this.t('ecran.journal.acte-s-journalise-s-sur-la-periode', { total: this.page().total }));
  }
}
