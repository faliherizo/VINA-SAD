import { DateRegionale } from '../../noyau/formats-regionaux';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, ElementRef, OnInit, inject, signal, viewChild } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_CLIENTS_EXTERNES } from './libelles-clients-externes';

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
  imports: [DateRegionale],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.clients-externes.clients-de-l-api-externe') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.clients-externes.les-systemes-de-vos-partenaires-qui-echangent') }}
        </p>
      </div>
    </header>

    @if (administration(); as vue) {
      @if (vue.emetteur.configure) {
        <p class="ts-avis ts-avis--information">
          {{ t('ecran.clients-externes.emetteur-de-jetons-exige') }} <strong class="valeur">{{ vue.emetteur.emetteur }}</strong> {{ t('ecran.clients-externes.audience') }}
          <strong class="valeur">{{ vue.emetteur.audience }}</strong>{{ t('ecran.clients-externes.declarez-chaque-client-chez-cet-emetteur-avant') }}
        </p>
      } @else {
        <p class="ts-avis ts-avis--avertissement">
          {{ t('ecran.clients-externes.aucun-emetteur-de-jetons-n-est-configure-l-api') }}
        </p>
      }

      <section class="ts-carte" aria-labelledby="titre-enregistrer">
        <div class="ts-carte__entete"><h2 id="titre-enregistrer">{{ t('ecran.clients-externes.enregistrer-un-client') }}</h2></div>
        <form class="ts-carte__corps" novalidate (submit)="$event.preventDefault(); enregistrer()">
          <div class="deux">
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="client-identifiant">{{ t('ecran.clients-externes.identifiant-du-client-chez-l-emetteur') }}</label>
              <input id="client-identifiant" class="ts-champ__controle" type="text" autocomplete="off" maxlength="255"
                     aria-describedby="client-identifiant-aide" [value]="saisie().identifiantDeClient"
                     (input)="modifier('identifiantDeClient', $any($event.target).value)" />
              <p id="client-identifiant-aide" class="attenue">{{ t('ecran.clients-externes.le-client-id-que-l-emetteur-inscrit') }}</p>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="client-compte">{{ t('ecran.clients-externes.compte-de-service') }}</label>
              <input id="client-compte" class="ts-champ__controle" type="text" autocomplete="off" maxlength="128"
                     aria-describedby="client-compte-aide" [value]="saisie().compte"
                     (input)="modifier('compte', $any($event.target).value)" />
              <p id="client-compte-aide" class="attenue">
                {{ t('ecran.clients-externes.un-compte-de-l-etablissement-au-seul-role') }}
              </p>
            </div>
          </div>
          <fieldset class="groupe">
            <legend>{{ t('ecran.clients-externes.scopes-accordes') }}</legend>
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
            <span>{{ t('ecran.clients-externes.exiger-que-chaque-jeton-soit-lie-au-certificat') }}</span>
          </label>
          <div class="actions">
            <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.clients-externes.enregistrer-le-client') }}</button>
          </div>
        </form>
      </section>

      <h2 class="titre-liste">{{ t('ecran.clients-externes.clients-enregistres') }}</h2>
      <p class="attenue" role="status">{{ etat() }}</p>
      @for (client of vue.clientsExternes.clients; track client.identifiant) {
        <section class="ts-carte client" [attr.aria-labelledby]="'client-' + client.identifiant">
          <div class="ts-carte__entete">
            <h3 [id]="'client-' + client.identifiant" class="valeur">{{ client.identifiantDeClient }}</h3>
            @if (client.actif) {
              <span class="ts-badge ts-badge--succes">{{ t('ecran.clients-externes.actif') }}</span>
            } @else {
              <span class="ts-badge ts-badge--neutre">{{ t('ecran.clients-externes.revoque') }}</span>
            }
          </div>
          <div class="ts-carte__corps">
            <dl class="details">
              <dt>{{ t('ecran.clients-externes.compte-de-service') }}</dt>
              <dd class="valeur">{{ client.compte }}</dd>
              <dt>{{ t('ecran.clients-externes.scopes-accordes') }}</dt>
              <dd>
                <ul class="scopes">
                  @for (code of client.scopes; track code) {
                    <li><span class="valeur">{{ code }}</span> — {{ libelleDuScope(code) }}</li>
                  }
                </ul>
              </dd>
              <dt>{{ t('ecran.clients-externes.liaison-au-certificat') }}</dt>
              <dd>{{ t(client.liaisonAuCertificat ? 'ecran.clients-externes.exigee' : 'ecran.clients-externes.non-exigee') }}</dd>
              <dt>{{ t('ecran.clients-externes.enregistre') }}</dt>
              <dd>{{ client.enregistrePar }}, {{ client.enregistreLe | date: 'medium' }}</dd>
              @if (!client.actif) {
                <dt>{{ t('ecran.clients-externes.revoque') }}</dt>
                <dd>{{ client.revoquePar }}, {{ client.revoqueLe | date: 'medium' }} — {{ client.motifDeRevocation }}</dd>
              }
            </dl>

            @if (client.actif) {
              @if (enRevocation() === client.identifiant) {
                <form class="revocation" novalidate (submit)="$event.preventDefault(); revoquer(client)">
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" [for]="'motif-' + client.identifiant">
                      {{ t('ecran.clients-externes.motif-de-la-revocation') }}
                    </label>
                    <textarea #motif class="ts-champ__controle" rows="2" maxlength="500"
                              [id]="'motif-' + client.identifiant" [value]="motifSaisi()"
                              (input)="motifSaisi.set($any($event.target).value)"></textarea>
                  </div>
                  <p class="attenue">{{ t('ecran.clients-externes.les-jetons-de-ce-client-seront-refuses') }}</p>
                  <div class="actions">
                    <button type="submit" class="ts-bouton ts-bouton--danger">
                      {{ t('ecran.clients-externes.confirmer-la-revocation') }}<span class="ts-lecteur-ecran"> — {{ client.identifiantDeClient }}</span>
                    </button>
                    <button type="button" class="ts-bouton" (click)="annuler()">{{ t('ecran.clients-externes.annuler') }}</button>
                  </div>
                </form>
              } @else {
                <div class="actions">
                  <button type="button" class="ts-bouton" (click)="ouvrirLaRevocation(client)">
                    {{ t('ecran.clients-externes.revoquer') }}<span class="ts-lecteur-ecran"> — {{ client.identifiantDeClient }}</span>
                  </button>
                </div>
              }
            }
          </div>
        </section>
      }
    } @else {
      <p class="attenue" role="status">{{ t(chargement() ? 'ecran.clients-externes.chargement' : 'ecran.clients-externes.les-clients-n-ont-pas-pu-etre-lus') }}</p>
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
  protected readonly t = libellesDeLEcran(LIBELLES_CLIENTS_EXTERNES);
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
      return this.t('ecran.clients-externes.aucun-client-enregistre-l-api-externe-n-admet');
    }
    return this.t(nombre > 1 ? 'ecran.clients-externes.clients-enregistres-2' : 'ecran.clients-externes.client-enregistre', { nombre });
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
      this.notifications.succes(this.t('ecran.clients-externes.client-enregistre-2'), this.t('ecran.clients-externes.peut-appeler-l-api-externe', { identifiantDeClient: saisie.identifiantDeClient.trim() }));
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
      this.notifications.succes(this.t('ecran.clients-externes.client-revoque'), this.t('ecran.clients-externes.les-jetons-de-sont-desormais-refuses', { identifiantDeClient: client.identifiantDeClient }));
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
