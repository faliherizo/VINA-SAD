import { DateRegionale } from '../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, ElementRef, computed, effect, inject, input, signal, untracked, viewChild } from '@angular/core';

import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

import { Notifications } from '../noyau/notifications';
import { Appel } from './appel';
import { AppelEntrant } from './appel-entrant';
import { Pagination } from './pagination';
import { ServiceCommunication, VueMessage } from './service-communication';
import { peutAccomplirAuDossier } from '../noyau/actes-de-soin';
import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { ModulesOfferts } from '../noyau/modules-offerts';
import { ServiceTempsReel } from './service-temps-reel';
import { VoiePersonnelle } from './voie-personnelle';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_ECHANGES } from './libelles-echanges';

/**
 * Rappels et messagerie d'un usager — sections 10.4 et 10.6 de l'avis (lots D et F).
 *
 * <p>Le même composant sert le dossier professionnel et l'espace de l'usager. L'accès n'est pas
 * décidé ici : le serveur applique le consentement, et un tiers sans titre reçoit un refus. Dupliquer
 * cette règle dans l'interface la ferait diverger de l'originale à la première évolution.
 *
 * <p>Les rappels ne sont pas stockés : ils sont calculés depuis les occurrences attendues. Changer la
 * fréquence d'un protocole change les rappels au même instant, sans calendrier parallèle à
 * resynchroniser.
 */
@Component({
  selector: 'ts-echanges',
  changeDetection: ChangeDetectionStrategy.OnPush,
  providers: [ServiceCommunication],
  imports: [Appel, AppelEntrant, Pagination, DateRegionale],
  template: `
    @if (avecRappels()) {
      <section class="ts-carte bloc" [attr.aria-label]="t('ecran.echanges.rappels-de-prise-de-mesure')">
        <header class="bloc__entete">
          <h2>{{ t('ecran.echanges.rappels') }}</h2>
          @if (service.rappelsEnRetard() > 0) {
            <span class="ts-badge ts-badge--vigilance">
              {{ t('ecran.echanges.en-retard', { rappelsEnRetard: service.rappelsEnRetard() }) }}
            </span>
          }
        </header>

        @if (service.rappels().length === 0) {
          <p class="vide">{{ t('ecran.echanges.aucune-mesure-attendue-dans-les-prochaines') }}</p>
        } @else {
          <ul class="rappels">
            @for (rappel of service.rappels(); track rappel.occurrence) {
              <li class="rappel" [class.rappel--retard]="rappel.enRetard">
                <span class="rappel__message">{{ rappel.message }}</span>
                <span class="rappel__echeance">
                  {{ t(rappel.enRetard ? 'ecran.echanges.attendue' : 'ecran.echanges.prevue') }}
                  {{ rappel.echeance | date: 'medium' }}
                </span>
              </li>
            }
          </ul>
        }
      </section>
    }

    <section class="ts-carte bloc" [attr.aria-label]="t('ecran.echanges.appel')">
      <header class="bloc__entete">
        <h2>{{ t('ecran.echanges.appel-audio-et-video') }}</h2>
      </header>
      <!-- Même règle que la messagerie : ne pas proposer d'appeler à qui le serveur refusera
           d'ouvrir un appel. -->
      <ts-appel
        [identifiantUsager]="identifiantUsager()"
        [parLEquipe]="avecRappels()"
        [peutAppeler]="peutAppeler()"
        (ecrire)="allerAlaRedaction()"
      />
      <ts-appel-entrant
        [identifiantUsager]="identifiantUsager()"
        [vueProfessionnelle]="vueProfessionnelle()"
      />
    </section>

    <!-- US-567 : la messagerie avec l'usager, que l'exploitation peut retirer; l'appel, lui, demeure. -->
    @if (messagerieOfferte() === true) {
    <section class="ts-carte bloc" [attr.aria-label]="t('ecran.echanges.messagerie')">
      <header class="bloc__entete">
        <h2>{{ t('ecran.echanges.messagerie') }}</h2>
        @if (service.nonLus() > 0) {
          <span class="ts-badge ts-badge--information">{{ t('ecran.echanges.non-lu', { nonLus: service.nonLus() }) }}</span>
        }
      </header>

      <p class="precision">
        {{ t('ecran.echanges.les-messages-restent-dans-la-plateforme-aucun') }}
      </p>

      @if (tempsReel.etat() === 'degrade') {
        <p class="precision precision--degrade" role="status">
          {{ t('ecran.echanges.la-liaison-instantanee-n-a-pas-pu-s-etablir') }}
        </p>
      } @else if (tempsReel.etat() === 'retire') {
        <!-- Sans rôle « status » : l'avis l'a déjà annoncé une fois, le répéter ici le ferait lire
             deux fois. Ce rappel reste à l'écran après que l'avis s'est effacé. -->
        <p class="precision precision--degrade">
          {{ t('ecran.echanges.les-mises-a-jour-en-direct-de-ce-dossier') }}
        </p>
      }

      @if (service.enChargement() && service.messages().length === 0) {
        <div class="ts-squelette squelette-fil"></div>
      } @else if (service.messages().length === 0) {
        <p class="vide">{{ t('ecran.echanges.aucun-message-pour-l-instant') }}</p>
      } @else {
        <ul class="fil">
          @for (message of service.messages(); track message.identifiant) {
            <li class="message" [attr.data-role]="message.roleAuteur">
              <div class="message__entete">
                <strong>{{ message.libelleRoleAuteur }}</strong>
                <span class="message__auteur">{{ message.nomAuteur ?? message.auteur }}</span>
                <span class="message__date">{{ message.envoyeA | date: 'short' }}</span>
              </div>
              <p class="message__contenu">{{ message.contenu }}</p>
              @if (service.deMonCote(message)) {
                <!-- Accusé de lecture (US-633) : « lu » dit que l'autre côté du fil a lu ce message. -->
                <p class="message__accuse">
                  {{ t(message.lu ? 'ecran.echanges.lu-par-l-autre-cote' : 'ecran.echanges.envoye-pas-encore-lu') }}
                </p>
              }
              @if (service.aLire(message)) {
                <button
                  type="button"
                  class="ts-bouton ts-bouton--discret"
                  (click)="marquerLu(message)"
                >
                  {{ t('ecran.echanges.marquer-comme-lu') }}
                  <span class="ts-lecteur-ecran">
                    {{ t('ecran.echanges.message', { envoyeA: (message.envoyeA | date: 'short') }) }}
                  </span>
                </button>
              }
            </li>
          }
        </ul>

        <ts-pagination [pagination]="service.pages" [objet]="t('ecran.echanges.messagerie')" />
      }

      @if (!peutEcrire()) {
        <!-- Offrir un bouton que le serveur refuserait apprend à ignorer les messages d'erreur :
             un pilote clinique peut lire un dossier, il n'écrit pas à l'usager. L'écran le dit
             plutôt que de laisser découvrir le refus après avoir rédigé. -->
        <p class="precision" role="note">
          {{ t('ecran.echanges.votre-habilitation-vous-permet-de-lire-ces') }}
        </p>
      } @else {
      <div class="redaction">
        <label class="ts-champ">
          <span class="ts-champ__intitule">{{ t('ecran.echanges.nouveau-message') }}</span>
          <textarea
            #redaction
            class="ts-champ__controle"
            rows="3"
            [attr.aria-describedby]="'aide-redaction-' + identifiantUsager()"
          ></textarea>
          <span [id]="'aide-redaction-' + identifiantUsager()" class="ts-champ__aide">
            {{ t('ecran.echanges.un-message-envoye-ne-peut-etre-ni-modifie-ni') }}
          </span>
        </label>
        <button
          type="button"
          class="ts-bouton ts-bouton--principal"
          [disabled]="service.enEnvoi()"
          (click)="envoyer(redaction)"
        >
          {{ t('ecran.echanges.envoyer-le-message') }}
        </button>
      </div>
      }
    </section>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
    }

    .ts-carte {
      padding: var(--ts-espace-4) var(--ts-espace-5);
    }

    .bloc {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
    }

    .bloc__entete {
      display: flex;
      align-items: center;
      gap: var(--ts-espace-3);
    }

    .bloc h2 {
      margin: 0;
      font-size: var(--ts-taille-m);
    }

    .precision,
    .vide {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .rappels,
    .fil {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .rappel {
      display: flex;
      flex-direction: column;
      gap: 2px;
      padding: var(--ts-espace-3);
      background: var(--ts-surface-attenuee);
      border-left: 3px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      font-size: var(--ts-taille-s);
    }

    .rappel--retard {
      border-left-color: var(--ts-vigilance);
      background: var(--ts-vigilance-fond);
    }

    .rappel__echeance {
      font-size: var(--ts-taille-xs);
      color: var(--ts-texte-discret);
    }

    .message {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      padding: var(--ts-espace-3);
      background: var(--ts-surface-attenuee);
      border-radius: var(--ts-rayon-m);
      font-size: var(--ts-taille-s);
    }

    /* L'auteur se distingue par un liseré, non par la couleur seule. */
    .message[data-role='INTERVENANT'] {
      border-left: 3px solid var(--ts-accent);
    }

    .message[data-role='USAGER'] {
      border-left: 3px solid var(--ts-succes);
    }

    .message[data-role='PROCHE_AIDANT'],
    .message[data-role='PERSONNEL_MILIEU_VIE'] {
      border-left: 3px solid var(--ts-information);
    }

    .message__entete {
      display: flex;
      flex-wrap: wrap;
      align-items: baseline;
      gap: var(--ts-espace-2);
    }

    .message__auteur,
    .message__date {
      font-size: var(--ts-taille-xs);
      color: var(--ts-texte-discret);
    }

    .message__date {
      margin-left: auto;
    }

    .message__contenu {
      margin: 0;
      white-space: pre-wrap;
    }

    .redaction {
      display: flex;
      flex-direction: column;
      align-items: stretch;
      gap: var(--ts-espace-3);
    }

    .redaction .ts-bouton {
      align-self: flex-end;
    }

    .precision--degrade {
      padding: var(--ts-espace-2) var(--ts-espace-3);
      border-left: 3px solid var(--ts-vigilance);
      background: var(--ts-vigilance-fond);
      color: var(--ts-vigilance);
    }

    .squelette-fil {
      height: 8rem;
    }

    .message__accuse {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }
  `,
})
export class Echanges {
  protected readonly t = libellesDeLEcran(LIBELLES_ECHANGES);
  protected readonly service = inject(ServiceCommunication);

  readonly identifiantUsager = input.required<string>();

  /**
   * Le dossier professionnel montre les rappels en cours — savoir ce que l'usager est en train de
   * recevoir évite de le relancer une seconde fois. L'espace de l'usager les masque : ses tâches du
   * jour disent déjà la même chose, et deux listes identiques se contredisent au premier décalage.
   */
  readonly avecRappels = input(true);

  /**
   * Vue d'un professionnel sur le dossier d'autrui, par opposition à l'espace de l'usager.
   *
   * <p>Déclaré à part de {@link avecRappels}, qui lui servait de tenant-lieu : deux significations
   * sur une même entrée finissent par diverger, et c'est ce qui a fait annoncer à un pilote
   * clinique un « appel de votre équipe de soins » sur le dossier de quelqu'un d'autre.
   */
  readonly vueProfessionnelle = input(false);

  private readonly dernierUsagerCharge = signal<string | null>(null);

  protected readonly tempsReel = inject(ServiceTempsReel);
  private readonly voie = inject(VoiePersonnelle);

  protected readonly contexte = inject(ContexteUtilisateur);
  private readonly modules = inject(ModulesOfferts);

  /**
   * Cette personne peut-elle écrire dans le fil ?
   *
   * <p>La règle reproduit celle qu'applique le serveur, et c'est lui qui décide : ce calcul
   * n'autorise rien, il évite seulement d'offrir une action que la requête suivante refuserait.
   * L'équipe écrit par la permission d'écrire au dossier (FONC-T01) — un pilote clinique, qui lit
   * sans soigner, ne la porte pas; l'usager et ses proches écrivent à leur propre titre.
   */
  protected readonly peutEcrire = computed(() =>
    peutAccomplirAuDossier(this.contexte, 'ecrireAuDossier'),
  );

  /** Ouvrir un appel est un acte de soin distinct de l'écriture : sa propre permission en décide. */
  protected readonly peutAppeler = computed(() =>
    peutAccomplirAuDossier(this.contexte, 'participerAUnAppel'),
  );

  private readonly zoneDeRedaction = viewChild<ElementRef<HTMLTextAreaElement>>('redaction');
  private readonly notifications = inject(Notifications);

  /**
   * US-567 : la messagerie avec l'usager et le proche est une fonctionnalité que l'exploitation peut retirer à
   * l'établissement (addenda no 1, réponse 35). Retirée, l'usager et le proche n'ont plus le bloc, et le fil n'est pas
   * demandé — l'API le refuserait; l'équipe garde le sien. {@code null} tant que l'offre n'est pas connue.
   */
  protected readonly messagerieOfferte = computed(() =>
    this.contexte.possedeUnDes('ROLE_TS_USAGER', 'ROLE_TS_PROCHE')
      ? this.modules.aMontrer('communication.messagerieUsager')
      : true,
  );

  constructor() {
    effect(() => {
      const usager = this.identifiantUsager();
      const offerte = this.messagerieOfferte();
      if (!usager || usager === this.dernierUsagerCharge() || offerte === null) {
        return;
      }
      this.dernierUsagerCharge.set(usager);
      if (offerte) {
        void this.service.ouvrir(usager);
      }
      this.tempsReel.ouvrir(usager);
    });

    // Un message affiché est un message lu : la lecture se consigne d'elle-même, et la pastille de l'en-tête
    // disparaît sans attendre. Seul qui répond au fil le marque lu — un pilote qui le parcourt ne l'efface
    // pas pour l'équipe.
    effect(() => {
      const aLire = this.service.messages().some((message) => this.service.aLire(message));
      if (aLire && this.peutEcrire()) {
        untracked(() => void this.service.marquerCommeLus());
      }
    });

    // Un message reçu en direct recharge le fil depuis le serveur plutôt que d'être inséré tel
    // quel : la vue affichée reste ainsi exactement celle que rendrait un rechargement de page,
    // et un message ne peut pas apparaître différemment selon la voie par laquelle il est arrivé.
    this.tempsReel.messages.pipe(takeUntilDestroyed()).subscribe(() => {
      const usager = this.identifiantUsager();
      if (usager && this.messagerieOfferte() === true) {
        void this.service.ouvrir(usager);
      }
    });

    // Une lecture de l'autre côté du fil, signalée à la personne (US-633) : l'accusé de lecture paraît sans recharger.
    this.voie.signaux.pipe(takeUntilDestroyed()).subscribe((signal) => {
      const usager = this.identifiantUsager();
      if (signal.nature === 'LECTURE' && signal.usager === usager && this.messagerieOfferte() === true) {
        void this.service.ouvrir(usager);
      }
    });

    // Un refus revient à son seul auteur, jamais sur le fil : c'est ce qui distingue un message
    // rejeté d'un message diffusé.
    this.tempsReel.refus.pipe(takeUntilDestroyed()).subscribe((refus) => {
      this.notifications.erreur(this.t('ecran.echanges.message-non-transmis'), refus.motif);
    });
  }

  /**
   * Conduit à la zone de rédaction depuis la liste des correspondants.
   *
   * <p>Le fil est celui du dossier : « écrire à quelqu'un » revient à écrire dans le fil que
   * l'équipe partage. Ouvrir un fil privé par correspondant soustrairait au reste de l'équipe une
   * information clinique, ce qui est l'inverse de ce qu'un dossier doit faire — et c'est pourquoi
   * l'écran le dit au lieu de le laisser deviner.
   */
  protected allerAlaRedaction(): void {
    const zone = this.zoneDeRedaction()?.nativeElement;
    if (!zone) {
      return;
    }
    zone.scrollIntoView({ behavior: 'smooth', block: 'center' });
    zone.focus();
  }

  protected async envoyer(redaction: HTMLTextAreaElement): Promise<void> {
    const envoye = await this.service.envoyer(redaction.value);
    if (envoye) {
      redaction.value = '';
    }
  }

  protected async marquerLu(message: VueMessage): Promise<void> {
    await this.service.marquerLu(message.identifiant);
  }
}
