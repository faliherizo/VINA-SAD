import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, ElementRef, OnInit, inject, signal, viewChild } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';

export interface VueClient {
  readonly identifiant: string;
  readonly identifiantDeClient: string;
  readonly compte: string;
  readonly scopes: readonly string[];
  readonly liaisonAuCertificat: boolean;
  readonly enregistrePar: string;
  readonly enregistreLe: string;
  readonly actif: boolean;
  readonly revoquePar: string | null;
  readonly revoqueLe: string | null;
  readonly motifDeRevocation: string | null;
}

export interface VueScope {
  readonly code: string;
  readonly libelle: string;
}

export interface VueAdministration {
  readonly emetteur: { readonly configure: boolean; readonly emetteur: string; readonly audience: string };
  readonly clientsExternes: { readonly clients: readonly VueClient[]; readonly scopes: readonly VueScope[] };
}

interface Saisie {
  readonly identifiantDeClient: string;
  readonly compte: string;
  readonly scopes: readonly string[];
  readonly liaisonAuCertificat: boolean;
}

const SAISIE_VIDE: Saisie = { identifiantDeClient: '', compte: '', scopes: [], liaisonAuCertificat: false };

/**
 * Clients de l'API d'échange externe (critères 8.4 et 19.2, ADR-0096) — l'administration de l'établissement
 * enregistre les systèmes partenaires admis (client de l'émetteur, compte de service, scopes accordés, liaison au
 * certificat), les consulte et les révoque, motif à l'appui.
 *
 * <p>L'écran ne valide rien lui-même : le serveur refuse ce qui viole une règle (compte qui n'est pas un compte de
 * service partenaire, identifiant déjà pris, aucun scope) et son message s'affiche dans la région « Messages ».
 */
@Component({
  selector: 'ts-clients-externes',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Clients de l’API externe</h1>
        <p class="ts-entete-page__precision">
          Les systèmes de vos partenaires qui échangent avec la plateforme sans passer par le portail : chacun présente
          un jeton de l’émetteur, agit sous un compte de service rattaché à son partenaire, et n’ouvre que les scopes
          que vous lui accordez.
        </p>
      </div>
    </header>

    @if (administration(); as vue) {
      @if (vue.emetteur.configure) {
        <p class="ts-avis ts-avis--information">
          Émetteur de jetons exigé : <strong class="valeur">{{ vue.emetteur.emetteur }}</strong> — audience
          <strong class="valeur">{{ vue.emetteur.audience }}</strong>. Déclarez chaque client chez cet émetteur avant
          de l’enregistrer ici.
        </p>
      } @else {
        <p class="ts-avis ts-avis--avertissement">
          Aucun émetteur de jetons n’est configuré : l’API externe refuse tout appel. Les clients enregistrés ici ne
          pourront appeler qu’une fois l’émetteur de l’organisme branché.
        </p>
      }

      <section class="ts-carte" aria-labelledby="titre-enregistrer">
        <div class="ts-carte__entete"><h2 id="titre-enregistrer">Enregistrer un client</h2></div>
        <form class="ts-carte__corps" novalidate (submit)="$event.preventDefault(); enregistrer()">
          <div class="deux">
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="client-identifiant">Identifiant du client chez l’émetteur</label>
              <input id="client-identifiant" class="ts-champ__controle" type="text" autocomplete="off" maxlength="255"
                     aria-describedby="client-identifiant-aide" [value]="saisie().identifiantDeClient"
                     (input)="modifier('identifiantDeClient', $any($event.target).value)" />
              <p id="client-identifiant-aide" class="attenue">Le « client_id » que l’émetteur inscrit dans le jeton.</p>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="client-compte">Compte de service</label>
              <input id="client-compte" class="ts-champ__controle" type="text" autocomplete="off" maxlength="128"
                     aria-describedby="client-compte-aide" [value]="saisie().compte"
                     (input)="modifier('compte', $any($event.target).value)" />
              <p id="client-compte-aide" class="attenue">
                Un compte de l’établissement au seul rôle partenaire, rattaché au partenaire dans le répertoire.
              </p>
            </div>
          </div>
          <fieldset class="groupe">
            <legend>Scopes accordés</legend>
            @for (scope of vue.clientsExternes.scopes; track scope.code) {
              <label class="case">
                <input type="checkbox" [checked]="saisie().scopes.includes(scope.code)"
                       (change)="cocher(scope.code, $any($event.target).checked)" />
                <span><span class="valeur">{{ scope.code }}</span> — {{ scope.libelle }}</span>
              </label>
            }
          </fieldset>
          <label class="case">
            <input type="checkbox" [checked]="saisie().liaisonAuCertificat"
                   (change)="modifierLaLiaison($any($event.target).checked)" />
            <span>Exiger que chaque jeton soit lié au certificat client (TLS mutuel, RFC 8705)</span>
          </label>
          <div class="actions">
            <button type="submit" class="ts-bouton ts-bouton--principal">Enregistrer le client</button>
          </div>
        </form>
      </section>

      <h2 class="titre-liste">Clients enregistrés</h2>
      <p class="attenue" role="status">{{ etat() }}</p>
      @for (client of vue.clientsExternes.clients; track client.identifiant) {
        <section class="ts-carte client" [attr.aria-labelledby]="'client-' + client.identifiant">
          <div class="ts-carte__entete">
            <h3 [id]="'client-' + client.identifiant" class="valeur">{{ client.identifiantDeClient }}</h3>
            @if (client.actif) {
              <span class="ts-badge ts-badge--succes">Actif</span>
            } @else {
              <span class="ts-badge ts-badge--neutre">Révoqué</span>
            }
          </div>
          <div class="ts-carte__corps">
            <dl class="details">
              <dt>Compte de service</dt>
              <dd class="valeur">{{ client.compte }}</dd>
              <dt>Scopes accordés</dt>
              <dd>
                <ul class="scopes">
                  @for (code of client.scopes; track code) {
                    <li><span class="valeur">{{ code }}</span> — {{ libelleDuScope(code) }}</li>
                  }
                </ul>
              </dd>
              <dt>Liaison au certificat</dt>
              <dd>{{ client.liaisonAuCertificat ? 'Exigée' : 'Non exigée' }}</dd>
              <dt>Enregistré</dt>
              <dd>{{ client.enregistrePar }}, {{ client.enregistreLe | date: 'medium' }}</dd>
              @if (!client.actif) {
                <dt>Révoqué</dt>
                <dd>{{ client.revoquePar }}, {{ client.revoqueLe | date: 'medium' }} — {{ client.motifDeRevocation }}</dd>
              }
            </dl>

            @if (client.actif) {
              @if (enRevocation() === client.identifiant) {
                <form class="revocation" novalidate (submit)="$event.preventDefault(); revoquer(client)">
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" [for]="'motif-' + client.identifiant">
                      Motif de la révocation
                    </label>
                    <textarea #motif class="ts-champ__controle" rows="2" maxlength="500"
                              [id]="'motif-' + client.identifiant" [value]="motifSaisi()"
                              (input)="motifSaisi.set($any($event.target).value)"></textarea>
                  </div>
                  <p class="attenue">Les jetons de ce client seront refusés aussitôt, même encore valides chez
                    l’émetteur. La révocation ne se défait pas.</p>
                  <div class="actions">
                    <button type="submit" class="ts-bouton ts-bouton--danger">
                      Confirmer la révocation<span class="ts-lecteur-ecran"> — {{ client.identifiantDeClient }}</span>
                    </button>
                    <button type="button" class="ts-bouton" (click)="annuler()">Annuler</button>
                  </div>
                </form>
              } @else {
                <div class="actions">
                  <button type="button" class="ts-bouton" (click)="ouvrirLaRevocation(client)">
                    Révoquer<span class="ts-lecteur-ecran"> — {{ client.identifiantDeClient }}</span>
                  </button>
                </div>
              }
            }
          </div>
        </section>
      }
    } @else {
      <p class="attenue" role="status">{{ chargement() ? 'Chargement…' : 'Les clients n’ont pas pu être lus.' }}</p>
    }
  `,
  styles: `
    .deux {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(100%, 18rem), 1fr));
      gap: var(--ts-espace-2) var(--ts-espace-3);
    }

    .groupe {
      margin: var(--ts-espace-3) 0 0;
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-s);
      padding: var(--ts-espace-2) var(--ts-espace-3);
      min-width: 0;
    }

    .case {
      display: flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: 32px;
      margin-top: var(--ts-espace-2);
    }

    .case input {
      width: 24px;
      height: 24px;
      flex: none;
    }

    .valeur {
      overflow-wrap: anywhere;
      font-family: var(--ts-police-chiffres);
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      margin-top: var(--ts-espace-3);
    }

    .titre-liste {
      margin: var(--ts-espace-4) 0 var(--ts-espace-1);
    }

    .client {
      margin-top: var(--ts-espace-3);
    }

    .ts-carte__entete {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-1) var(--ts-espace-3);
      align-items: center;
    }

    .ts-carte__entete h3 {
      margin: 0;
    }

    .details {
      display: grid;
      grid-template-columns: minmax(0, max-content) minmax(0, 1fr);
      gap: var(--ts-espace-1) var(--ts-espace-3);
      margin: 0;
    }

    .details dt {
      font-weight: var(--ts-graisse-forte);
    }

    .details dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .scopes {
      margin: 0;
      padding-left: var(--ts-espace-3);
    }

    .attenue {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    @media (max-width: 30rem) {
      .details {
        grid-template-columns: minmax(0, 1fr);
      }
    }
  `,
})
export class ClientsExternes implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);
  private readonly champDuMotif = viewChild<ElementRef<HTMLTextAreaElement>>('motif');

  protected readonly administration = signal<VueAdministration | null>(null);
  protected readonly chargement = signal(true);
  protected readonly saisie = signal<Saisie>(SAISIE_VIDE);
  protected readonly enRevocation = signal<string | null>(null);
  protected readonly motifSaisi = signal('');

  ngOnInit(): void {
    void this.charger();
  }

  protected etat(): string {
    const nombre = this.administration()?.clientsExternes.clients.length ?? 0;
    if (nombre === 0) {
      return 'Aucun client enregistré : l’API externe n’admet encore aucun système de cet établissement.';
    }
    return `${nombre} client${nombre > 1 ? 's' : ''} enregistré${nombre > 1 ? 's' : ''}.`;
  }

  protected libelleDuScope(code: string): string {
    return this.administration()?.clientsExternes.scopes.find((scope) => scope.code === code)?.libelle ?? code;
  }

  protected modifier(champ: 'identifiantDeClient' | 'compte', valeur: string): void {
    this.saisie.update((saisie) => ({ ...saisie, [champ]: valeur }));
  }

  protected modifierLaLiaison(exigee: boolean): void {
    this.saisie.update((saisie) => ({ ...saisie, liaisonAuCertificat: exigee }));
  }

  protected cocher(code: string, coche: boolean): void {
    this.saisie.update((saisie) => ({
      ...saisie,
      scopes: coche ? [...saisie.scopes.filter((autre) => autre !== code), code] : saisie.scopes.filter((autre) => autre !== code),
    }));
  }

  protected async enregistrer(): Promise<void> {
    const saisie = this.saisie();
    try {
      await firstValueFrom(
        this.http.post<VueClient>(urlApi('/api/administration/clients-externes'), {
          identifiantDeClient: saisie.identifiantDeClient.trim(),
          compte: saisie.compte.trim(),
          scopes: saisie.scopes,
          liaisonAuCertificat: saisie.liaisonAuCertificat,
        }),
      );
      this.notifications.succes('Client enregistré', `${saisie.identifiantDeClient.trim()} peut appeler l’API externe.`);
      this.saisie.set(SAISIE_VIDE);
      await this.charger();
    } catch {
      // Le refus du serveur (compte, identifiant déjà pris, aucun scope) est affiché par l'intercepteur.
    }
  }

  protected ouvrirLaRevocation(client: VueClient): void {
    this.motifSaisi.set('');
    this.enRevocation.set(client.identifiant);
    // Le champ du motif n'existe qu'après le rendu : le focus y va dès qu'il paraît.
    setTimeout(() => this.champDuMotif()?.nativeElement.focus());
  }

  protected annuler(): void {
    this.enRevocation.set(null);
  }

  protected async revoquer(client: VueClient): Promise<void> {
    try {
      await firstValueFrom(
        this.http.post<VueClient>(
          urlApi(`/api/administration/clients-externes/${encodeURIComponent(client.identifiant)}/revocation`),
          { motif: this.motifSaisi() },
        ),
      );
      this.notifications.succes('Client révoqué', `Les jetons de ${client.identifiantDeClient} sont désormais refusés.`);
      this.enRevocation.set(null);
      await this.charger();
    } catch {
      // Le refus du serveur (motif absent, déjà révoqué) est affiché par l'intercepteur.
    }
  }

  private async charger(): Promise<void> {
    this.chargement.set(true);
    try {
      this.administration.set(
        await firstValueFrom(this.http.get<VueAdministration>(urlApi('/api/administration/clients-externes'))),
      );
    } catch {
      this.administration.set(null);
    } finally {
      this.chargement.set(false);
    }
  }
}
