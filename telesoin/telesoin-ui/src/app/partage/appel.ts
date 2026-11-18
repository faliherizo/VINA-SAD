import { ChangeDetectionStrategy, Component, ElementRef, effect, inject, input, output, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

import { SelectionReferentiel, ValeurDeReferentiel } from './selection-referentiel';
import { ServiceAppels, VueAppel } from './service-appels';
import { ServiceTempsReel } from './service-temps-reel';
import { PhotoDeProfil } from './photo-de-profil';
import { ServiceProfil } from './service-profil';

/**
 * Appel audio et vidéo, sur le dossier d'un usager (section 10.6 de l'avis).
 *
 * <p>Deux partis pris de conception :
 *
 * <ul>
 *   <li>l'écran <strong>dit qu'aucun appel n'est enregistré</strong>, en toutes lettres et avant
 *       que l'appel ne commence. La garantie est structurelle — le serveur média n'a pas de
 *       composant d'enregistrement, et le jeton n'accorde jamais l'autorisation — mais une garantie
 *       qu'on ne peut pas lire n'en est pas une pour la personne qui décroche ;</li>
 *   <li>les <strong>commandes restent visibles pendant tout l'appel</strong> : couper le micro et
 *       raccrocher ne doivent jamais demander de chercher. Sur une population âgée, un contrôle
 *       qui s'estompe est un contrôle perdu.</li>
 * </ul>
 */
@Component({
  selector: 'ts-appel',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [PhotoDeProfil, SelectionReferentiel],
  template: `
    @if (service.appel(); as appel) {
      <section class="appel" aria-label="Appel en cours" role="region">
        <header class="appel__entete">
          <div>
            <strong>{{ appel.libelleNature }}</strong>
            <span class="appel__etat">{{ appel.libelleEtat }}</span>
          </div>
          <p class="appel__garantie">
            Cet appel n'est pas enregistré. Aucun appel ne l'est, jamais.
          </p>
        </header>

        <div #scene class="appel__scene" aria-live="polite">
          @if (service.pistesDistantes().length === 0) {
            <p class="appel__attente">
              {{
                appel.etat === 'OUVERT'
                  ? 'En attente de votre correspondant…'
                  : 'Liaison en cours…'
              }}
            </p>
          }
        </div>

        <div class="appel__commandes" role="group" aria-label="Commandes de l'appel">
          <button
            type="button"
            class="ts-bouton"
            [attr.aria-pressed]="!service.microphone()"
            (click)="service.basculerLeMicrophone()"
          >
            {{ service.microphone() ? 'Couper le micro' : 'Rétablir le micro' }}
          </button>

          @if (appel.avecVideo) {
            <button
              type="button"
              class="ts-bouton"
              [attr.aria-pressed]="!service.camera()"
              (click)="service.basculerLaCamera()"
            >
              {{ service.camera() ? 'Couper la caméra' : 'Rétablir la caméra' }}
            </button>
          }

          <button type="button" class="ts-bouton ts-bouton--danger" (click)="service.raccrocher()">
            Raccrocher
          </button>
        </div>
      </section>
    } @else if (peutAppeler()) {
      <!-- La nature vient du référentiel de l'établissement (FONC-T03), placée avant les boutons
           d'appel pour être choisie avant eux. Hors de l'équipe, seules les natures ouvertes à
           l'usager sont offertes : le serveur refuserait les autres. -->
      <ts-selection-referentiel
        class="nature"
        type="nature-d-appel"
        libelle="Nature de l'appel"
        [retenir]="parLEquipe() ? toutes : ouvertesALUsager"
        [(valeur)]="natureChoisie"
      />

      <!-- Qui est là, avant d'appeler. Composer un numéro qui sonne dans le vide décourage
           d'essayer une seconde fois — et le télésuivi perd le canal par lequel l'usager aurait
           signalé qu'il ne va pas bien. -->
      @if (service.correspondants().length > 0) {
        <ul class="correspondants" aria-label="Personnes joignables">
          @for (personne of service.correspondants(); track personne.identifiant) {
            <li class="correspondant">
              <ts-photo-de-profil
                [identifiant]="personne.identifiant"
                [avecPhoto]="personne.avecPhoto"
                [nomAffichage]="personne.nomAffichage"
                classeImage="correspondant__photo"
                classeSubstitut="correspondant__photo correspondant__photo--vide"
              />

              <span class="correspondant__identite">
                <strong>{{ personne.nomAffichage }}</strong>
                <span class="correspondant__role">
                  {{ personne.libelleProfession }} · {{ personne.libelleRole }}
                </span>
                <span class="correspondant__presence">
                  <span
                    class="pastille"
                    [class.pastille--en-ligne]="personne.enLigne"
                    aria-hidden="true"
                  ></span>
                  {{ personne.enLigne ? 'connecté' : 'hors ligne' }}
                </span>
              </span>

              <span class="correspondant__actions">
                <button
                  type="button"
                  class="ts-bouton ts-bouton--compact"
                  [disabled]="service.connexionEnCours() || !natureChoisie()"
                  (click)="appeler(true)"
                >
                  Appeler
                  <span class="ts-lecteur-ecran">{{ personne.nomAffichage }}</span>
                </button>
                <button
                  type="button"
                  class="ts-bouton ts-bouton--compact"
                  (click)="ecrire.emit(personne.identifiant)"
                >
                  Écrire
                  <span class="ts-lecteur-ecran">à {{ personne.nomAffichage }}</span>
                </button>
              </span>
            </li>
          }
        </ul>
        <p class="correspondants__note">
          L'appel réunit les personnes présentes sur ce suivi, et les messages sont partagés avec
          l'équipe de soins : rien n'est échangé en privé à l'insu des autres.
        </p>
      } @else {
        <p class="correspondants__vide">
          Personne n'est encore rattaché à ce dossier pour un appel.
        </p>
      }

      <div class="lancement" role="group" aria-label="Démarrer un appel">
        <button
          type="button"
          class="ts-bouton"
          [disabled]="service.connexionEnCours() || !natureChoisie()"
          (click)="appeler(false)"
        >
          Appel audio
        </button>
        <button
          type="button"
          class="ts-bouton ts-bouton--principal"
          [disabled]="service.connexionEnCours() || !natureChoisie()"
          (click)="appeler(true)"
        >
          Appel vidéo
        </button>
      </div>
    }
  `,
  styles: `
    :host {
      display: block;
      min-width: 0;
    }

    .correspondants {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      margin: 0 0 var(--ts-espace-3);
      padding: 0;
      list-style: none;
    }

    .correspondant {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-3);
      min-width: 0;
    }

    .correspondant__photo {
      flex: none;
      width: 40px;
      height: 40px;
      border-radius: 50%;
      object-fit: cover;
      background: var(--ts-surface-attenuee);
      border: 1px solid var(--ts-bordure);
    }

    .correspondant__photo--vide {
      display: grid;
      place-items: center;
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
      color: var(--ts-texte-attenue);
    }

    .correspondant__presence {
      display: flex;
      align-items: center;
      gap: var(--ts-espace-2);
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .correspondant__actions {
      display: flex;
      gap: var(--ts-espace-2);
      margin-left: auto;
    }

    /* Cibles confortables : cette liste est le point d'entrée de l'appel, y compris pour une
       personne âgée qui vise mal. */
    .correspondant__actions .ts-bouton {
      min-height: 44px;
    }

    .correspondants__note {
      margin: 0 0 var(--ts-espace-3);
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .correspondant__identite {
      display: flex;
      flex-direction: column;
      min-width: 0;
    }

    .correspondant__role {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    /* La pastille double le mot « connecté », elle ne le remplace pas : la couleur seule ne porte
       jamais une information (WCAG 1.4.1), et un daltonien lirait deux points identiques. */
    .pastille {
      flex: none;
      width: 10px;
      height: 10px;
      border-radius: 50%;
      background: var(--ts-bordure-forte);
    }

    .pastille--en-ligne {
      background: var(--ts-succes, #1c7a3f);
    }

    .correspondants__vide {
      margin: 0 0 var(--ts-espace-3);
      color: var(--ts-texte-attenue);
    }

    .nature {
      margin: 0 0 var(--ts-espace-3);
      max-width: 24rem;
    }

    .lancement {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
    }

    .appel {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-4);
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
    }

    .appel__entete {
      display: flex;
      flex-wrap: wrap;
      align-items: baseline;
      justify-content: space-between;
      gap: var(--ts-espace-3);
    }

    .appel__etat {
      margin-left: var(--ts-espace-2);
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .appel__garantie {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    /* Les flux distants sont insérés ici par le service : ils viennent du serveur média, non du
       gabarit. La grille s'adapte au nombre de participants sans hauteur fixe, qui recadrerait
       les visages sur un téléphone. */
    .appel__scene {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(14rem, 100%), 1fr));
      gap: var(--ts-espace-2);
      min-height: 8rem;
      align-items: center;
    }

    .appel__scene video {
      width: 100%;
      border-radius: var(--ts-rayon-m);
      background: #000;
    }

    .appel__attente {
      margin: 0;
      color: var(--ts-texte-attenue);
    }

    .appel__commandes {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
    }

    /* Cibles confortables : sur une population âgée, un contrôle trop petit est un contrôle
       manqué au moment où l'on veut couper son micro. */
    .appel__commandes .ts-bouton,
    .lancement .ts-bouton {
      min-height: 44px;
    }
  `,
})
export class Appel {
  /** Usager dont on ouvre le dossier — c'est à lui que l'appel se rattache. */
  readonly identifiantUsager = input.required<string>();

  /**
   * Vrai quand l'appelant est de l'équipe de soins : toutes les natures lui sont offertes. Faux dans
   * l'espace de l'usager ou d'un proche, qui ne peuvent ouvrir qu'une nature non réservée à l'équipe.
   */
  readonly parLEquipe = input(true);

  /** Identifiant de la nature choisie dans le référentiel « nature-d-appel ». */
  protected readonly natureChoisie = signal<string | null>(null);

  protected readonly toutes = (): boolean => true;

  /** Lu sur l'attribut, jamais sur le code (ADR-0004) : une nature sans l'attribut reste réservée. */
  protected readonly ouvertesALUsager = (valeur: ValeurDeReferentiel): boolean =>
    valeur.attributs?.['reserveeALEquipe'] === 'false';

  /**
   * Demande d'écrire à quelqu'un.
   *
   * <p>Le composant n'ouvre pas de fil privé : le fil est celui du dossier, partagé avec l'équipe
   * de soins. Un échange privé entre l'usager et une seule infirmière soustrairait au reste de
   * l'équipe une information clinique — c'est l'inverse de ce qu'un dossier doit faire. Le bouton
   * conduit donc à la messagerie du suivi, et le composant parent s'en charge.
   */
  readonly ecrire = output<string>();

  /** Faux pour un lecteur du dossier qui n'a pas à ouvrir d'appel. */
  readonly peutAppeler = input(true);

  protected readonly service = inject(ServiceAppels);

  private readonly scene = viewChild<ElementRef<HTMLElement>>('scene');

  /** Cadence de rafraîchissement de la présence : assez pour rester vrai, assez peu pour ne rien coûter. */
  private static readonly RAFRAICHISSEMENT_MS = 30_000;

  constructor() {
    // L'état de l'appel suit les annonces du serveur : entrée du correspondant, fin, abandon.
    this.tempsReel.appels.pipe(takeUntilDestroyed()).subscribe((evenement) => {
      this.service.actualiser(evenement as VueAppel);
    });

    // La présence se périme en secondes : elle est relue à l'ouverture, puis régulièrement tant
    // que le bloc reste affiché. L'intervalle est détruit avec le composant — sans quoi une
    // navigation laisserait une requête toutes les trente secondes, indéfiniment.
    effect((surDestruction) => {
      const usager = this.identifiantUsager();
      if (!usager) {
        return;
      }
      void this.service.chargerLesCorrespondants(usager);
      const minuterie = setInterval(
        () => void this.service.chargerLesCorrespondants(usager),
        Appel.RAFRAICHISSEMENT_MS,
      );
      surDestruction(() => clearInterval(minuterie));
    });

    // Les éléments média sont créés par la bibliothèque du serveur média, hors du gabarit : ils
    // sont donc rattachés à la scène ici, à mesure que les participants publient leurs pistes.
    effect(() => {
      const conteneur = this.scene()?.nativeElement;
      const pistes = this.service.pistesDistantes();
      if (!conteneur) {
        return;
      }
      pistes.forEach((piste) => {
        if (!conteneur.contains(piste.element)) {
          piste.element.setAttribute('autoplay', 'true');
          piste.element.setAttribute('playsinline', 'true');
          if (!piste.estVideo) {
            // Une piste audio n'a rien à montrer : la rendre visible produirait un rectangle noir
            // que l'utilisateur prendrait pour une caméra en panne.
            piste.element.style.display = 'none';
          }
          conteneur.appendChild(piste.element);
        }
      });
    });
  }

  protected readonly profils = inject(ServiceProfil);

  private readonly tempsReel = inject(ServiceTempsReel);

  /** Initiales, à défaut de photo : deux lettres valent mieux qu'un carré vide. */
  protected initiales(nom: string): string {
    return nom
      .split(/[\s.@-]+/)
      .filter((morceau) => morceau.length > 0)
      .slice(0, 2)
      .map((morceau) => morceau[0]?.toUpperCase() ?? '')
      .join('');
  }

  protected async appeler(avecVideo: boolean): Promise<void> {
    const nature = this.natureChoisie();
    if (!nature) {
      return;
    }
    await this.service.ouvrir(this.identifiantUsager(), nature, avecVideo);
  }
}
