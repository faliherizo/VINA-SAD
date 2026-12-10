import { ChangeDetectionStrategy, Component, ElementRef, OnDestroy, afterNextRender, input, output, signal,
  viewChild } from '@angular/core';

import { libellesDeLEcran } from '../../noyau/libelles';
import { Dialogue } from '../../partage/dialogue';
import { AvisVinaSign, IntegrationVinaSign, integrer } from '../../partage/integration-vinasign';
import { CleDeLaSignatureSurPlace, LIBELLES_SIGNATURE_SUR_PLACE } from './libelles-signature-sur-place';
import { SessionSurPlace } from './service-services-rendus';

type Etat = 'session' | 'signee' | 'refusee' | 'erreur' | 'adresse-refusee';

/**
 * La fenêtre de signature sur place (critère 7.6, ADR-0209) : la session de VinaSign où l'usager, ou son représentant
 * légal, signe sur l'appareil de l'intervenant, dans un dialogue modal. À l'avis « signé », la fenêtre rend
 * l'enveloppe à l'écran de confirmation, dont le serveur relit l'état chez VinaSign avant de rien consigner; un refus,
 * une erreur ou la fermeture abandonnent la signature, et rien n'est confirmé.
 */
@Component({
  selector: 'ts-fenetre-de-signature-sur-place',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Dialogue],
  template: `
    <ts-dialogue [titre]="t('ecran.signature-sur-place.titre')" [ouvert]="ouvert()" (ferme)="fermee()">
      <p class="consigne">{{ t('ecran.signature-sur-place.consigne', { signataire: signataire() }) }}</p>
      <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>
      @switch (etat()) {
        @case ('signee') {
          <p class="etat">{{ t('ecran.signature-sur-place.signee') }}</p>
        }
        @case ('refusee') {
          <p class="etat" role="alert">{{ t('ecran.signature-sur-place.refusee') }}</p>
        }
        @case ('erreur') {
          <p class="etat erreur" role="alert">{{ t('ecran.signature-sur-place.erreur') }}</p>
        }
        @case ('adresse-refusee') {
          <p class="etat erreur" role="alert">{{ t('ecran.signature-sur-place.adresse-refusee') }}</p>
        }
      }
      <div #conteneur class="conteneur" [class.masque]="etat() !== 'session'"></div>
    </ts-dialogue>
  `,
  styles: `
    .consigne,
    .etat {
      margin: 0;
      font-size: var(--ts-taille-l);
      line-height: 1.5;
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
      min-height: min(34rem, 60dvh);
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
    }
  `,
})
export class FenetreDeSignatureSurPlace implements OnDestroy {
  readonly session = input.required<SessionSurPlace>();
  /** Le nom de la personne qui signe, pour que l'intervenant sache à qui remettre l'appareil. */
  readonly signataire = input.required<string>();

  /** La personne a signé chez VinaSign : l'enveloppe que la confirmation nomme. */
  readonly signee = output<string>();
  /** La fenêtre est refermée sans signature : l'écran abandonne l'enveloppe. */
  readonly abandonnee = output<string>();

  protected readonly t = libellesDeLEcran(LIBELLES_SIGNATURE_SUR_PLACE);
  protected readonly ouvert = signal(true);
  protected readonly etat = signal<Etat>('session');
  protected readonly annonce = signal('');

  private readonly conteneur = viewChild.required<ElementRef<HTMLElement>>('conteneur');
  private integration: IntegrationVinaSign | null = null;
  private terminee = false;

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
        titre: this.t('ecran.signature-sur-place.iframe'), surAvis: (avis) => this.recevoir(avis),
      });
    } catch {
      // Seule refusée : une adresse hors de l'origine configurée (AdresseDeSessionRefusee).
      this.signaler('adresse-refusee', 'ecran.signature-sur-place.adresse-refusee');
    }
  }

  /** Un avis de VinaSign : seul « signé » mène à la confirmation, que le serveur vérifie chez VinaSign. */
  protected recevoir(avis: AvisVinaSign): void {
    if (avis === 'signed') {
      this.terminee = true;
      this.signaler('signee', 'ecran.signature-sur-place.signee');
      this.signee.emit(this.session().enveloppe);
      this.fermer();
    } else if (avis === 'declined') {
      this.signaler('refusee', 'ecran.signature-sur-place.refusee');
    } else if (avis === 'error') {
      this.signaler('erreur', 'ecran.signature-sur-place.erreur');
    } else if (avis === 'closed') {
      this.fermee();
    }
  }

  private signaler(etat: Etat, cle: CleDeLaSignatureSurPlace): void {
    this.etat.set(etat);
    this.annonce.set(this.t(cle));
  }

  private fermer(): void {
    this.ouvert.set(false);
    this.integration?.retirer();
    this.integration = null;
  }

  /** Fenêtre refermée (croix, Échap, fond, ou avis « fermé ») : sans signature, l'enveloppe est abandonnée. */
  protected fermee(): void {
    this.fermer();
    if (this.terminee) {
      return;
    }
    this.terminee = true;
    this.abandonnee.emit(this.session().enveloppe);
  }
}
