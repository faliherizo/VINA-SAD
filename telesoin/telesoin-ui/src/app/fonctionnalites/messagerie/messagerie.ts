import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Echanges } from '../../partage/echanges';
import { Conversation, ServiceMessagerie } from './service-messagerie';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_MESSAGERIE } from './libelles-messagerie';

/**
 * Messagerie et appels — un lieu à part.
 *
 * <p>Les échanges vivaient jusqu'ici <em>dans</em> le dossier de télésuivi et dans l'espace de
 * l'usager. Deux conséquences, l'une gênante et l'autre grave :
 *
 * <ul>
 *   <li>on ne lisait un fil qu'en ouvrant le dossier de la personne concernée — une intervenante qui
 *       n'ouvrait pas ce dossier ce jour-là ne voyait rien, et l'usager concluait qu'on ne lui
 *       répondait pas ;</li>
 *   <li>rien ne disait, depuis n'importe quel écran, qu'un message attendait.</li>
 * </ul>
 *
 * <p>Cet écran répond aux deux : la liste des fils à gauche, celui qu'on lit à droite. Le compte de
 * non-lus, lui, vit dans l'en-tête et suit la personne partout.
 *
 * <p>L'appel vidéo est ici parce qu'il appartient au même geste : on écrit, et si l'écrit ne suffit
 * pas, on appelle. Le séparer aurait obligé à retourner au dossier pour composer.
 */
@Component({
  selector: 'ts-messagerie',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Echanges, DateRegionale],
  styles: `
    .disposition {
      display: grid;
      /* « min » borne la colonne : sur téléphone elle prend toute la largeur au lieu de déborder. */
      grid-template-columns: minmax(min(20rem, 100%), 22rem) minmax(0, 1fr);
      gap: var(--ts-espace-5);
      align-items: start;
    }

    @media (max-width: 60rem) {
      .disposition {
        grid-template-columns: minmax(0, 1fr);
      }
    }

    .fils {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      /* 8 px entre deux fils (ADR-0146) : à 4 px, leurs cadres se lisaient comme une seule boîte. */
      gap: var(--ts-espace-2);
    }

    .fil {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      gap: 2px;
      width: 100%;
      min-height: 44px;
      padding: var(--ts-espace-2) var(--ts-espace-4);
      /* Le cadre est la limite du bouton : 3:1 au moins (1.4.11, ADR-0146). */
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      font: inherit;
      text-align: left;
      color: var(--ts-texte);
      cursor: pointer;
      min-width: 0;
    }

    .fil:hover {
      border-color: var(--ts-accent-contour);
      background: var(--ts-surface-survol);
    }

    .fil[aria-current='true'] {
      border-color: var(--ts-accent);
      background: var(--ts-accent-doux);
    }

    .fil__tete {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-1);
      align-items: baseline;
      justify-content: space-between;
      width: 100%;
    }

    .fil__nom {
      font-weight: var(--ts-graisse-forte);
      overflow-wrap: anywhere;
    }

    .fil__date {
      color: var(--ts-texte-discret);
      font-size: var(--ts-taille-xs);
      font-family: var(--ts-police-chiffres);
    }

    .fil__apercu {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    /* Le compte est écrit, non seulement coloré : une pastille muette ne dit pas combien. */
    .fil__pastille {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      min-width: 1.6em;
      padding: 0 0.4em;
      border-radius: var(--ts-rayon-rond);
      background: var(--ts-accent);
      color: var(--ts-texte-inverse);
      font-family: var(--ts-police-chiffres);
      font-size: var(--ts-taille-xs);
      font-weight: var(--ts-graisse-forte);
    }

    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
    }

    /* Le jeton, non une valeur en dur : l'écart avec le reste de la page doit suivre l'échelle
       d'espacement quand elle bouge, sans quoi cet écran se décale seul. */
    .entete {
      margin-bottom: var(--ts-espace-5);
    }
  `,
  template: `
    <header class="ts-entete-page entete">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.messagerie.messagerie-et-appels') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.messagerie.vos-echanges-avec-les-personnes-suivies') }}
        </p>
      </div>
      <!-- Pleine hauteur : l'usager et ses proches lisent aussi cette page (44 px, interface grand public). -->
      <div class="ts-entete-page__actions">
        <button type="button" class="ts-bouton" (click)="rafraichir()">
          {{ t('ecran.messagerie.actualiser') }}
        </button>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <div class="disposition">
      <section class="ts-carte" aria-labelledby="titre-fils">
        <div class="ts-carte__entete">
          <h2 id="titre-fils">{{ t('ecran.messagerie.conversations') }}</h2>
          @if (service.messagesNonLus() > 0) {
            <span class="ts-etiquette">{{ t('ecran.messagerie.non-lu', { messagesNonLus: service.messagesNonLus() }) }}</span>
          }
        </div>

        <div class="ts-carte__corps">
          @if (service.conversations().length === 0) {
            <p class="vide">
              {{ t('ecran.messagerie.aucune-conversation-pour-l-instant-un-fil') }}
            </p>
          } @else {
            <ul class="fils">
              @for (fil of service.conversations(); track fil.usager) {
                <li>
                  <button
                    type="button"
                    class="fil"
                    [attr.aria-current]="fil.usager === choisi()"
                    (click)="ouvrir(fil)"
                  >
                    <span class="fil__tete">
                      <span class="fil__nom">{{ fil.nomAffichage }}</span>
                      @if (fil.messagesNonLus > 0) {
                        <span class="fil__pastille" aria-hidden="true">{{ fil.messagesNonLus }}</span>
                        <span class="ts-lecteur-ecran">
                          {{ t('ecran.messagerie.message-s-non-lu', { messagesNonLus: fil.messagesNonLus }) }}
                        </span>
                      }
                    </span>
                    @if (fil.apercu) {
                      <span class="fil__apercu">{{ fil.apercu }}</span>
                    }
                    <span class="fil__date">
                      {{ fil.dernierMessageA | date: 'short' }}
                      @if (fil.dernierAuteur) {
                        · {{ fil.nomDernierAuteur ?? fil.dernierAuteur }}
                      }
                    </span>
                  </button>
                </li>
              }
            </ul>
          }
        </div>
      </section>

      <div>
        @if (choisi(); as usager) {
          <!--
            « ts-echanges » porte déjà le bloc d'appel, l'appel entrant et le fil : en ajouter un
            second à côté produisait deux fois les mêmes commandes sur le même écran, dont l'une
            échappait à la règle qui réserve la composition à l'équipe.
          -->
          <ts-echanges
            [identifiantUsager]="usager"
            [avecRappels]="estProfessionnel()"
            [vueProfessionnelle]="estProfessionnel()"
          />
        } @else {
          <div class="ts-carte ts-etat-vide">
            <strong>{{ t('ecran.messagerie.choisissez-une-conversation') }}</strong>
            <span>
              {{ t('ecran.messagerie.le-fil-s-ouvre-a-droite-vous-pourrez-y-ecrire') }}
            </span>
          </div>
        }
      </div>
    </div>
  `,
})
export class Messagerie {
  protected readonly t = libellesDeLEcran(LIBELLES_MESSAGERIE);
  /**
   * Délai avant de relever le compte à nouveau, après l'ouverture d'un fil.
   *
   * <p>Le fil consigne la lecture de ses messages au fur et à mesure qu'il les affiche : relever
   * immédiatement compterait des messages que le serveur n'a pas encore marqués lus.
   */
  private static readonly DELAI_APRES_OUVERTURE_MS = 2_000;

  protected readonly service = inject(ServiceMessagerie);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly choisi = signal<string | null>(null);
  protected readonly annonce = signal('');

  /** L'usager et ses proches écrivent à l'équipe ; l'équipe dispose en plus des rappels. */
  protected readonly estProfessionnel = computed(() =>
    this.contexte.possedeUnDes('ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
  );

  constructor() {
    this.service.demarrer();
  }

  protected async rafraichir(): Promise<void> {
    await this.service.rafraichir();
    this.annonce.set(this.t('ecran.messagerie.message-s-non-lu-2', { messagesNonLus: this.service.messagesNonLus() }));
  }

  /**
   * Ouvre un fil.
   *
   * <p>Le compte est relevé de nouveau peu après : la lecture des messages est consignée par le fil
   * lui-même, et sans ce rappel la pastille resterait affichée jusqu'au relevé suivant — une
   * pastille qui persiste après lecture cesse d'être crue.
   */
  protected ouvrir(fil: Conversation): void {
    this.choisi.set(fil.usager);
    this.annonce.set(this.t('ecran.messagerie.conversation-avec-ouverte', { nomAffichage: fil.nomAffichage }));
    setTimeout(() => void this.service.rafraichir(), Messagerie.DELAI_APRES_OUVERTURE_MS);
  }
}
