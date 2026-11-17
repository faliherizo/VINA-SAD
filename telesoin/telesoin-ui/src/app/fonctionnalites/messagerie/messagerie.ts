import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Echanges } from '../../partage/echanges';
import { Conversation, ServiceMessagerie } from './service-messagerie';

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
  imports: [Echanges, DatePipe],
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
      gap: var(--ts-espace-1);
    }

    .fil {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      gap: 2px;
      width: 100%;
      min-height: 44px;
      padding: var(--ts-espace-2) var(--ts-espace-4);
      border: 1px solid var(--ts-bordure);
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
    <section class="entete">
      <div>
        <h1>Messagerie et appels</h1>
        <p class="vide">
          Vos échanges avec les personnes suivies, en un seul endroit. Rien ne part par courriel : un
          renseignement de santé ne quitte pas la plateforme.
        </p>
      </div>
      <button type="button" class="ts-bouton ts-bouton--compact" (click)="rafraichir()">
        Actualiser
      </button>
    </section>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <div class="disposition">
      <section class="ts-carte" aria-labelledby="titre-fils">
        <div class="ts-carte__entete">
          <h2 id="titre-fils">Conversations</h2>
          @if (service.messagesNonLus() > 0) {
            <span class="ts-etiquette">{{ service.messagesNonLus() }} non lu(s)</span>
          }
        </div>

        <div class="ts-carte__corps">
          @if (service.conversations().length === 0) {
            <p class="vide">
              Aucune conversation pour l'instant. Un fil apparaît ici dès qu'un message est échangé.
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
                          {{ fil.messagesNonLus }} message(s) non lu(s)
                        </span>
                      }
                    </span>
                    @if (fil.apercu) {
                      <span class="fil__apercu">{{ fil.apercu }}</span>
                    }
                    <span class="fil__date">
                      {{ fil.dernierMessageA | date: 'short' }}
                      @if (fil.dernierAuteur) {
                        · {{ fil.dernierAuteur }}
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
            <strong>Choisissez une conversation</strong>
            <span>
              Le fil s'ouvre à droite. Vous pourrez y écrire, et appeler si l'écrit ne suffit pas.
            </span>
          </div>
        }
      </div>
    </div>
  `,
})
export class Messagerie {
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
    this.annonce.set(`${this.service.messagesNonLus()} message(s) non lu(s).`);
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
    this.annonce.set(`Conversation avec ${fil.nomAffichage} ouverte.`);
    setTimeout(() => void this.service.rafraichir(), Messagerie.DELAI_APRES_OUVERTURE_MS);
  }
}
