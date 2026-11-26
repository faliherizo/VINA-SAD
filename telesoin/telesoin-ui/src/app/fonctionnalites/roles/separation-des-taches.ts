import { DateRegionale } from '../../noyau/formats-regionaux';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, input, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SEPARATION_DES_TACHES } from './libelles-separation-des-taches';
import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';

/** Critère 18.8 : deux permissions qu'une même personne ne peut détenir ensemble. */
interface VueIncompatibilite {
  readonly id: string;
  readonly premiere: string;
  readonly seconde: string;
  readonly motif: string;
  readonly declareePar: string;
  readonly declareeLe: string;
}

const ADRESSE = '/api/administration/roles/incompatibilites';
const MOTIF_MAXIMAL = 500;

/**
 * Séparation des tâches (critère 18.8, ADR-0082) — l'administration déclare les paires de permissions
 * qu'aucun rôle ni aucun cumul de rôles d'une personne ne peut réunir, et les lève.
 *
 * <p>Aucune règle n'est livrée : l'écran le dit. Le serveur refuse une paire déjà déclarée, ou qu'un rôle
 * réunit déjà; le refus s'affiche par l'intercepteur, et la saisie reste en place pour être corrigée.
 */
@Component({
  selector: 'ts-separation-des-taches',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus, DateRegionale],
  template: `
    <section class="ts-carte" aria-labelledby="titre-separation">
      <div class="ts-carte__entete"><h2 id="titre-separation">{{ t('ecran.separation-des-taches.separation-des-taches') }}</h2></div>
      <div class="ts-carte__corps">
        <p class="attenue">
          {{ t('ecran.separation-des-taches.deux-permissions-declarees-incompatibles') }}
        </p>
        <ul class="regles">
          @for (regle of regles(); track regle.id) {
            <li class="regle">
              <div class="regle__texte">
                <span class="ts-chiffres">{{ regle.premiere }}</span> {{ t('ecran.separation-des-taches.et') }}
                <span class="ts-chiffres">{{ regle.seconde }}</span> — {{ regle.motif }}
                <span class="signature">{{ t('ecran.separation-des-taches.declaree', { declareePar: regle.declareePar, declareeLe: (regle.declareeLe | date: 'medium') }) }}</span>
              </div>
              <button type="button" class="ts-bouton ts-bouton--compact" (click)="lever(regle)">
                {{ t('ecran.separation-des-taches.lever') }}<span class="ts-lecteur-ecran"> {{ t('ecran.separation-des-taches.l-incompatibilite', { premiere: regle.premiere, seconde: regle.seconde }) }}</span>
              </button>
            </li>
          } @empty {
            <li class="attenue">{{ t(chargement() ? 'ecran.separation-des-taches.chargement' : 'ecran.separation-des-taches.aucune-incompatibilite-declaree') }}</li>
          }
        </ul>

        <form class="formulaire" novalidate (submit)="$event.preventDefault(); declarer()">
          <h3 class="formulaire__titre">{{ t('ecran.separation-des-taches.declarer-une-incompatibilite') }}</h3>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="incompatibilite-une">{{ t('ecran.separation-des-taches.premiere-permission') }}</label>
            <select
              id="incompatibilite-une"
              class="ts-champ__controle"
              required
              (change)="une.set($any($event.target).value)"
            >
              <option value="" [selected]="une() === ''">{{ t('ecran.separation-des-taches.choisir-une-permission') }}</option>
              @for (permission of permissions(); track permission) {
                <option [value]="permission" [selected]="permission === une()">{{ permission }}</option>
              }
            </select>
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="incompatibilite-autre">{{ t('ecran.separation-des-taches.seconde-permission') }}</label>
            <select
              id="incompatibilite-autre"
              class="ts-champ__controle"
              required
              (change)="autre.set($any($event.target).value)"
            >
              <option value="" [selected]="autre() === ''">{{ t('ecran.separation-des-taches.choisir-une-permission') }}</option>
              @for (permission of permissions(); track permission) {
                <option [value]="permission" [selected]="permission === autre()">{{ permission }}</option>
              }
            </select>
          </div>
          <div class="ts-champ formulaire__large">
            <label class="ts-champ__intitule" for="incompatibilite-motif">{{ t('ecran.separation-des-taches.motif') }}</label>
            <textarea
              id="incompatibilite-motif"
              class="ts-champ__controle"
              rows="2"
              required
              [attr.maxlength]="motifMaximal"
              aria-describedby="incompatibilite-motif-aide"
              [value]="motif()"
              (input)="motif.set($any($event.target).value)"
            ></textarea>
            <p id="incompatibilite-motif-aide" class="attenue">
              {{ t('ecran.separation-des-taches.il-sera-cite-dans-chaque-refus-pour-dire-quoi', { motifMaximal }) }}
            </p>
          </div>
          @if (erreur()) {
            <p class="erreur formulaire__large" role="alert" [tsRefusDuServeur]="erreur()">{{ erreur() }}</p>
          }
          <div class="formulaire__large pied">
            <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.separation-des-taches.declarer-l-incompatibilite') }}</button>
          </div>
        </form>
      </div>
    </section>
  `,
  styles: `
    .regles {
      list-style: none;
      margin: 0 0 var(--ts-espace-3);
      padding: 0;
    }

    .regle {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-2);
      padding: var(--ts-espace-2) 0;
      border-bottom: 1px solid var(--ts-bordure);
    }

    .regle__texte {
      flex: 1 1 20rem;
      min-width: 0;
      overflow-wrap: anywhere;
    }

    .attenue,
    .signature {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .signature {
      display: block;
    }

    .formulaire {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(100%, 18rem), 1fr));
      gap: var(--ts-espace-3);
      align-items: start;
    }

    .formulaire__titre {
      grid-column: 1 / -1;
      margin: 0;
      font-size: var(--ts-taille-m, 1rem);
    }

    .formulaire__large {
      grid-column: 1 / -1;
    }

    .formulaire select,
    .formulaire textarea {
      width: 100%;
      max-width: 100%;
      min-height: 44px;
    }

    .pied {
      display: flex;
      justify-content: flex-end;
    }

    .erreur {
      margin: 0;
      color: var(--ts-critique);
      font-weight: var(--ts-graisse-moyenne);
      overflow-wrap: anywhere;
    }
  `,
})
export class SeparationDesTaches implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_SEPARATION_DES_TACHES);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  /** Les permissions composables, que l'écran des rôles a déjà lues. */
  readonly permissions = input<readonly string[]>([]);

  protected readonly motifMaximal = MOTIF_MAXIMAL;
  protected readonly regles = signal<readonly VueIncompatibilite[]>([]);
  protected readonly chargement = signal(true);
  protected readonly une = signal('');
  protected readonly autre = signal('');
  protected readonly motif = signal('');
  protected readonly erreur = signal('');

  ngOnInit(): void {
    void this.charger();
  }

  /** Les contrôles évidents se font ici, pour un message près du formulaire; le serveur décide du reste. */
  protected async declarer(): Promise<void> {
    const motif = this.motif().trim();
    if (!this.une() || !this.autre() || !motif) {
      this.erreur.set(this.t('ecran.separation-des-taches.choisissez-deux-permissions-et-donnez-un-motif'));
      return;
    }
    if (this.une() === this.autre()) {
      this.erreur.set(this.t('ecran.separation-des-taches.choisissez-deux-permissions-differentes'));
      return;
    }
    this.erreur.set('');
    const corps = { une: this.une(), autre: this.autre(), motif };
    if (await this.agir(() => firstValueFrom(this.http.post(urlApi(ADRESSE), corps)))) {
      this.une.set('');
      this.autre.set('');
      this.motif.set('');
      this.notifications.succes(
        this.t('ecran.separation-des-taches.incompatibilite-declaree'),
        this.t('ecran.separation-des-taches.et-ne-pourront-plus-appartenir-a-une-meme', { une: corps.une, autre: corps.autre }),
      );
    }
  }

  protected async lever(regle: VueIncompatibilite): Promise<void> {
    const adresse = urlApi(`${ADRESSE}/${encodeURIComponent(regle.id)}/levee`);
    if (await this.agir(() => firstValueFrom(this.http.post(adresse, {})))) {
      this.notifications.succes(
        this.t('ecran.separation-des-taches.incompatibilite-levee'),
        this.t('ecran.separation-des-taches.et-peuvent-de-nouveau-etre-reunies-la-levee', { premiere: regle.premiere, seconde: regle.seconde }),
      );
    }
  }

  /** Le refus du serveur (paire déjà déclarée, rôle qui la réunit) est affiché par l'intercepteur. */
  private async agir(action: () => Promise<unknown>): Promise<boolean> {
    try {
      await action();
      await this.charger();
      return true;
    } catch {
      return false;
    }
  }

  private async charger(): Promise<void> {
    try {
      this.regles.set(await firstValueFrom(this.http.get<VueIncompatibilite[]>(urlApi(ADRESSE))));
    } catch {
      this.regles.set([]);
    } finally {
      this.chargement.set(false);
    }
  }
}
