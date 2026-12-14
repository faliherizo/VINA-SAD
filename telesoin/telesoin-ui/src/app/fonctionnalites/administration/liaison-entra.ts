import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  effect,
  inject,
  input,
  signal,
  untracked,
  viewChild,
} from '@angular/core';

import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_LIAISON_ENTRA } from './libelles-liaison-entra';
import { ServiceLiaisonsEntra, VueLiaisonDuCompte } from './service-liaisons-entra';

/** La forme d'un identifiant d'objet Entra ID : un GUID (8-4-4-4-12). Le serveur la vérifie aussi. */
const GUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/**
 * Liaison Entra ID préparée pour un compte de l'établissement (critères 18.1, 18.12; ADR-0261).
 *
 * <p>Une personne qui travaille dans deux établissements du même locataire a un compte dans chacun; son UPN n'en
 * désigne qu'un. L'administration dit ici quelle identité Entra ID ouvrira l'autre : son identifiant d'objet, lu au
 * centre d'administration Microsoft Entra. Le formulaire ne s'offre que s'il y a quelque chose à préparer : ni
 * fournisseur absent, ni compte déjà lié, ni liaison déjà en attente.
 */
@Component({
  selector: 'ts-liaison-entra',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus, DateRegionale],
  template: `
    <p class="attenue">{{ t('ecran.liaison-entra.explication') }}</p>
    @if (etat(); as courant) {
      @if (!courant.emetteur) {
        <p class="ts-avis ts-avis--avertissement" role="status">{{ t('ecran.liaison-entra.sans-fournisseur') }}</p>
      } @else if (courant.liee) {
        <p class="ts-avis ts-avis--information" role="status">
          {{ t('ecran.liaison-entra.deja-liee', { le: (courant.lieeLe | date: 'medium') }) }}
        </p>
      } @else if (courant.preparee; as preparee) {
        <section class="attente" aria-labelledby="liaison-en-attente">
          <h3 id="liaison-en-attente" class="sous-titre">{{ t('ecran.liaison-entra.en-attente') }}</h3>
          <dl class="details">
            @if (preparee.objet) {
              <dt>{{ t('ecran.liaison-entra.objet-attendu') }}</dt>
              <dd class="ts-chiffres identifiant">{{ preparee.objet }}</dd>
            }
            @if (preparee.sujet) {
              <dt>{{ t('ecran.liaison-entra.sujet-attendu') }}</dt>
              <dd class="ts-chiffres identifiant">{{ preparee.sujet }}</dd>
            }
            <dt>{{ t('ecran.liaison-entra.preparee-par') }}</dt>
            <dd>{{ t('ecran.liaison-entra.par-le', { par: preparee.prepareePar, le: (preparee.prepareeLe | date: 'medium') }) }}</dd>
            <dt>{{ t('ecran.liaison-entra.expire-le') }}</dt>
            <dd>{{ preparee.expireLe | date: 'medium' }}</dd>
          </dl>
          <button type="button" class="ts-bouton ts-bouton--danger" (click)="revoquer()">
            {{ t('ecran.liaison-entra.revoquer') }}
          </button>
        </section>
      } @else {
        <form class="formulaire" novalidate (submit)="$event.preventDefault(); preparer()">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="liaison-objet">{{ t('ecran.liaison-entra.objet') }}</label>
            <input
              #champ
              id="liaison-objet"
              class="ts-champ__controle ts-chiffres"
              required
              maxlength="64"
              spellcheck="false"
              autocomplete="off"
              [attr.aria-invalid]="erreur() ? 'true' : null"
              [attr.aria-describedby]="erreur() ? 'liaison-objet-erreur liaison-objet-aide' : 'liaison-objet-aide'"
              [value]="objet()"
              (input)="objet.set($any($event.target).value)"
            />
            <p id="liaison-objet-aide" class="attenue">{{ t('ecran.liaison-entra.objet-aide') }}</p>
          </div>
          <!-- La zone d'alerte existe avant le message : un lecteur d'écran n'annonce que ce qui change en elle. -->
          <div role="alert" class="zone-erreur">
            @if (erreur()) {
              <p id="liaison-objet-erreur" class="erreur" [tsRefusDuServeur]="erreur()">{{ erreur() }}</p>
            }
          </div>
          <p class="attenue">{{ t('ecran.liaison-entra.validite') }}</p>
          <div class="pied">
            <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="envoi()">
              {{ t('ecran.liaison-entra.preparer') }}
            </button>
          </div>
        </form>
      }
    } @else {
      <p class="attenue" role="status">{{ t(illisible() ? 'ecran.liaison-entra.illisible' : 'ecran.liaison-entra.chargement') }}</p>
    }
  `,
  styles: `
    :host {
      display: block;
      min-width: 0;
    }

    .attenue {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .sous-titre {
      margin: var(--ts-espace-3) 0 var(--ts-espace-2);
      font-size: var(--ts-taille-m, 1rem);
    }

    .details {
      display: grid;
      grid-template-columns: minmax(0, max-content) minmax(0, 1fr);
      gap: var(--ts-espace-1) var(--ts-espace-3);
      margin: 0 0 var(--ts-espace-3);
    }

    .details dt {
      font-weight: var(--ts-graisse-moyenne);
    }

    .details dd {
      margin: 0;
      min-width: 0;
    }

    .identifiant {
      overflow-wrap: anywhere;
    }

    .formulaire {
      display: grid;
      gap: var(--ts-espace-3);
    }

    .formulaire input {
      width: 100%;
      max-width: 100%;
      min-height: 44px;
    }

    .zone-erreur:empty {
      display: none;
    }

    .erreur {
      margin: 0;
      color: var(--ts-critique);
      font-weight: var(--ts-graisse-moyenne);
      overflow-wrap: anywhere;
    }

    .pied {
      display: flex;
      justify-content: flex-end;
    }

    @media (max-width: 30rem) {
      .details {
        grid-template-columns: minmax(0, 1fr);
      }
    }
  `,
})
export class LiaisonEntra {
  protected readonly t = libellesDeLEcran(LIBELLES_LIAISON_ENTRA);
  private readonly service = inject(ServiceLiaisonsEntra);
  private readonly champ = viewChild<ElementRef<HTMLInputElement>>('champ');

  /** Le compte de l'établissement visé. */
  readonly compte = input.required<string>();

  protected readonly etat = signal<VueLiaisonDuCompte | null>(null);
  protected readonly illisible = signal(false);
  protected readonly objet = signal('');
  protected readonly erreur = signal('');
  protected readonly envoi = signal(false);

  constructor() {
    effect(() => {
      const compte = this.compte();
      untracked(() => void this.lire(compte));
    });
  }

  protected async preparer(): Promise<void> {
    const objet = this.objet().trim();
    if (!GUID.test(objet)) {
      this.signaler(this.t('ecran.liaison-entra.objet-invalide'));
      return;
    }
    this.envoi.set(true);
    const issue = await this.service.preparer(this.compte(), objet);
    this.envoi.set(false);
    if (!issue.reussi) {
      this.signaler(issue.refus);
      return;
    }
    this.objet.set('');
    this.erreur.set('');
    await this.lire(this.compte());
  }

  protected async revoquer(): Promise<void> {
    if (await this.service.revoquer(this.compte())) {
      await this.lire(this.compte());
    }
  }

  /** Le message dit quoi corriger; le focus revient au champ à corriger. */
  private signaler(message: string): void {
    this.erreur.set(message);
    this.champ()?.nativeElement.focus();
  }

  private async lire(compte: string): Promise<void> {
    this.etat.set(null);
    this.illisible.set(false);
    const lu = await this.service.consulter(compte);
    this.etat.set(lu);
    this.illisible.set(lu === null);
  }
}
