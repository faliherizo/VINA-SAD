import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  computed,
  effect,
  inject,
  input,
  output,
  signal,
} from '@angular/core';

import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { codeQrDe } from '../mon-compte/code-qr';
import { LIBELLES_REMISE_DE_L_INVITATION } from './libelles-remise-de-l-invitation';
import { InvitationRemise } from './service-portail-de-l-usager';

/** La classe que porte le document pendant l'impression de la lettre : seule la lettre s'imprime (styles/base.css). */
export const CLASSE_D_IMPRESSION = 'ts-impression-du-code';

/**
 * L'invitation tout juste émise, telle que le personnel la remet (US-642, US-644, ADR-0244) : ce qui est parti à
 * distance se dit sans se montrer; ce qui reste à remettre se montre <strong>une seule fois</strong> — le code, le
 * code QR du lien que l'usager lit avec son téléphone, la lettre à imprimer. Rien n'est rangé ailleurs qu'en mémoire
 * de ce composant, et tout quitte le document quand la personne dit avoir remis l'invitation, ou quitte l'écran.
 */
@Component({
  selector: 'ts-remise-de-l-invitation',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale],
  styles: `
    :host {
      display: grid;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-4);
      margin: var(--ts-espace-3) 0;
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
      min-width: 0;
      overflow-wrap: anywhere;
    }

    h3,
    p {
      margin: 0;
    }

    h3 {
      font-size: var(--ts-taille-m);
    }

    .aide,
    .meta {
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .parties {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(100%, 14rem), 1fr));
      gap: var(--ts-espace-3) var(--ts-espace-5);
      margin: 0;
    }

    .parties div {
      min-width: 0;
    }

    .parties dt {
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .parties dd {
      margin: 0;
    }

    .code {
      font-family: var(--ts-police-chiffres);
      font-size: 1.75rem;
      font-weight: 700;
      letter-spacing: 0.2em;
      color: var(--ts-texte);
    }

    .lien {
      font-family: var(--ts-police-chiffres);
      font-size: var(--ts-taille-s);
      word-break: break-all;
    }

    .qr {
      display: block;
      width: 220px;
      max-width: 100%;
      height: auto;
      background: #fff;
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-s, 4px);
    }

    .envoye {
      padding: var(--ts-espace-2) var(--ts-espace-3);
      border-left: 4px solid var(--ts-succes, var(--ts-bordure-forte));
      background: var(--ts-surface);
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .ts-bouton {
      min-height: 44px;
    }

    .a-imprimer {
      display: none;
    }

    .a-imprimer ol {
      padding-left: 1.5rem;
    }
  `,
  template: `
    <h3 id="titre-code" tabindex="-1">{{ t('ecran.remise-de-l-invitation.titre', { qui: qui() }) }}</h3>
    @if (lienEnvoye()) {
      <p class="envoye" data-envoye="lien">{{ envoiDuLien() }}</p>
    }
    @if (remise().remise.code === 'TEXTO') {
      <p class="envoye" data-envoye="code">{{ t('ecran.remise-de-l-invitation.code-envoye-par-texto') }}</p>
    }
    @if (remise().codeDeRemise || lienMontre()) {
      <p class="aide">{{ consigne() }}</p>
      <dl class="parties">
        @if (remise().codeDeRemise; as code) {
          <div>
            <dt>{{ t('ecran.remise-de-l-invitation.code') }}</dt>
            <dd><p class="code" data-code>{{ enGroupes(code) }}</p></dd>
          </div>
        }
        @if (lienMontre(); as lien) {
          <div>
            <dt>{{ t('ecran.remise-de-l-invitation.lien') }}</dt>
            <dd>
              @if (imageDuQr(); as image) {
                <img class="qr" data-qr [src]="image" width="220" height="220"
                     [alt]="t('ecran.remise-de-l-invitation.alternative-qr')" />
              }
              <p class="lien">{{ lien }}</p>
            </dd>
          </div>
        }
      </dl>
    }
    <p class="meta">{{ t('ecran.remise-de-l-invitation.echeance', { le: (remise().invitation.echeance | date: 'medium') }) }}</p>
    <div class="actions">
      @if (remise().codeDeRemise) {
        <button type="button" class="ts-bouton" (click)="copier()">{{ t('ecran.remise-de-l-invitation.copier') }}</button>
        <button type="button" class="ts-bouton" (click)="imprimer()">{{ t('ecran.remise-de-l-invitation.imprimer') }}</button>
      }
      <button type="button" class="ts-bouton ts-bouton--principal" (click)="retiree.emit()">
        {{ remise().codeDeRemise || lienMontre() ? t('ecran.remise-de-l-invitation.remise-faite')
          : t('ecran.remise-de-l-invitation.fermer') }}
      </button>
    </div>
    @if (remise().codeDeRemise; as code) {
      <div class="a-imprimer ts-a-imprimer" data-lettre>
        <h1>{{ t('ecran.remise-de-l-invitation.lettre-titre') }}</h1>
        <p>{{ t('ecran.remise-de-l-invitation.lettre-introduction') }}</p>
        <ol>
          <li>{{ lienMontre() ? t('ecran.remise-de-l-invitation.lettre-etape-lien') : envoiDuLienALUsager() }}</li>
          <li>{{ t('ecran.remise-de-l-invitation.lettre-etape-code') }}</li>
          <li>{{ t('ecran.remise-de-l-invitation.lettre-etape-mot-de-passe') }}</li>
        </ol>
        @if (lienMontre(); as lien) {
          <p>{{ t('ecran.remise-de-l-invitation.lien') }} : {{ lien }}</p>
          @if (imageDuQr(); as image) {
            <img [src]="image" width="180" height="180" [alt]="t('ecran.remise-de-l-invitation.alternative-qr')" />
          }
        }
        <p>{{ t('ecran.remise-de-l-invitation.code') }} : <strong>{{ enGroupes(code) }}</strong></p>
        <p>{{ t('ecran.remise-de-l-invitation.echeance', { le: (remise().invitation.echeance | date: 'medium') }) }}</p>
        <p>{{ t('ecran.remise-de-l-invitation.lettre-prudence') }}</p>
      </div>
    }
  `,
})
export class RemiseDeLInvitation {
  protected readonly t = libellesDeLEcran(LIBELLES_REMISE_DE_L_INVITATION);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);

  /** L'invitation remise, et ses secrets montrés une fois. */
  readonly remise = input.required<InvitationRemise>();
  /** À qui elle s'adresse, en mots. */
  readonly qui = input.required<string>();
  /** La personne dit avoir remis l'invitation : le parent retire ce composant du document. */
  readonly retiree = output<void>();
  /** Le code a été copié, ou ne l'a pas été : le parent l'annonce dans sa région polie. */
  readonly annonce = output<string>();

  protected readonly imageDuQr = signal<string | null>(null);
  protected readonly lienEnvoye = computed(() => this.remise().lienDActivation === null);
  /** Le lien complet sur l'origine de ce navigateur, celle que l'usager joindra; nul s'il est parti à distance. */
  protected readonly lienMontre = computed(() => {
    const lien = this.remise().lienDActivation;
    if (lien === null) return null;
    return lien.startsWith('/') ? `${globalThis.location.origin}${lien}` : lien;
  });

  constructor() {
    effect(() => {
      const lien = this.lienMontre();
      void this.dessiner(lien);
    });
    // Quitter l'écran efface l'image : le jeton ne survit pas au composant qui l'a montré.
    inject(DestroyRef).onDestroy(() => this.imageDuQr.set(null));
  }

  /** Huit caractères se lisent mieux en deux groupes de quatre, au téléphone comme sur une lettre. */
  protected enGroupes(code: string): string {
    return code.length === 8 ? `${code.slice(0, 4)} ${code.slice(4)}` : code;
  }

  protected envoiDuLien(): string {
    return this.remise().remise.lien === 'TEXTO'
      ? this.t('ecran.remise-de-l-invitation.lien-envoye-par-texto')
      : this.t('ecran.remise-de-l-invitation.lien-envoye-par-courriel');
  }

  protected envoiDuLienALUsager(): string {
    return this.remise().remise.lien === 'TEXTO'
      ? this.t('ecran.remise-de-l-invitation.lettre-etape-lien-texto')
      : this.t('ecran.remise-de-l-invitation.lettre-etape-lien-courriel');
  }

  protected consigne(): string {
    if (this.remise().remise.code === 'LETTRE') return this.t('ecran.remise-de-l-invitation.consigne-lettre');
    return this.lienMontre()
      ? this.t('ecran.remise-de-l-invitation.consigne-en-personne')
      : this.t('ecran.remise-de-l-invitation.consigne-code-seul');
  }

  protected async copier(): Promise<void> {
    try {
      await navigator.clipboard.writeText(this.remise().codeDeRemise ?? '');
      this.annonce.emit(this.t('ecran.remise-de-l-invitation.code-copie'));
    } catch {
      this.annonce.emit(this.t('ecran.remise-de-l-invitation.copie-impossible'));
    }
  }

  /** Seule la lettre s'imprime : le document porte la classe d'impression le temps de l'impression. */
  protected imprimer(): void {
    const corps = this.hote.nativeElement.ownerDocument.body;
    corps.classList.add(CLASSE_D_IMPRESSION);
    try {
      globalThis.print();
    } finally {
      corps.classList.remove(CLASSE_D_IMPRESSION);
    }
  }

  /** Le code QR se dessine dans ce navigateur : aucun service extérieur ne voit le jeton. */
  private async dessiner(lien: string | null): Promise<void> {
    this.imageDuQr.set(lien === null ? null : await codeQrDe(lien));
  }
}
