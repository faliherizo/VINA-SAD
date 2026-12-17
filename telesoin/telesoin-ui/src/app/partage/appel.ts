import { ChangeDetectionStrategy, Component, ElementRef, effect, inject, input, output, signal, viewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

import { SelectionReferentiel, ValeurDeReferentiel } from './selection-referentiel';
import { ServiceAppels, VueAppel } from './service-appels';
import { ServiceTempsReel } from './service-temps-reel';
import { PhotoDeProfil } from './photo-de-profil';
import { ServiceProfil } from './service-profil';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_APPEL } from './libelles-appel';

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
      <section class="appel" [attr.aria-label]="t('ecran.appel.appel-en-cours')" role="region">
        <header class="appel__entete">
          <div>
            <strong>{{ appel.libelleNature }}</strong>
            <span class="appel__etat">{{ appel.libelleEtat }}</span>
          </div>
          <p class="appel__garantie">
            {{ t('ecran.appel.cet-appel-n-est-pas-enregistre-aucun-appel') }}
          </p>
        </header>

        <div #scene class="appel__scene" aria-live="polite">
          @if (service.pistesDistantes().length === 0) {
            <p class="appel__attente">
              {{ t(appel.etat === 'OUVERT' ? 'ecran.appel.en-attente-de-votre-correspondant' : 'ecran.appel.liaison-en-cours') }}
            </p>
          }
        </div>

        <div class="appel__commandes" role="group" [attr.aria-label]="t('ecran.appel.commandes-de-l-appel')">
          <button
            type="button"
            class="ts-bouton"
            [attr.aria-pressed]="!service.microphone()"
            (click)="service.basculerLeMicrophone()"
          >
            {{ t(service.microphone() ? 'ecran.appel.couper-le-micro' : 'ecran.appel.retablir-le-micro') }}
          </button>

          @if (appel.avecVideo) {
            <button
              type="button"
              class="ts-bouton"
              [attr.aria-pressed]="!service.camera()"
              (click)="service.basculerLaCamera()"
            >
              {{ t(service.camera() ? 'ecran.appel.couper-la-camera' : 'ecran.appel.retablir-la-camera') }}
            </button>
          }

          <button type="button" class="ts-bouton ts-bouton--danger" (click)="service.raccrocher()">
            {{ t('ecran.appel.raccrocher') }}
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
        [libelle]="t('ecran.appel.nature-de-l-appel')"
        [retenir]="parLEquipe() ? toutes : ouvertesALUsager"
        [(valeur)]="natureChoisie"
      />

      <!-- Qui est là, avant d'appeler. Composer un numéro qui sonne dans le vide décourage
           d'essayer une seconde fois — et le télésuivi perd le canal par lequel l'usager aurait
           signalé qu'il ne va pas bien. -->
      @if (service.correspondants().length > 0) {
        <ul class="correspondants" [attr.aria-label]="t('ecran.appel.personnes-joignables')">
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
                  {{ t(personne.enLigne ? 'ecran.appel.connecte' : 'ecran.appel.hors-ligne') }}
                </span>
              </span>

              <span class="correspondant__actions">
                <button
                  type="button"
                  class="ts-bouton ts-bouton--compact"
                  [disabled]="service.connexionEnCours() || !natureChoisie()"
                  (click)="appeler(true)"
                >
                  {{ t('ecran.appel.appeler') }}
                  <span class="ts-lecteur-ecran">{{ personne.nomAffichage }}</span>
                </button>
                <button
                  type="button"
                  class="ts-bouton ts-bouton--compact"
                  (click)="ecrire.emit(personne.identifiant)"
                >
                  {{ t('ecran.appel.ecrire') }}
                  <span class="ts-lecteur-ecran">{{ t('ecran.appel.a', { nomAffichage: personne.nomAffichage }) }}</span>
                </button>
              </span>
            </li>
          }
        </ul>
        <p class="correspondants__note">
          {{ t('ecran.appel.l-appel-reunit-les-personnes-presentes') }}
        </p>
      } @else {
        <p class="correspondants__vide">
          {{ t('ecran.appel.personne-n-est-encore-rattache-a-ce-dossier') }}
        </p>
      }

      <div class="lancement" role="group" [attr.aria-label]="t('ecran.appel.demarrer-un-appel')">
        <button
          type="button"
          class="ts-bouton"
          [disabled]="service.connexionEnCours() || !natureChoisie()"
          (click)="appeler(false)"
        >
          {{ t('ecran.appel.appel-audio') }}
        </button>
        <button
          type="button"
          class="ts-bouton ts-bouton--principal"
          [disabled]="service.connexionEnCours() || !natureChoisie()"
          (click)="appeler(true)"
        >
          {{ t('ecran.appel.appel-video') }}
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

    /* ::ng-deep : les vidéos sont créées par la bibliothèque du serveur média, sans l'attribut
       d'encapsulation du composant; sans lui, la règle ne les atteint pas et une vidéo à sa
       largeur native déborde d'un téléphone (378 px sur 360). La portée reste la scène. */
    .appel__scene ::ng-deep video {
      display: block;
      max-width: 100%;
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
  protected readonly t = libellesDeLEcran(LIBELLES_APPEL);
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
