import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpClient, HttpErrorResponse, HttpParams, HttpResponse } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';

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
  imports: [DatePipe, DecimalPipe],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Données de l'établissement</h1>
        <p class="ts-entete-page__precision">
          Toutes les données de l'établissement, à emporter librement dans un format ouvert, et le
          suivi des demandes de transmission de l'organisme.
        </p>
      </div>
    </header>

    <section class="ts-carte" aria-labelledby="titre-export">
      <div class="ts-carte__entete">
        <h2 id="titre-export">Exporter les données</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="explication">
          L'archive ZIP contient chaque table — identités, dossiers, mesures, réponses, journal et
          paramétrage compris — en deux formats : un fichier CSV (UTF-8) pour le tableur, et le même
          en JSON Lines, qui garde les types (nombres, booléens, valeurs absentes, dates ISO 8601).
          S'y ajoutent le dictionnaire des données et un manifeste donnant, pour chaque fichier, son
          nombre de lignes et son empreinte SHA-256. Les secrets
          d'authentification n'en font pas partie; le dictionnaire dit pourquoi. L'export est
          journalisé.
        </p>
        <p class="explication forme-de-l-archive">
          @if (cle(); as enVigueur) {
            L'archive sera chiffrée pour la clé du destinataire d'empreinte
            <code class="empreinte">{{ groupee(enVigueur.empreinte) }}</code> (fichier <code>.zip.gpg</code>).
          } @else {
            Aucune clé du destinataire n'est enregistrée : l'archive sera exportée en clair.
          }
        </p>
        <form class="rangee" (submit)="exporter($event)">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="donnees-demande">En réponse à une demande (facultatif)</label>
            <select id="donnees-demande" class="ts-champ__controle" [value]="demandeServie()"
                    (change)="demandeServie.set($any($event.target).value)">
              <option value="">Aucune — export à l'initiative de l'établissement</option>
              @for (demande of demandesEnAttente(); track demande.identifiant) {
                <option [value]="demande.identifiant">{{ demande.objet }} — délai : {{ demande.echeance }}</option>
              }
            </select>
          </div>
          <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="exportEnCours()">
            {{ exportEnCours() ? 'Export en cours…' : cle() ? 'Exporter toutes les données (ZIP chiffré)' : 'Exporter toutes les données (ZIP)' }}
          </button>
        </form>
        <!-- Durable, non passagère : une confirmation qui s'efface peut disparaître avant d'être
             lue (WCAG 2.2.1). -->
        <p class="precision confirmation" role="status">{{ dernierExport() }}</p>
      </div>
    </section>

    <section class="ts-carte bloc" aria-labelledby="titre-cle">
      <div class="ts-carte__entete">
        <h2 id="titre-cle">Clé publique du destinataire</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="explication">
          Enregistrez la clé publique OpenPGP du destinataire que l'organisme désigne : chaque archive
          exportée ensuite est chiffrée pour elle (OpenPGP, AES-256 avec contrôle d'intégrité), et seul
          le détenteur de la clé privée l'ouvre, par exemple avec
          <code>gpg --output donnees.zip --decrypt donnees.zip.gpg</code>. Exigé : RSA d'au moins
          3072 bits ou courbe elliptique d'au moins 256 bits. Ne collez jamais la clé privée.
        </p>
        @if (cle(); as enVigueur) {
          <dl class="cle-en-vigueur">
            <div>
              <dt>Empreinte de la clé en vigueur</dt>
              <dd><code class="empreinte">{{ groupee(enVigueur.empreinte) }}</code></dd>
            </div>
            <div>
              <dt>Algorithme</dt>
              <dd>{{ enVigueur.algorithme }}, {{ enVigueur.bits }} bits</dd>
            </div>
            <div>
              <dt>Enregistrée</dt>
              <dd>le {{ enVigueur.enregistreeA | date: 'yyyy-MM-dd HH:mm' }} par {{ enVigueur.enregistreePar }}</dd>
            </div>
          </dl>
        } @else {
          <p class="vide">Aucune clé enregistrée : l'archive est exportée en clair.</p>
        }
        <form class="formulaire-cle" (submit)="enregistrerLaCle($event)">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="cle-armure">
              {{ cle() ? 'Nouvelle clé publique (remplace la clé en vigueur)' : 'Clé publique OpenPGP du destinataire' }}
            </label>
            <span id="cle-aide" class="ts-champ__aide">
              Du début « -----BEGIN PGP PUBLIC KEY BLOCK----- » à la ligne de fin, par exemple la sortie de
              <code>gpg --armor --export</code>.
            </span>
            <textarea id="cle-armure" class="ts-champ__controle armure" rows="6" required maxlength="65536"
                      spellcheck="false" autocomplete="off"
                      [attr.aria-invalid]="erreurCle() ? 'true' : null"
                      [attr.aria-describedby]="erreurCle() ? 'cle-aide cle-erreur' : 'cle-aide'"
                      [value]="armure()" (input)="armure.set($any($event.target).value)"></textarea>
            @if (erreurCle()) {
              <span id="cle-erreur" class="ts-champ__aide ts-champ__aide--erreur">{{ erreurCle() }}</span>
            }
          </div>
          <button type="submit" class="ts-bouton" [disabled]="enregistrementEnCours()">
            {{ cle() ? 'Remplacer la clé' : 'Enregistrer la clé' }}
          </button>
        </form>
        <p class="ts-lecteur-ecran" role="status">{{ annonceCle() }}</p>
      </div>
    </section>

    <section class="ts-carte bloc" aria-labelledby="titre-paquets">
      <div class="ts-carte__entete">
        <h2 id="titre-paquets">Paquets produits</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="precision">
          La plateforme ne conserve pas les paquets. Pour vérifier un fichier reçu, comparez son
          empreinte SHA-256 (par exemple <code>shasum -a 256 fichier.zip</code>) à celle inscrite ici :
          celle du fichier chiffré avant de le déchiffrer, celle de l'archive après.
        </p>
        @if (paquets().length === 0) {
          <p class="vide">Aucun paquet produit pour l'instant.</p>
        } @else {
          <ul class="paquets">
            @for (paquet of paquets(); track paquet.identifiant) {
              <li class="paquet">
                <p class="paquet__resume">
                  <strong>{{ paquet.produitA | date: 'yyyy-MM-dd HH:mm' }}</strong>
                  <span>par {{ paquet.produitPar }}</span>
                  <span>{{ paquet.lignes | number: '1.0-0' }} ligne(s), {{ paquet.fichiers.length }} fichier(s), {{ kilooctets(paquet.octets) }}</span>
                  @if (paquet.demande) {
                    <span class="ts-badge ts-badge--information">Remis pour une demande</span>
                  }
                </p>
                <p class="precision">
                  Empreinte de l'archive : <code class="empreinte">{{ paquet.empreinte }}</code>
                </p>
                @if (paquet.chiffrement; as chiffrement) {
                  <p class="precision">
                    <span class="ts-badge ts-badge--succes">Chiffrée</span>
                    pour la clé <code class="empreinte">{{ groupee(chiffrement.cleDuDestinataire) }}</code>;
                    fichier chiffré de {{ kilooctets(chiffrement.octets) }}, empreinte
                    <code class="empreinte">{{ chiffrement.empreinte }}</code>
                  </p>
                } @else {
                  <p class="precision">Remise en clair : aucune clé du destinataire n'était enregistrée.</p>
                }
                <details>
                  <summary>Manifeste ({{ paquet.fichiers.length }} fichiers, schéma {{ paquet.versionDuSchema }})</summary>
                  <div class="tableau-defilant">
                    <table>
                      <caption class="ts-lecteur-ecran">Fichiers du paquet du {{ paquet.produitA | date: 'yyyy-MM-dd HH:mm' }}</caption>
                      <thead>
                        <tr>
                          <th scope="col">Fichier</th>
                          <th scope="col">Lignes</th>
                          <th scope="col">Octets</th>
                          <th scope="col">Empreinte SHA-256</th>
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
        }
      </div>
    </section>

    <section class="ts-carte bloc" aria-labelledby="titre-demandes">
      <div class="ts-carte__entete">
        <h2 id="titre-demandes">Demandes de transmission</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="precision">
          Contrat, 10.23.03 d) vi) : l'organisme obtient ses renseignements, sans frais, dans le délai
          qu'il fixe. Consignez chaque demande reçue; la remise s'inscrit d'elle-même lorsque vous
          exportez en réponse.
        </p>
        <form class="formulaire" (submit)="consigner($event)">
          <div class="ts-champ objet">
            <label class="ts-champ__intitule" for="demande-objet">Objet de la demande</label>
            <input id="demande-objet" class="ts-champ__controle" type="text" maxlength="500" required
                   [value]="objet()" (input)="objet.set($any($event.target).value)" />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="demande-recue">Reçue le</label>
            <input id="demande-recue" class="ts-champ__controle" type="date" required
                   [value]="recueLe()" (input)="recueLe.set($any($event.target).value)" />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="demande-echeance">Délai fixé par l'organisme</label>
            <input id="demande-echeance" class="ts-champ__controle" type="date" required
                   [value]="echeance()" (input)="echeance.set($any($event.target).value)" />
          </div>
          <button type="submit" class="ts-bouton" [disabled]="consignationEnCours()">Consigner la demande</button>
        </form>
        <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

        @if (demandes().length === 0) {
          <p class="vide">Aucune demande consignée.</p>
        } @else {
          <div class="tableau-defilant">
            <table>
              <caption class="ts-lecteur-ecran">Demandes de transmission de l'organisme</caption>
              <thead>
                <tr>
                  <th scope="col">Reçue le</th>
                  <th scope="col">Objet</th>
                  <th scope="col">Délai</th>
                  <th scope="col">Situation</th>
                  <th scope="col">Remise</th>
                </tr>
              </thead>
              <tbody>
                @for (demande of demandes(); track demande.identifiant) {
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
      this.annonceCle.set(`${remplacement ? 'Clé remplacée' : 'Clé enregistrée'}. Empreinte : ${Donnees.groupee(cle.empreinte)}.`);
      this.notifications.succes(remplacement ? 'Clé du destinataire remplacée.' : 'Clé du destinataire enregistrée.');
    } catch (erreur) {
      this.erreurCle.set(Donnees.detail(erreur));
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

  private static detail(erreur: unknown): string {
    const detail = erreur instanceof HttpErrorResponse ? (erreur.error as { detail?: string } | null)?.detail : undefined;
    return detail ?? 'La clé n\'a pas pu être enregistrée : vérifiez qu\'elle est copiée en entier.';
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
      this.dernierExport.set(`Données exportées : ${nom}. Empreinte SHA-256 de l'archive : ${produit?.empreinte ?? 'inconnue'}.`);
      this.demandeServie.set('');
      this.notifications.succes('Données exportées.', demande ? 'La remise est inscrite au registre des demandes.' : undefined);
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
      this.annonce.set('Demande consignée.');
    } catch {
      // L'intercepteur d'erreurs a déjà dit quoi corriger.
    } finally {
      this.consignationEnCours.set(false);
    }
  }

  protected libelleDeSituation(demande: VueDemande): string {
    switch (demande.situation) {
      case 'EN_COURS':
        return demande.joursRestants === 0 ? 'En cours — échéance aujourd’hui' : `En cours — ${demande.joursRestants} jour(s) restant(s)`;
      case 'ECHEANCE_DEPASSEE':
        return `Délai dépassé de ${-demande.joursRestants} jour(s)`;
      case 'REMISE_DANS_LE_DELAI':
        return 'Remise dans le délai';
      case 'REMISE_EN_RETARD':
        return 'Remise en retard';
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
    return octets < 1024 * 1024 ? `${Math.max(1, Math.round(octets / 1024))} Ko` : `${(octets / (1024 * 1024)).toFixed(1)} Mo`;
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
