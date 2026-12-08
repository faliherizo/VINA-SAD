import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { DateRegionale, NombreRegional, regionDuDocument } from '../../noyau/formats-regionaux';
import { HttpClient, HttpErrorResponse, HttpParams, HttpResponse } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_DONNEES } from './libelles-donnees';
import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';

/** Fichier d'un paquet, tel que son manifeste le décrit (FONC-T07). */
export interface VueFichier {
  readonly nom: string;
  readonly lignes: number;
  readonly octets: number;
  readonly empreinte: string;
}

/** Le fichier chiffré remis (ADR-0083) : la clé de son destinataire, son empreinte SHA-256 et sa taille. */
export interface VueChiffrement {
  readonly cleDuDestinataire: string;
  readonly empreinte: string;
  readonly octets: number;
}

/** Clé publique OpenPGP du destinataire en vigueur (Devis 20.2, ADR-0083). */
export interface VueCleDuDestinataire {
  readonly empreinte: string;
  readonly algorithme: string;
  readonly bits: number;
  readonly enregistreePar: string;
  readonly enregistreeA: string;
}

/** Preuve d'un paquet produit : la plateforme ne garde pas le paquet, seulement ceci. */
export interface VuePaquet {
  readonly identifiant: string;
  readonly produitA: string;
  readonly produitPar: string;
  readonly versionDuSchema: string;
  readonly empreinte: string;
  readonly octets: number;
  readonly lignes: number;
  readonly demande?: string | null;
  readonly fichiers: readonly VueFichier[];
  /** Absent ou nul : archive remise en clair. */
  readonly chiffrement?: VueChiffrement | null;
}

export type SituationDeLaDemande = 'EN_COURS' | 'ECHEANCE_DEPASSEE' | 'REMISE_DANS_LE_DELAI' | 'REMISE_EN_RETARD';

/** Demande de transmission de l'organisme (FONC-S04, Contrat 10.23.03 d) vi)). */
export interface VueDemande {
  readonly identifiant: string;
  readonly objet: string;
  readonly recueLe: string;
  readonly echeance: string;
  readonly consigneePar: string;
  readonly consigneeA: string;
  readonly situation: SituationDeLaDemande;
  readonly joursRestants: number;
  readonly remise?: { readonly paquet: string; readonly remiseA: string; readonly empreinte: string } | null;
}

const PREFIXE = '/api/administration/donnees';

/**
 * Données de l'établissement (FONC-S03, FONC-S04, FONC-T07).
 *
 * <p>L'organisme est le seul propriétaire de ses données et y accède librement (Contrat 10.09) :
 * l'administration emporte ici, sans intervention du fournisseur, la totalité de ce que la
 * plateforme détient pour l'établissement — une archive ZIP, un CSV et un JSON Lines par table
 * (Devis 22.2, ADR-0038), le dictionnaire et le manifeste. La plateforme ne garde pas le paquet, seulement sa preuve : l'écran la rend lisible,
 * pour qu'on puisse vérifier plus tard le fichier reçu.
 *
 * <p>Le registre consigne les demandes de transmission de l'organisme avec le délai qu'il a fixé;
 * un export fait « en réponse » à une demande en inscrit la remise, avec la date et l'empreinte.
 *
 * <p>Si l'administration a enregistré la clé publique OpenPGP du destinataire que l'organisme désigne,
 * l'archive est chiffrée pour elle (Devis 20.2, 22.1; ADR-0083) et se déchiffre avec GnuPG.
 */
@Component({
  selector: 'ts-donnees',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Pagination, AnnonceDuRefus, DateRegionale, NombreRegional],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.donnees.donnees-de-l-etablissement') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.donnees.toutes-les-donnees-de-l-etablissement') }}
        </p>
      </div>
    </header>

    <section class="ts-carte" aria-labelledby="titre-export">
      <div class="ts-carte__entete">
        <h2 id="titre-export">{{ t('ecran.donnees.exporter-les-donnees') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="explication">
          {{ t('ecran.donnees.l-archive-zip-contient-chaque-table-identites') }}
        </p>
        <p class="explication forme-de-l-archive">
          @if (cle(); as enVigueur) {
            {{ t('ecran.donnees.l-archive-sera-chiffree-pour-la-cle') }}
            <code class="empreinte">{{ groupee(enVigueur.empreinte) }}</code> {{ t('ecran.donnees.fichier') }} <code>{{ t('ecran.donnees.zip-gpg') }}</code>).
          } @else {
            {{ t('ecran.donnees.aucune-cle-du-destinataire-n-est-enregistree') }}
          }
        </p>
        <form class="rangee" (submit)="exporter($event)">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="donnees-demande">{{ t('ecran.donnees.en-reponse-a-une-demande-facultatif') }}</label>
            <select id="donnees-demande" class="ts-champ__controle" [value]="demandeServie()"
                    (change)="demandeServie.set($any($event.target).value)">
              <option value="">{{ t('ecran.donnees.aucune-export-a-l-initiative') }}</option>
              @for (demande of demandesEnAttente(); track demande.identifiant) {
                <option [value]="demande.identifiant">{{ t('ecran.donnees.delai', { objet: demande.objet, echeance: demande.echeance }) }}</option>
              }
            </select>
          </div>
          <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="exportEnCours()">
            {{ exportEnCours() ? t('ecran.donnees.export-en-cours') : t(cle() ? 'ecran.donnees.exporter-toutes-les-donnees-zip-chiffre' : 'ecran.donnees.exporter-toutes-les-donnees-zip') }}
          </button>
        </form>
        <!-- Durable, non passagère : une confirmation qui s'efface peut disparaître avant d'être
             lue (WCAG 2.2.1). -->
        <p class="precision confirmation" role="status">{{ dernierExport() }}</p>
      </div>
    </section>

    <section class="ts-carte bloc" aria-labelledby="titre-cle">
      <div class="ts-carte__entete">
        <h2 id="titre-cle">{{ t('ecran.donnees.cle-publique-du-destinataire') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="explication">
          {{ t('ecran.donnees.enregistrez-la-cle-publique-openpgp') }}
          <code>{{ t('ecran.donnees.gpg-output-donnees-zip-decrypt-donnees-zip-gpg') }}</code>{{ t('ecran.donnees.exige-rsa-d-au-moins-3072-bits-ou-courbe') }}
        </p>
        @if (cle(); as enVigueur) {
          <dl class="cle-en-vigueur">
            <div>
              <dt>{{ t('ecran.donnees.empreinte-de-la-cle-en-vigueur') }}</dt>
              <dd><code class="empreinte">{{ groupee(enVigueur.empreinte) }}</code></dd>
            </div>
            <div>
              <dt>{{ t('ecran.donnees.algorithme') }}</dt>
              <dd>{{ t('ecran.donnees.bits', { algorithme: enVigueur.algorithme, bits: enVigueur.bits }) }}</dd>
            </div>
            <div>
              <dt>{{ t('ecran.donnees.enregistree') }}</dt>
              <dd>{{ t('ecran.donnees.le', { enregistreeA: (enVigueur.enregistreeA | date: 'yyyy-MM-dd HH:mm'), enregistreePar: enVigueur.enregistreePar }) }}</dd>
            </div>
          </dl>
        } @else {
          <p class="vide">{{ t('ecran.donnees.aucune-cle-enregistree-l-archive-est-exportee') }}</p>
        }
        <form class="formulaire-cle" (submit)="enregistrerLaCle($event)">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="cle-armure">
              {{ t(cle() ? 'ecran.donnees.nouvelle-cle-publique-remplace-la-cle' : 'ecran.donnees.cle-publique-openpgp-du-destinataire') }}
            </label>
            <span id="cle-aide" class="ts-champ__aide">
              {{ t('ecran.donnees.du-debut-begin-pgp-public-key-block-a-la-ligne') }}
              <code>{{ t('ecran.donnees.gpg-armor-export') }}</code>.
            </span>
            <textarea id="cle-armure" class="ts-champ__controle armure" rows="6" required maxlength="65536"
                      spellcheck="false" autocomplete="off"
                      [attr.aria-invalid]="erreurCle() ? 'true' : null"
                      [attr.aria-describedby]="erreurCle() ? 'cle-aide cle-erreur' : 'cle-aide'"
                      [value]="armure()" (input)="armure.set($any($event.target).value)"></textarea>
            @if (erreurCle()) {
              <span id="cle-erreur" class="ts-champ__aide ts-champ__aide--erreur" [tsRefusDuServeur]="erreurCle()">{{ erreurCle() }}</span>
            }
          </div>
          <button type="submit" class="ts-bouton" [disabled]="enregistrementEnCours()">
            {{ t(cle() ? 'ecran.donnees.remplacer-la-cle' : 'ecran.donnees.enregistrer-la-cle') }}
          </button>
        </form>
        <p class="ts-lecteur-ecran" role="status">{{ annonceCle() }}</p>
      </div>
    </section>

    <section class="ts-carte bloc" aria-labelledby="titre-paquets">
      <div class="ts-carte__entete">
        <h2 id="titre-paquets">{{ t('ecran.donnees.paquets-produits') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="precision">
          {{ t('ecran.donnees.la-plateforme-ne-conserve-pas-les-paquets') }} <code>{{ t('ecran.donnees.shasum-a-256-fichier-zip') }}</code>{{ t('ecran.donnees.a-celle-inscrite-ici-celle-du-fichier-chiffre') }}
        </p>
        @if (paquets().length === 0) {
          <p class="vide">{{ t('ecran.donnees.aucun-paquet-produit-pour-l-instant') }}</p>
        } @else {
          <ul class="paquets">
            @for (paquet of pagesDesPaquets.elements(); track paquet.identifiant) {
              <li class="paquet">
                <p class="paquet__resume">
                  <strong>{{ paquet.produitA | date: 'yyyy-MM-dd HH:mm' }}</strong>
                  <span>{{ t('ecran.donnees.par', { produitPar: paquet.produitPar }) }}</span>
                  <span>{{ t('ecran.donnees.ligne-s-fichier', { lignes: (paquet.lignes | number: '1.0-0'), fichiers: paquet.fichiers.length, kilooctets: kilooctets(paquet.octets) }) }}</span>
                  @if (paquet.demande) {
                    <span class="ts-badge ts-badge--information">{{ t('ecran.donnees.remis-pour-une-demande') }}</span>
                  }
                </p>
                <p class="precision">
                  {{ t('ecran.donnees.empreinte-de-l-archive') }} <code class="empreinte">{{ paquet.empreinte }}</code>
                </p>
                @if (paquet.chiffrement; as chiffrement) {
                  <p class="precision">
                    <span class="ts-badge ts-badge--succes">{{ t('ecran.donnees.chiffree') }}</span>
                    {{ t('ecran.donnees.pour-la-cle') }} <code class="empreinte">{{ groupee(chiffrement.cleDuDestinataire) }}</code>{{ t('ecran.donnees.fichier-chiffre-de-empreinte', { kilooctets: kilooctets(chiffrement.octets) }) }}
                    <code class="empreinte">{{ chiffrement.empreinte }}</code>
                  </p>
                } @else {
                  <p class="precision">{{ t('ecran.donnees.remise-en-clair-aucune-cle-du-destinataire') }}</p>
                }
                <details>
                  <summary>{{ t('ecran.donnees.manifeste-fichiers-schema', { fichiers: paquet.fichiers.length, versionDuSchema: paquet.versionDuSchema }) }}</summary>
                  <div class="tableau-defilant">
                    <table>
                      <caption class="ts-lecteur-ecran">{{ t('ecran.donnees.fichiers-du-paquet', { produitA: (paquet.produitA | date: 'yyyy-MM-dd HH:mm') }) }}</caption>
                      <thead>
                        <tr>
                          <th scope="col">{{ t('ecran.donnees.fichier-2') }}</th>
                          <th scope="col">{{ t('ecran.donnees.lignes') }}</th>
                          <th scope="col">{{ t('ecran.donnees.octets') }}</th>
                          <th scope="col">{{ t('ecran.donnees.empreinte-sha-256') }}</th>
                        </tr>
                      </thead>
                      <tbody>
                        @for (fichier of paquet.fichiers; track fichier.nom) {
                          <tr>
                            <td>{{ fichier.nom }}</td>
                            <td class="ts-chiffres">{{ fichier.lignes }}</td>
                            <td class="ts-chiffres">{{ fichier.octets }}</td>
                            <td><code class="empreinte">{{ fichier.empreinte }}</code></td>
                          </tr>
                        }
                      </tbody>
                    </table>
                  </div>
                </details>
              </li>
            }
          </ul>
          <ts-pagination [pagination]="pagesDesPaquets" [objet]="t('ecran.donnees.paquets-produits')" />
        }
      </div>
    </section>

    <section class="ts-carte bloc" aria-labelledby="titre-demandes">
      <div class="ts-carte__entete">
        <h2 id="titre-demandes">{{ t('ecran.donnees.demandes-de-transmission') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="precision">
          {{ t('ecran.donnees.contrat-10-23-03-d-vi-l-organisme-obtient-ses') }}
        </p>
        <form class="formulaire" (submit)="consigner($event)">
          <div class="ts-champ objet">
            <label class="ts-champ__intitule" for="demande-objet">{{ t('ecran.donnees.objet-de-la-demande') }}</label>
            <input id="demande-objet" class="ts-champ__controle" type="text" maxlength="500" required
                   [value]="objet()" (input)="objet.set($any($event.target).value)" />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="demande-recue">{{ t('ecran.donnees.recue') }}</label>
            <input id="demande-recue" class="ts-champ__controle" type="date" required
                   [value]="recueLe()" (input)="recueLe.set($any($event.target).value)" />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="demande-echeance">{{ t('ecran.donnees.delai-fixe-par-l-organisme') }}</label>
            <input id="demande-echeance" class="ts-champ__controle" type="date" required
                   [value]="echeance()" (input)="echeance.set($any($event.target).value)" />
          </div>
          <button type="submit" class="ts-bouton" [disabled]="consignationEnCours()">{{ t('ecran.donnees.consigner-la-demande') }}</button>
        </form>
        <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

        @if (demandes().length === 0) {
          <p class="vide">{{ t('ecran.donnees.aucune-demande-consignee') }}</p>
        } @else {
          <div class="tableau-defilant">
            <table>
              <caption class="ts-lecteur-ecran">{{ t('ecran.donnees.demandes-de-transmission-de-l-organisme') }}</caption>
              <thead>
                <tr>
                  <th scope="col">{{ t('ecran.donnees.recue') }}</th>
                  <th scope="col">{{ t('ecran.donnees.objet') }}</th>
                  <th scope="col">{{ t('ecran.donnees.delai-2') }}</th>
                  <th scope="col">{{ t('ecran.donnees.situation') }}</th>
                  <th scope="col">{{ t('ecran.donnees.remise') }}</th>
                </tr>
              </thead>
              <tbody>
                @for (demande of pagesDesDemandes.elements(); track demande.identifiant) {
                  <tr>
                    <td class="ts-chiffres">{{ demande.recueLe }}</td>
                    <td>{{ demande.objet }}</td>
                    <td class="ts-chiffres">{{ demande.echeance }}</td>
                    <td>
                      <span [class]="'ts-badge ' + classeDeSituation(demande.situation)">
                        {{ libelleDeSituation(demande) }}
                      </span>
                    </td>
                    <td>
                      @if (demande.remise) {
                        {{ demande.remise.remiseA | date: 'yyyy-MM-dd HH:mm' }}
                        <code class="empreinte">{{ demande.remise.empreinte }}</code>
                      } @else {
                        —
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
            <ts-pagination [pagination]="pagesDesDemandes" [objet]="t('ecran.donnees.demandes-de-transmission-de-l-organisme')" />
          </div>
        }
      </div>
    </section>
  `,
  styles: `
    .bloc {
      margin-top: var(--ts-espace-5);
    }

    .explication {
      margin: 0 0 var(--ts-espace-3);
    }

    .rangee,
    .formulaire {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-end;
      gap: var(--ts-espace-3);
    }

    .rangee .ts-champ,
    .formulaire .ts-champ {
      flex: 1 1 12rem;
      min-width: 0;
    }

    .formulaire .objet {
      flex: 3 1 18rem;
    }

    .precision,
    .vide {
      margin: var(--ts-espace-3) 0 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .confirmation:empty {
      display: none;
    }

    .cle-en-vigueur {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: var(--ts-espace-2);
      margin: 0 0 var(--ts-espace-3);
    }

    .cle-en-vigueur dt {
      font-weight: 600;
    }

    .cle-en-vigueur dd {
      margin: 0;
      min-width: 0;
    }

    .formulaire-cle {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      justify-items: start;
      gap: var(--ts-espace-3);
    }

    .formulaire-cle .ts-champ {
      width: 100%;
      min-width: 0;
    }

    .armure {
      font-family: var(--ts-police-chiffres);
      font-size: var(--ts-taille-s);
      resize: vertical;
    }

    /* Une empreinte est un seul mot de 64 signes : sans coupure, elle déborderait sur téléphone. */
    .empreinte {
      overflow-wrap: anywhere;
    }

    .paquets {
      list-style: none;
      margin: var(--ts-espace-3) 0 0;
      padding: 0;
      display: grid;
      /* Sans borne, une rangée de grille prend la largeur de son tableau et déborde du téléphone. */
      grid-template-columns: minmax(0, 1fr);
      gap: var(--ts-espace-4);
    }

    .paquet,
    .paquet details {
      min-width: 0;
    }

    .paquet__resume {
      display: flex;
      flex-wrap: wrap;
      align-items: baseline;
      gap: var(--ts-espace-2);
      margin: 0;
    }

    summary {
      cursor: pointer;
      min-height: 2.75rem;
      display: flex;
      align-items: center;
      margin-top: var(--ts-espace-2);
    }

    .tableau-defilant {
      overflow-x: auto;
      contain: paint;
      min-width: 0;
      max-width: 100%;
    }
  `,
})
export class Donnees implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_DONNEES);
  protected readonly pagesDesDemandes = new PaginationLocale(() => this.demandes());
  protected readonly pagesDesPaquets = new PaginationLocale(() => this.paquets());
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  protected readonly paquets = signal<readonly VuePaquet[]>([]);
  protected readonly demandes = signal<readonly VueDemande[]>([]);
  protected readonly demandesEnAttente = computed(() => this.demandes().filter((demande) => !demande.remise));
  protected readonly demandeServie = signal('');
  protected readonly exportEnCours = signal(false);
  protected readonly dernierExport = signal('');

  protected readonly cle = signal<VueCleDuDestinataire | null>(null);
  protected readonly armure = signal('');
  protected readonly erreurCle = signal('');
  protected readonly enregistrementEnCours = signal(false);
  protected readonly annonceCle = signal('');

  protected readonly objet = signal('');
  protected readonly recueLe = signal('');
  protected readonly echeance = signal('');
  protected readonly consignationEnCours = signal(false);
  protected readonly annonce = signal('');

  ngOnInit(): void {
    void this.chargerLesPaquets();
    void this.chargerLesDemandes();
    void this.chargerLaCle();
  }

  /** Enregistre la clé du destinataire, ou remplace celle en vigueur; un refus dit quoi corriger, sous le champ. */
  protected async enregistrerLaCle(evenement: Event): Promise<void> {
    evenement.preventDefault();
    this.enregistrementEnCours.set(true);
    this.erreurCle.set('');
    const remplacement = this.cle() !== null;
    try {
      const cle = await firstValueFrom(this.http.put<VueCleDuDestinataire>(urlApi(`${PREFIXE}/cle-du-destinataire`), {
        armure: this.armure(),
      }));
      this.cle.set(cle);
      this.armure.set('');
      this.annonceCle.set(this.t(remplacement ? 'ecran.donnees.cle-remplacee-empreinte' : 'ecran.donnees.cle-enregistree-empreinte', { groupee: Donnees.groupee(cle.empreinte) }));
      this.notifications.succes(this.t(remplacement ? 'ecran.donnees.cle-du-destinataire-remplacee' : 'ecran.donnees.cle-du-destinataire-enregistree'));
    } catch (erreur) {
      this.erreurCle.set(this.detail(erreur));
    } finally {
      this.enregistrementEnCours.set(false);
    }
  }

  /** L'empreinte par groupes de quatre signes, comme gpg --fingerprint l'affiche, pour la comparer à l'œil. */
  protected groupee(empreinte: string): string {
    return Donnees.groupee(empreinte);
  }

  private static groupee(empreinte: string): string {
    return empreinte.match(/.{1,4}/g)?.join(' ') ?? empreinte;
  }

  private detail(erreur: unknown): string {
    const detail = erreur instanceof HttpErrorResponse ? (erreur.error as { detail?: string } | null)?.detail : undefined;
    return detail ?? this.t('ecran.donnees.cle-non-enregistree');
  }

  protected async exporter(evenement: Event): Promise<void> {
    evenement.preventDefault();
    this.exportEnCours.set(true);
    const demande = this.demandeServie();
    const parametres = demande ? new HttpParams().set('demande', demande) : new HttpParams();
    try {
      const reponse = await firstValueFrom(
        this.http.get(urlApi(`${PREFIXE}/export`), { params: parametres, responseType: 'blob', observe: 'response' }),
      );
      const nom = Donnees.nomDuFichier(reponse);
      this.enregistrer(reponse.body!, nom);
      await Promise.all([this.chargerLesPaquets(), this.chargerLesDemandes()]);
      const produit = this.paquets()[0];
      this.dernierExport.set(this.t('ecran.donnees.donnees-exportees-empreinte-sha-256', { nom, empreinte: produit?.empreinte ?? 'inconnue' }));
      this.demandeServie.set('');
      this.notifications.succes(this.t('ecran.donnees.donnees-exportees'), demande ? this.t('ecran.donnees.la-remise-est-inscrite-au-registre') : undefined);
    } catch {
      // L'intercepteur d'erreurs a déjà informé l'utilisateur.
    } finally {
      this.exportEnCours.set(false);
    }
  }

  protected async consigner(evenement: Event): Promise<void> {
    evenement.preventDefault();
    this.consignationEnCours.set(true);
    try {
      await firstValueFrom(
        this.http.post<VueDemande>(urlApi(`${PREFIXE}/demandes`), {
          objet: this.objet(), recueLe: this.recueLe(), echeance: this.echeance(),
        }),
      );
      this.objet.set('');
      this.recueLe.set('');
      this.echeance.set('');
      await this.chargerLesDemandes();
      this.annonce.set(this.t('ecran.donnees.demande-consignee'));
    } catch {
      // L'intercepteur d'erreurs a déjà dit quoi corriger.
    } finally {
      this.consignationEnCours.set(false);
    }
  }

  protected libelleDeSituation(demande: VueDemande): string {
    switch (demande.situation) {
      case 'EN_COURS':
        return demande.joursRestants === 0 ? this.t('ecran.donnees.en-cours-echeance-aujourd-hui') : this.t('ecran.donnees.en-cours-jour-s-restant', { joursRestants: demande.joursRestants });
      case 'ECHEANCE_DEPASSEE':
        return this.t('ecran.donnees.delai-depasse-de-jour', { joursRestants: -demande.joursRestants });
      case 'REMISE_DANS_LE_DELAI':
        return this.t('ecran.donnees.remise-dans-le-delai');
      case 'REMISE_EN_RETARD':
        return this.t('ecran.donnees.remise-en-retard');
    }
  }

  protected classeDeSituation(situation: SituationDeLaDemande): string {
    switch (situation) {
      case 'EN_COURS':
        return 'ts-badge--vigilance';
      case 'ECHEANCE_DEPASSEE':
        return 'ts-badge--critique';
      case 'REMISE_DANS_LE_DELAI':
        return 'ts-badge--succes';
      case 'REMISE_EN_RETARD':
        return 'ts-badge--urgente';
    }
  }

  protected kilooctets(octets: number): string {
    return octets < 1024 * 1024 ? this.t('ecran.donnees.ko', { max: Math.max(1, Math.round(octets / 1024)) }) : this.t('ecran.donnees.mo', { octets: new Intl.NumberFormat(regionDuDocument(), { minimumFractionDigits: 1, maximumFractionDigits: 1 }).format(octets / (1024 * 1024)) });
  }

  private static nomDuFichier(reponse: HttpResponse<Blob>): string {
    const disposition = reponse.headers.get('Content-Disposition') ?? '';
    return /filename="([^"]+)"/.exec(disposition)?.[1] ?? 'donnees-de-l-etablissement.zip';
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

  private async chargerLesPaquets(): Promise<void> {
    this.paquets.set(await firstValueFrom(this.http.get<VuePaquet[]>(urlApi(`${PREFIXE}/paquets`))).catch(() => []));
  }

  private async chargerLaCle(): Promise<void> {
    this.cle.set(await firstValueFrom(this.http.get<VueCleDuDestinataire | null>(urlApi(`${PREFIXE}/cle-du-destinataire`)))
      .catch(() => null));
  }

  private async chargerLesDemandes(): Promise<void> {
    this.demandes.set(await firstValueFrom(this.http.get<VueDemande[]>(urlApi(`${PREFIXE}/demandes`))).catch(() => []));
  }
}
