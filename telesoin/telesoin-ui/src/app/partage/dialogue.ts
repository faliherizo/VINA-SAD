import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  effect,
  input,
  output,
  viewChild,
} from '@angular/core';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_DIALOGUE } from './libelles-dialogue';

/**
 * Dialogue modal, bâti sur l'élément natif.
 *
 * <p>Écrit sur {@code <dialog>} plutôt que sur une couche flottante maison, et c'est tout l'intérêt :
 * le navigateur fournit lui-même ce qu'une réimplantation oublie presque toujours — le focus
 * enfermé dans la boîte, {@code Échap} qui referme, le reste de la page rendu inerte, et le focus
 * rendu au bouton qui a ouvert. Ces quatre comportements manquaient aux treize panneaux dépliants
 * qu'il remplace, et <strong>aucun outil ne les signalait</strong> : un vérificateur d'accessibilité
 * constate ce qui est présent, jamais ce qui aurait dû l'être.
 *
 * <p><strong>Réservé aux écrans professionnels.</strong> L'espace de l'usagère garde ses panneaux en
 * place, délibérément : pour une personne âgée peu à l'aise avec le numérique, une boîte qui
 * recouvre l'écran se lit comme une panne, et la refermer suppose de repérer une croix. Le motif
 * juste dépend de qui regarde, non de la cohérence des composants.
 *
 * <p>Ce qu'il remplace n'était pas seulement inélégant : un panneau qui se déplie <em>pousse la
 * liste vers le bas</em>. Sur un tableau de trente alertes, l'intervenante perd sa place, et le
 * formulaire peut s'ouvrir hors de l'écran. Deux panneaux voisins ont même dû être rendus
 * mutuellement exclusifs à la main, faute de place — le dialogue rend cette exclusion structurelle.
 */
@Component({
  selector: 'ts-dialogue',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <dialog
      #boite
      class="ts-dialogue"
      [attr.aria-label]="titre()"
      (close)="auMomentDeFermer()"
      (click)="auClicSurLeFond($event)"
    >
      <!--
        Le cadre intérieur n'est pas décoratif : sans lui, un clic sur le fond et un clic sur le
        contenu ont la même cible, et refermer au clic extérieur deviendrait impossible à
        distinguer d'un clic dans le formulaire.
      -->
      <div class="ts-dialogue__cadre">
        <header class="ts-dialogue__entete">
          <h2 class="ts-dialogue__titre">{{ titre() }}</h2>
          <!--
            « Fermer », et non « Fermer <titre> ».

            Reprendre le titre dans le nom du bouton paraissait plus descriptif ; cela crée en
            réalité deux commandes dont le nom accessible contient la même phrase — ici « Fermer
            l'alerte » et « Fermer », dans une boîte intitulée « Fermer l'alerte ». Une personne
            qui parcourt les boutons au lecteur d'écran les entend comme deux variantes de la même
            action. Le dialogue portant déjà son titre, le contexte est donné sans être répété.
          -->
          <button
            type="button"
            class="ts-dialogue__fermeture"
            [attr.aria-label]="t('ecran.dialogue.fermer')"
            (click)="fermer()"
          >
            <span aria-hidden="true">✕</span>
          </button>
        </header>

        <div class="ts-dialogue__corps">
          <ng-content />
        </div>
      </div>
    </dialog>
  `,
  styles: `
    .ts-dialogue {
      /*
       * « fixed » est déclaré plutôt que laissé au navigateur, pour une raison qui n'est pas
       * visuelle : le vérificateur de chevauchement s'en sert pour reconnaître une couche qui
       * recouvre la page à dessein. Le laisser implicite ferait dépendre une porte de qualité
       * d'une feuille de style d'agent utilisateur.
       */
      position: fixed;
      inset: 0;
      margin: auto;
      width: min(34rem, calc(100vw - 2 * var(--ts-espace-4)));
      max-height: calc(100dvh - 2 * var(--ts-espace-4));
      padding: 0;
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-l);
      background: var(--ts-surface);
      color: var(--ts-texte);
      box-shadow: var(--ts-ombre-2);
      overflow: hidden;
    }

    .ts-dialogue::backdrop {
      background: rgb(0 0 0 / 55%);
    }

    .ts-dialogue__cadre {
      display: flex;
      flex-direction: column;
      /*
       * La hauteur du dialogue, moins ses deux traits de 1 px : à hauteur égale, le cadre dépassait de
       * 2 px une boîte qui masque ce qui déborde, et le bas du dernier contrôle était rogné (relevé
       * sous l'espacement de texte de 1.4.12, ADR-0146).
       */
      max-height: calc(100dvh - 2 * var(--ts-espace-4) - 2px);
    }

    .ts-dialogue__entete {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-4);
      border-bottom: 1px solid var(--ts-bordure);
    }

    .ts-dialogue__titre {
      margin: 0;
      font-size: var(--ts-taille-l);
      /* Le titre peut être long ; sans cela il pousse la croix de fermeture hors de la boîte. */
      min-width: 0;
    }

    .ts-dialogue__fermeture {
      display: grid;
      place-items: center;
      flex: none;
      /* 44 px : la croix de fermeture est la seule issue à la souris, elle ne se rate pas. */
      width: 2.75rem;
      height: 2.75rem;
      border: 1px solid transparent;
      border-radius: var(--ts-rayon-m);
      background: none;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-l);
      cursor: pointer;
    }

    .ts-dialogue__fermeture:hover {
      border-color: var(--ts-bordure);
      color: var(--ts-texte);
    }

    .ts-dialogue__corps {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      /* Un formulaire long défile dans la boîte, jamais la page derrière. */
      overflow-y: auto;
      padding: var(--ts-espace-4);
    }
  `,
})
export class Dialogue {
  protected readonly t = libellesDeLEcran(LIBELLES_DIALOGUE, { annonce: false });
  readonly titre = input.required<string>();
  readonly ouvert = input.required<boolean>();

  /**
   * Émis pour toute fermeture, quelle qu'en soit la cause.
   *
   * <p>Branché sur l'événement natif {@code close}, non sur le bouton : {@code Échap}, le clic sur
   * le fond et la croix passent alors par le même chemin. Les brancher séparément laisserait
   * fatalement l'un des trois oublier de prévenir l'écran, et c'est toujours {@code Échap}.
   */
  readonly ferme = output<void>();

  private readonly boite = viewChild.required<ElementRef<HTMLDialogElement>>('boite');

  /**
   * Ce qui avait le focus avant l'ouverture.
   *
   * <p>Le navigateur rend déjà le focus de lui-même en refermant un {@code <dialog>}, et l'on
   * pourrait s'en contenter. Deux situations le défont : une fenêtre qui n'a pas le focus au moment
   * de la fermeture — le focus retombe alors sur le corps du document — et un bouton d'ouverture
   * reconstruit entre-temps par le rendu d'une liste, cas courant sur une file qui se rafraîchit.
   *
   * <p>Le second cas est le plus sournois : il ne se produit qu'au moment où la liste bouge, donc
   * rarement, donc jamais sous les yeux de qui pourrait le corriger.
   */
  private ouvrant: HTMLElement | null = null;

  constructor() {
    effect(() => {
      const element = this.boite().nativeElement;
      if (this.ouvert()) {
        if (!element.open) {
          this.ouvrant = document.activeElement as HTMLElement | null;
          element.showModal();
        }
      } else if (element.open) {
        element.close();
      }
    });
  }

  /**
   * Rend le focus à ce qui l'avait, si cela existe encore.
   *
   * <p>La condition n'est pas défensive : le bouton d'ouverture peut avoir disparu — l'alerte a été
   * traitée, l'appareil attribué. Redonner le focus à un élément détaché ne ferait rien, et la
   * personne au clavier repartirait du haut du document sans savoir pourquoi.
   */
  protected auMomentDeFermer(): void {
    this.ferme.emit();
    if (this.ouvrant?.isConnected) {
      this.ouvrant.focus();
    }
    this.ouvrant = null;
  }

  protected fermer(): void {
    this.boite().nativeElement.close();
  }

  /**
   * Referme au clic hors du cadre.
   *
   * <p>La cible du clic est la boîte elle-même lorsqu'on frappe le fond : le contenu, lui, est dans
   * le cadre intérieur. C'est le seul moyen de distinguer les deux, l'arrière-plan d'un
   * {@code <dialog>} n'étant pas un élément que l'on puisse écouter.
   */
  protected auClicSurLeFond(evenement: MouseEvent): void {
    if (evenement.target === this.boite().nativeElement) {
      this.fermer();
    }
  }
}
