import {
  ChangeDetectionStrategy,
  Component,
  DOCUMENT,
  ElementRef,
  HostListener,
  computed,
  effect,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { RouterLink } from '@angular/router';

import { EtatDeLaCoquille } from '../coquille/etat-de-la-coquille';
import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { NotificationsPoussees } from './notifications-poussees';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_ZONE_DES_NOTIFICATIONS } from './libelles-zone-des-notifications';
import { regionDuDocument } from '../noyau/formats-regionaux';

/** Au-delà, la pastille dit « 9+ » : un nombre à trois chiffres élargirait la barre sans rien apprendre de plus. */
const PASTILLE_MAXIMALE = 9;

/** Écart entre la cloche et son panneau, et marge gardée au bord de la fenêtre. */
const ECART = 8;

/** Fenêtre compacte (ADR-0195) : le panneau y prend toute la largeur, sous l'en-tête. */
const FENETRE_COMPACTE = '(max-width: 599.98px)';

/**
 * Cloche des notifications poussées (critères 6.5 et 6.7 du Devis; ADR-0095, ADR-0268) : le répartiteur y
 * voit qu'une intervention reste à planifier, l'intervenant que sa tournée a changé, sur l'écran où il se trouve.
 *
 * <p>La liste ne s'étale plus en haut de chaque page : elle attend derrière une cloche de l'en-tête, dont la
 * pastille dit combien de notifications restent à voir, et s'ouvre en panneau déroulant ancré sous elle. Ce
 * panneau recouvre la page à dessein, comme un menu; c'est pourquoi il se referme dès que le focus en sort —
 * sinon il masquerait le contrôle qui le reçoit (WCAG 2.4.11). La région polie demeure hors de la cloche :
 * une arrivée s'annonce sans déplacer le focus, panneau ouvert ou non.
 */
@Component({
  selector: 'ts-notifications-poussees',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  host: {
    '[class.avec-cloche]': 'service.offertes()',
    '(focusout)': 'aLaSortieDuFocus($event)',
  },
  styles: `
    :host {
      display: contents;
    }

    .cloche {
      position: relative;
      text-decoration: none;
    }

    .cloche[aria-expanded='true'] {
      color: var(--ts-accent);
      background: var(--ts-accent-doux);
    }

    /*
     * Rouge des avis, comme les réseaux qu'on connaît : le chiffre en texte inversé sur le ton critique, dont les
     * deux thèmes ont été calculés (≥ 4,5:1 pour le chiffre, ≥ 3:1 pour la pastille sur la barre).
     */
    .cloche__pastille {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      min-width: 1.5em;
      padding: 0 0.35em;
      border-radius: var(--ts-rayon-rond);
      background: var(--ts-critique);
      color: var(--ts-texte-inverse);
      font-family: var(--ts-police-chiffres);
      font-size: var(--ts-taille-xs);
      font-weight: var(--ts-graisse-forte);
    }

    /*
     * Couche flottante : fixée, et placée par le calcul sous la cloche. Absolue, elle aurait dépendu de l'en-tête,
     * qui n'est collé qu'à certaines largeurs (ADR-0146).
     */
    .panneau {
      position: fixed;
      z-index: 45;
      display: flex;
      flex-direction: column;
      width: min(24rem, calc(100vw - 16px));
      overflow-y: auto;
      overscroll-behavior: contain;
      color: var(--ts-texte);
      background: var(--ts-surface);
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-l);
      box-shadow: var(--ts-ombre-3);
    }

    .panneau[hidden] {
      display: none;
    }

    .panneau__titre {
      margin: 0;
      padding: var(--ts-espace-3) var(--ts-espace-4);
      font-size: var(--ts-taille-m);
      font-weight: var(--ts-graisse-forte);
      border-bottom: 1px solid var(--ts-bordure);
    }

    .panneau__titre:focus {
      outline-offset: -3px;
    }

    .panneau__vide {
      margin: 0;
      padding: var(--ts-espace-5) var(--ts-espace-4);
      color: var(--ts-texte-discret);
      text-align: center;
    }

    .panneau__liste {
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .notification {
      display: grid;
      gap: var(--ts-espace-1);
      padding: var(--ts-espace-3) var(--ts-espace-4);
      border-bottom: 1px solid var(--ts-bordure);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .notification:last-child {
      border-bottom: 0;
    }

    .notification__titre,
    .notification__corps {
      margin: 0;
    }

    .notification__heure {
      color: var(--ts-texte-discret);
      font-size: var(--ts-taille-xs);
    }

    .notification__actions {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2);
    }

    .notification__actions a {
      display: inline-flex;
      align-items: center;
      min-height: var(--ts-cible-min);
      font-weight: var(--ts-graisse-moyenne);
    }

    .notification__actions .ts-bouton {
      min-height: var(--ts-cible-min);
    }

    /* Même seuil que « FENETRE_COMPACTE ». */
    @media (max-width: 599.98px) {
      .cloche {
        min-width: var(--ts-cible-min);
        padding: 0;
        justify-content: center;
      }

      .cloche__pastille {
        position: absolute;
        top: 2px;
        right: 0;
      }

      .panneau {
        left: 0;
        width: auto;
        border-width: 1px 0;
        border-radius: 0;
      }
    }
  `,
  template: `
    <p class="ts-lecteur-ecran" role="status" aria-live="polite">{{ service.annonce() }}</p>
    @if (service.offertes()) {
      <button
        #cloche
        id="bouton-notifications"
        type="button"
        class="ts-bouton ts-bouton--discret cloche"
        aria-controls="panneau-des-notifications"
        [attr.aria-expanded]="ouvert()"
        [attr.aria-label]="libelleDeLaCloche()"
        (click)="basculer()"
      >
        <svg class="ts-icone-compacte" viewBox="0 0 24 24" aria-hidden="true" focusable="false"><path d="M6 16.5V11a6 6 0 0 1 12 0v5.5l1.5 2h-15z" stroke="currentColor" stroke-width="2" stroke-linejoin="round" fill="none"/><path d="M10 21h4" stroke="currentColor" stroke-width="2" stroke-linecap="round" fill="none"/></svg>
        <span class="ts-libelle-large">{{ t('ecran.zone-des-notifications.notifications') }}</span>
        @if (service.visibles().length > 0) {
          <span class="cloche__pastille" aria-hidden="true">{{ pastille() }}</span>
        }
      </button>
      <section
        id="panneau-des-notifications"
        class="panneau"
        aria-labelledby="titre-des-notifications"
        [hidden]="!ouvert()"
        [style.top.px]="position().haut"
        [style.right.px]="position().droite"
        [style.max-height]="'calc(100dvh - ' + (position().haut + ecart) + 'px - var(--ts-reserve-des-messages, 0px))'"
      >
        <h2 #titre id="titre-des-notifications" class="panneau__titre" tabindex="-1">
          {{ t('ecran.zone-des-notifications.notifications') }}
        </h2>
        @if (service.visibles().length === 0) {
          <p class="panneau__vide">{{ t('ecran.zone-des-notifications.aucune-notification') }}</p>
        } @else {
          <ul class="panneau__liste">
            @for (notification of service.visibles(); track notification.identifiant) {
              <li class="notification">
                <p class="notification__titre"><strong>{{ notification.titre }}</strong></p>
                <p class="notification__corps">{{ notification.corps }}</p>
                <time class="notification__heure" [attr.datetime]="notification.le">{{ heure(notification.le) }}</time>
                <span class="notification__actions">
                  <a
                    [routerLink]="notification.lien"
                    [attr.aria-label]="t('ecran.zone-des-notifications.ouvrir', { notification: notification.titre })"
                    (click)="etat.fermerTout()"
                  >{{ t('ecran.zone-des-notifications.ouvrir-2') }}</a>
                  <button
                    type="button"
                    class="ts-bouton"
                    [attr.aria-label]="t('ecran.zone-des-notifications.masquer', { notification: notification.titre })"
                    (click)="masquer(notification.identifiant)"
                  >
                    {{ t('ecran.zone-des-notifications.masquer-2') }}
                  </button>
                </span>
              </li>
            }
          </ul>
        }
      </section>
    }
  `,
})
export class ZoneDesNotifications {
  protected readonly t = libellesDeLEcran(LIBELLES_ZONE_DES_NOTIFICATIONS);
  protected readonly service = inject(NotificationsPoussees);
  protected readonly etat = inject(EtatDeLaCoquille);
  protected readonly ecart = ECART;
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly document = inject(DOCUMENT);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly cloche = viewChild<ElementRef<HTMLButtonElement>>('cloche');
  private readonly titre = viewChild<ElementRef<HTMLElement>>('titre');

  protected readonly ouvert = this.etat.notifications;
  protected readonly position = signal({ haut: 0, droite: ECART });

  protected readonly pastille = computed(() => {
    const nombre = this.service.visibles().length;
    return nombre > PASTILLE_MAXIMALE ? `${PASTILLE_MAXIMALE}+` : String(nombre);
  });

  /** Le compte est dit en toutes lettres : une pastille qu'on ne voit pas n'existe pas (WCAG 1.1.1, 2.5.3). */
  protected readonly libelleDeLaCloche = computed(() => {
    const nombre = this.service.visibles().length;
    if (nombre === 0) {
      return this.t('ecran.zone-des-notifications.cloche-aucune');
    }
    return nombre === 1
      ? this.t('ecran.zone-des-notifications.cloche-une')
      : this.t('ecran.zone-des-notifications.cloche-plusieurs', { nombre: String(nombre) });
  });

  private readonly suivi = effect(() => {
    this.contexte.utilisateur();
    void this.service.demarrer();
  });

  /** Ouvert, le panneau reçoit le focus sur son titre : on l'a ouvert pour le lire. */
  protected basculer(): void {
    this.etat.basculerLesNotifications();
    if (this.ouvert()) {
      this.placer();
      setTimeout(() => this.titre()?.nativeElement.focus());
    }
  }

  /** Le geste fait disparaître le bouton qui avait le focus : il revient au titre, non au haut de la page. */
  protected masquer(identifiant: string): void {
    this.service.masquer(identifiant);
    setTimeout(() => this.titre()?.nativeElement.focus());
  }

  /** Échap referme le panneau et rend le focus à la cloche (WCAG 2.1.2, 2.4.3). */
  @HostListener('document:keydown.escape')
  protected aLEchappement(): void {
    if (!this.ouvert()) {
      return;
    }
    this.etat.fermerTout();
    this.cloche()?.nativeElement.focus();
  }

  @HostListener('document:click', ['$event'])
  protected auClic(evenement: MouseEvent): void {
    if (this.ouvert() && !this.hote.nativeElement.contains(evenement.target as Node | null)) {
      this.etat.fermerTout();
    }
  }

  /** Le focus parti ailleurs, le panneau se referme : resté ouvert, il recouvrirait ce qui le reçoit. */
  protected aLaSortieDuFocus(evenement: FocusEvent): void {
    const destination = evenement.relatedTarget as Node | null;
    if (this.ouvert() && destination !== null && !this.hote.nativeElement.contains(destination)) {
      this.etat.fermerTout();
    }
  }

  /** L'en-tête ne colle pas à toutes les largeurs : le panneau suit la cloche quand la page défile. */
  @HostListener('window:resize')
  @HostListener('window:scroll')
  protected aLaFenetre(): void {
    if (this.ouvert()) {
      this.placer();
    }
  }

  /** Sous la cloche, aligné sur son bord droit; en fenêtre compacte, sous l'en-tête et de bord à bord. */
  private placer(): void {
    const cloche = this.cloche()?.nativeElement;
    if (cloche === undefined) {
      return;
    }
    const boite = cloche.getBoundingClientRect();
    if (this.document.defaultView?.matchMedia(FENETRE_COMPACTE).matches === true) {
      const entete = cloche.closest('header')?.getBoundingClientRect() ?? boite;
      this.position.set({ haut: Math.max(0, entete.bottom), droite: 0 });
      return;
    }
    const largeur = this.document.documentElement.clientWidth;
    this.position.set({ haut: Math.max(0, boite.bottom) + ECART, droite: Math.max(ECART, largeur - boite.right) });
  }

  /** « 24 novembre, 9 h 15 », à l'heure de l'établissement que rend le serveur. */
  protected heure(le: string): string {
    const [jour, horaire] = le.split('T');
    const [annee, mois, quantieme] = (jour ?? '').split('-').map(Number);
    const [heures, minutes] = (horaire ?? '').split(':');
    const region = regionDuDocument();
    const date = new Date(Date.UTC(annee || 1970, (mois || 1) - 1, quantieme || 1, Number(heures ?? 0), Number(minutes ?? 0)));
    const enLettres = new Intl.DateTimeFormat(region, { day: 'numeric', month: 'long', timeZone: 'UTC' }).format(date);
    // ADR-0121 : « 9 h 15 » en français, l'heure de la région servie ailleurs.
    return region === 'fr-CA'
      ? `${enLettres}, ${Number(heures ?? 0)} h ${minutes ?? '00'}`
      : `${enLettres}, ${new Intl.DateTimeFormat(region, { hour: 'numeric', minute: '2-digit', timeZone: 'UTC' }).format(date)}`;
  }
}
