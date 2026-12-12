import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

import { peutAccomplirAuDossier } from '../noyau/actes-de-soin';
import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { ServiceAppels, VueAppel } from './service-appels';
import { ServiceTempsReel } from './service-temps-reel';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_APPEL_ENTRANT } from './libelles-appel-entrant';

/**
 * Appel entrant : ce qui fait « sonner » l'écran du correspondant.
 *
 * <p>Sans ce composant, la moitié de la fonction manquait : on pouvait passer un appel, mais
 * personne ne pouvait le recevoir. Le correspondant devait deviner qu'on l'appelait, puis
 * rafraîchir son écran — autant téléphoner.
 *
 * <p>Trois précautions le gouvernent :
 *
 * <ul>
 *   <li>l'appel <strong>n'est pas décroché tout seul</strong>. Une caméra qui s'allume sans geste
 *       de l'usager est une caméra dans son salon : le consentement à recevoir un appel se donne
 *       appel par appel, pas une fois pour toutes ;</li>
 *   <li>la bannière <strong>ne s'affiche pas à celui qui appelle</strong>, qui est déjà dans la
 *       salle ;</li>
 *   <li>elle <strong>disparaît quand l'appel se clôt</strong>, y compris à distance : une invitation
 *       qui subsiste après que l'appelant a raccroché conduit à rejoindre une salle vide.</li>
 * </ul>
 */
@Component({
  selector: 'ts-appel-entrant',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (appelEntrant(); as appel) {
      <aside class="sonnerie" role="alertdialog" aria-labelledby="titre-appel-entrant">
        <div>
          <strong id="titre-appel-entrant">{{ titre(appel) }}</strong>
          <span class="sonnerie__precision">
            {{ t('ecran.appel-entrant.cet-appel-ne-sera-pas-enregistre', { libelleNature: appel.libelleNature }) }}
          </span>
        </div>

        <div class="sonnerie__actions">
          <button type="button" class="ts-bouton" (click)="ignorer()">
            {{ t(peutRejoindre() ? 'ecran.appel-entrant.pas-maintenant' : 'ecran.appel-entrant.masquer') }}
          </button>
          @if (peutRejoindre()) {
            <button type="button" class="ts-bouton ts-bouton--principal" (click)="repondre(appel)">
              {{ t(vueProfessionnelle() ? 'ecran.appel-entrant.rejoindre' : 'ecran.appel-entrant.repondre') }}
            </button>
          }
        </div>
      </aside>
    }
  `,
  styles: `
    :host {
      display: contents;
    }

    /* Fixée en bas de l'écran : un appel entrant ne doit pas dépendre de la position de
       défilement, et le bas de l'écran est là où le pouce se trouve sur un téléphone. */
    .sonnerie {
      position: fixed;
      inset-inline: var(--ts-espace-4);
      bottom: var(--ts-espace-4);
      z-index: 20;
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-4);
      max-width: 40rem;
      margin-inline: auto;
      padding: var(--ts-espace-4) var(--ts-espace-5);
      background: var(--ts-surface);
      border: 1px solid var(--ts-accent);
      border-radius: var(--ts-rayon-m);
      box-shadow: 0 10px 30px rgb(0 0 0 / 18%);
    }

    .sonnerie__precision {
      display: block;
      margin-top: 2px;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .sonnerie__actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
    }

    /* Cibles confortables : on répond à un appel dans l'urgence, souvent d'une seule main. */
    .sonnerie__actions .ts-bouton {
      min-height: 44px;
    }
  `,
})
export class AppelEntrant {
  protected readonly t = libellesDeLEcran(LIBELLES_APPEL_ENTRANT);
  /** Usager dont on écoute le fil d'appels. */
  readonly identifiantUsager = input.required<string>();

  /**
   * L'écran est-il celui d'un professionnel consultant le dossier d'autrui ?
   *
   * <p>Change ce qui est dit, et ce qui est offert. « Appel de votre équipe de soins », affiché à
   * une intervenante ou à un pilote clinique en train de lire un dossier, désignait la mauvaise
   * personne : ce n'est pas eux qu'on appelle, c'est l'usager dont ils lisent la fiche.
   */
  readonly vueProfessionnelle = input(false);

  private readonly tempsReel = inject(ServiceTempsReel);
  private readonly appels = inject(ServiceAppels);
  private readonly contexte = inject(ContexteUtilisateur);

  /** Cadence du filet de rattrapage : bien plus court que le délai de réponse d'un appel. */
  private static readonly RATTRAPAGE_MS = 15_000;

  private readonly entrant = signal<VueAppel | null>(null);
  private readonly ignores = signal<ReadonlySet<string>>(new Set());

  protected readonly appelEntrant = this.entrant.asReadonly();

  /**
   * Cette personne peut-elle entrer dans l'appel ?
   *
   * <p>La règle reproduit celle que le serveur applique : rejoindre est un acte de soin, décidé par
   * la permission de participer aux appels (FONC-T01), et un appel vidéo entre dans le domicile. Un pilote clinique voit qu'un appel est en cours au
   * dossier — c'est une information de suivi — sans se voir proposer d'y entrer.
   */
  protected readonly peutRejoindre = computed(() =>
    peutAccomplirAuDossier(this.contexte, 'participerAUnAppel'),
  );

  protected titre(appel: VueAppel): string {
    const media = this.t(appel.avecVideo ? 'ecran.appel-entrant.appel-video' : 'ecran.appel-entrant.appel-audio');
    if (!this.vueProfessionnelle()) {
      return this.t('ecran.appel-entrant.de-votre-equipe-de-soins', { media });
    }
    return this.peutRejoindre()
      ? this.t('ecran.appel-entrant.en-cours-sur-ce-dossier', { media })
      : this.t('ecran.appel-entrant.en-cours-sur-ce-dossier-vous-n-y-participez', { media });
  }

  constructor() {
    // La bannière n'ouvre pas la voie temps réel : la messagerie, dans laquelle elle vit, l'a déjà
    // ouverte pour le même usager. Deux composants qui l'ouvrent chacun de leur côté se ferment
    // l'un l'autre — chaque ouverture commence par une fermeture — et la connexion se rétablit sans
    // fin. C'est ce qui faisait planter l'onglet.
    this.tempsReel.appels.pipe(takeUntilDestroyed()).subscribe((evenement) => {
      this.traiter(evenement as VueAppel);
    });

    /*
     * Rattrapage des appels déjà en train de sonner.
     *
     * La diffusion temps réel ne rattrape que ce qui se produit *pendant qu'on écoute*, et il
     * s'écoule une seconde ou deux entre l'ouverture de l'écran et l'abonnement effectif. Un appel
     * ouvert dans cet intervalle n'arrivait nulle part : le téléphone ne sonnait pas, sans que rien
     * ne le signale.
     *
     * Trois moments, donc : à l'ouverture, dès que la voie est établie, puis régulièrement. Le
     * dernier est le filet — il coûte une requête toutes les quinze secondes et garantit qu'un
     * appel finit toujours par se voir, même si la voie temps réel est coupée.
     */
    effect((surDestruction) => {
      const usager = this.identifiantUsager();
      const voieOuverte = this.tempsReel.etat() === 'ouvert';
      if (!usager) {
        return;
      }

      void this.rattraperLesAppelsEnCours(usager);
      if (!voieOuverte) {
        return;
      }

      const minuterie = setInterval(
        () => void this.rattraperLesAppelsEnCours(usager),
        AppelEntrant.RATTRAPAGE_MS,
      );
      surDestruction(() => clearInterval(minuterie));
    });
  }

  /**
   * Rattrape un appel déjà en train de sonner.
   *
   * <p>Seul le <strong>plus récent</strong> est proposé. Le serveur rend la liste du plus récent au
   * plus ancien, et les rattraper tous ferait retenir le dernier traité — c'est-à-dire le plus
   * vieux. L'usager répondait alors à un appel périmé pendant que le véritable sonnait.
   */
  private async rattraperLesAppelsEnCours(usager: string): Promise<void> {
    const ouverts = await this.appels.appelsOuverts(usager);
    const plusRecent = [...ouverts].sort((un, autre) =>
      autre.ouvertA.localeCompare(un.ouvertA),
    )[0];
    if (plusRecent) {
      this.traiter(plusRecent);
    }
  }

  protected async repondre(appel: VueAppel): Promise<void> {
    this.entrant.set(null);
    await this.appels.rejoindre(appel.identifiant);
  }

  /**
   * Écarte l'invitation, sans annuler l'appel.
   *
   * <p>L'appel continue de sonner côté appelant, qui le constatera manqué : c'est ce qu'il doit
   * savoir. Une invitation écartée qui annulerait l'appel priverait l'équipe de l'information la
   * plus utile — que l'usager n'a pas répondu.
   */
  protected ignorer(): void {
    const appel = this.entrant();
    if (appel) {
      this.ignores.update((deja) => new Set([...deja, appel.identifiant]));
    }
    this.entrant.set(null);
  }

  private traiter(appel: VueAppel): void {
    if (!appel?.identifiant) {
      return;
    }

    // L'appel se clôt : l'invitation disparaît, y compris si c'est l'appelant qui a raccroché.
    const clos = ['TERMINE', 'MANQUE', 'ANNULE', 'REFUSE'].includes(appel.etat);
    if (clos) {
      if (this.entrant()?.identifiant === appel.identifiant) {
        this.entrant.set(null);
      }
      return;
    }

    const moi = this.contexte.utilisateur()?.identifiant;
    const jeSuisDejaDedans = moi !== undefined && appel.participants.includes(moi);
    if (jeSuisDejaDedans || this.ignores().has(appel.identifiant)) {
      return;
    }

    const courant = this.entrant();
    if (courant && courant.identifiant !== appel.identifiant
            && courant.ouvertA.localeCompare(appel.ouvertA) > 0) {
      // Un appel plus récent est déjà proposé : le remplacer par un plus ancien ferait rejoindre
      // une salle que l'appelant a quittée.
      return;
    }
    this.entrant.set(appel);
  }
}
