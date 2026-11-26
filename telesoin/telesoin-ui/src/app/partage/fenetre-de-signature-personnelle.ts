import { ChangeDetectionStrategy, Component, ElementRef, OnDestroy, afterNextRender, inject, input, output, signal,
  viewChild } from '@angular/core';

import { libellesDeLEcran } from '../noyau/libelles';
import { Dialogue } from './dialogue';
import { AvisVinaSign, IntegrationVinaSign, integrer } from './integration-vinasign';
import { LIBELLES_SIGNATURE_PERSONNELLE } from './libelles-signature-personnelle';
import { ServiceSignatures, VueDeLaSession, VueDuDocument } from './service-signatures';

type Etat = 'session' | 'conclusion' | 'refusee' | 'erreur' | 'adresse-refusee';

/**
 * La fenêtre de signature personnelle (critère 4.8, ADR-0126) : la session de VinaSign, intégrée dans un dialogue
 * modal. À l'avis « signé », l'acte est consigné par le serveur, qui relit l'état chez VinaSign; un refus, une erreur
 * ou la fermeture de la fenêtre abandonnent l'enveloppe, et rien n'est consigné.
 */
@Component({
  selector: 'ts-fenetre-de-signature-personnelle',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Dialogue],
  template: `
    <ts-dialogue [titre]="t('signature.personnelle.titre')" [ouvert]="ouvert()" (ferme)="fermee()">
      <p class="consigne">{{ t('signature.personnelle.consigne') }}</p>
      <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>
      @switch (etat()) {
        @case ('conclusion') {
          <p class="etat">{{ t('signature.personnelle.conclusion') }}</p>
        }
        @case ('refusee') {
          <p class="etat" role="alert">{{ t('signature.personnelle.refusee') }}</p>
        }
        @case ('erreur') {
          <p class="etat erreur" role="alert">{{ t('signature.personnelle.erreur') }}</p>
        }
        @case ('adresse-refusee') {
          <p class="etat erreur" role="alert">{{ t('signature.personnelle.adresse-refusee') }}</p>
        }
      }
      <div #conteneur class="conteneur" [class.masque]="etat() !== 'session'"></div>
    </ts-dialogue>
  `,
  styles: `
    .consigne,
    .etat {
      margin: 0;
      overflow-wrap: anywhere;
    }
    .erreur {
      color: var(--ts-critique);
      font-weight: var(--ts-graisse-moyenne);
    }
    .conteneur {
      min-width: 0;
    }
    .masque {
      display: none;
    }
    .conteneur ::ng-deep .ts-integration-vinasign {
      display: block;
      width: 100%;
      min-height: min(36rem, 70dvh);
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
    }
  `,
})
export class FenetreDeSignaturePersonnelle implements OnDestroy {
  readonly usager = input.required<string>();
  readonly type = input.required<string>();
  readonly document = input.required<string>();
  readonly session = input.required<VueDeLaSession>();

  /** L'acte est consigné : l'état du document à jour. */
  readonly conclue = output<VueDuDocument>();
  /** La fenêtre est refermée, sans acte consigné. */
  readonly abandonnee = output<void>();

  protected readonly t = libellesDeLEcran(LIBELLES_SIGNATURE_PERSONNELLE);
  protected readonly ouvert = signal(true);
  protected readonly etat = signal<Etat>('session');
  protected readonly annonce = signal('');

  private readonly service = inject(ServiceSignatures);
  private readonly conteneur = viewChild.required<ElementRef<HTMLElement>>('conteneur');
  private integration: IntegrationVinaSign | null = null;
  private consignee = false;

  constructor() {
    afterNextRender(() => this.integrer());
  }

  ngOnDestroy(): void {
    this.integration?.retirer();
  }

  private integrer(): void {
    const session = this.session();
    try {
      this.integration = integrer({
        adresse: session.adresse, origine: session.origine, conteneur: this.conteneur().nativeElement,
        titre: this.t('signature.personnelle.iframe'), surAvis: (avis) => void this.recevoir(avis),
      });
    } catch {
      // Seule refusée : une adresse hors de l'origine configurée (AdresseDeSessionRefusee).
      this.signaler('adresse-refusee', 'signature.personnelle.adresse-refusee');
    }
  }

  /** Un avis de VinaSign : seul « signé » mène à la consignation, que le serveur vérifie chez VinaSign. */
  protected async recevoir(avis: AvisVinaSign): Promise<void> {
    if (avis === 'signed') {
      await this.conclure();
    } else if (avis === 'declined') {
      this.signaler('refusee', 'signature.personnelle.refusee');
    } else if (avis === 'error') {
      this.signaler('erreur', 'signature.personnelle.erreur');
    } else if (avis === 'closed') {
      this.ouvert.set(false);
    }
  }

  private async conclure(): Promise<void> {
    this.signaler('conclusion', 'signature.personnelle.conclusion');
    try {
      const vue = await this.service.conclureSignaturePersonnelle(this.usager(), this.type(), this.document(),
        this.session().enveloppe);
      this.consignee = true;
      this.conclue.emit(vue);
      this.ouvert.set(false);
    } catch {
      this.signaler('erreur', 'signature.personnelle.erreur');
    }
  }

  private signaler(etat: Etat, cle: keyof typeof LIBELLES_SIGNATURE_PERSONNELLE): void {
    this.etat.set(etat);
    this.annonce.set(this.t(cle));
  }

  /** Fenêtre refermée (croix, Échap, fond, ou avis « fermé ») : sans acte consigné, l'enveloppe est abandonnée. */
  protected async fermee(): Promise<void> {
    this.ouvert.set(false);
    this.integration?.retirer();
    this.integration = null;
    if (this.consignee) {
      return;
    }
    try {
      await this.service.annulerSignaturePersonnelle(this.usager(), this.type(), this.document(),
        this.session().enveloppe);
    } catch {
      // Déjà refusée, expirée ou signée entre-temps : le panneau relit l'état et le dit.
    }
    this.abandonnee.emit();
  }
}
