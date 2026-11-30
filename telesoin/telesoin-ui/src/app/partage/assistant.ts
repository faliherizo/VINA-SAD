import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';

import { SiModuleOffert } from '../noyau/si-module-offert';
import { ServiceAssistant } from './service-assistant';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_ASSISTANT } from './libelles-assistant';
import { AnnonceDuRefus } from '../noyau/annonce-du-refus';

/**
 * Aide automatisée — section 10.6 de l'avis.
 *
 * <p>Elle répond à ce qu'on se demande en ouvrant son suivi : ce qui est attendu de soi, ce que
 * disait la fiche qu'on nous a remise. <strong>Rien de clinique.</strong> Dès que la question touche
 * l'état de la personne, l'assistant passe la main à l'équipe — et il a déjà rédigé le message, pour
 * qu'elle n'ait pas à le retaper. C'est le moment précis où quelqu'un renonce, et une question sur
 * un essoufflement qui ne part jamais est exactement celle qu'il fallait recevoir.
 *
 * <p>Placé juste au-dessus de la messagerie, non dans un écran à lui : sa porte de sortie mène de
 * toute façon à ce fil, et le message transmis y apparaît immédiatement.
 */
@Component({
  selector: 'ts-assistant',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus, SiModuleOffert],
  template: `
    <section class="ts-carte assistant" [attr.aria-label]="t('ecran.assistant.aide-automatisee')">
      <h2>{{ t('ecran.assistant.une-question') }}</h2>
      <p class="assistant__cadre">
        {{ t('ecran.assistant.je-peux-vous-dire-ce-qui-est-attendu-de-vous') }}
      </p>

      <form class="assistant__forme" (submit)="poser($event)">
        <label class="ts-champ">
          <span class="ts-champ__intitule" for="question-assistant">{{ t('ecran.assistant.votre-question') }}</span>
          <input
            id="question-assistant"
            class="ts-champ__controle"
            name="question"
            maxlength="500"
            [value]="question()"
            (input)="changerLaQuestion($event)"
            [attr.placeholder]="t('ecran.assistant.ex-quand-est-ma-prochaine-mesure')"
          />
        </label>
        <button
          type="submit"
          class="ts-bouton ts-bouton--principal"
          [disabled]="question().trim().length === 0 || service.enCours()"
        >
          {{ t(service.enCours() ? 'ecran.assistant.un-instant' : 'ecran.assistant.poser-ma-question') }}
        </button>
      </form>

      @if (service.echec(); as echec) {
        <p class="assistant__echec" role="alert" [tsRefusDuServeur]="echec">{{ echec }}</p>
      }

      @if (service.reponse(); as reponse) {
        <div class="assistant__reponse" role="status">
          <p class="assistant__texte">{{ reponse.texte }}</p>

          @if (reponse.sources.length > 0) {
            <!-- Citer sa source n'est pas une formalité : c'est ce qui permet de vérifier, et ce
                 qui distingue une réponse tirée du dossier d'une réponse tirée d'ailleurs. -->
            <p class="assistant__source">{{ t('ecran.assistant.d-apres', { sources: reponse.sources.join(', ') }) }}</p>
          }

          <!-- FONC-T06 : la transmission part par la messagerie; sans elle, ne pas promettre un envoi
               que l'API refuserait — la réponse dit déjà de s'adresser à l'équipe. -->
          @if (reponse.orienteVersLEquipe && reponse.messageProposeALEquipe) {
            <div class="assistant__transmission" *tsSiModuleOffert="'communication.messagerieUsager'">
              @if (reponse.motifDOrientation) {
                <p class="assistant__source">{{ t('ecran.assistant.motif', { motifDOrientation: reponse.motifDOrientation }) }}</p>
              }
              <span class="ts-etiquette">{{ t('ecran.assistant.message-qui-sera-envoye') }}</span>
              <p class="assistant__propose">{{ reponse.messageProposeALEquipe }}</p>

              @if (transmis()) {
                <p class="assistant__confirme">
                  {{ t('ecran.assistant.votre-message-est-parti-votre-equipe-le-lira') }}
                </p>
              } @else {
                <button
                  type="button"
                  class="ts-bouton ts-bouton--principal"
                  [disabled]="enTransmission()"
                  (click)="transmettre(reponse.messageProposeALEquipe)"
                >
                  {{ t(enTransmission() ? 'ecran.assistant.envoi' : 'ecran.assistant.transmettre-a-mon-equipe') }}
                </button>
              }
            </div>
          }

          <!-- La provenance est dite à côté du texte, non dans une mention que personne ne lit. -->
          <p class="assistant__signature">{{ reponse.signature }}</p>

          <!-- Effacer est une fonction de confidentialité, non de confort : en milieu de vie, la
               tablette passe d'une chambre à l'autre, et une réponse laissée à l'écran se lit par
               la personne suivante. Rien ne permettait de la retirer. -->
          <button type="button" class="ts-bouton ts-bouton--efface" (click)="effacer()">
            {{ t('ecran.assistant.effacer-cette-reponse') }}
          </button>
        </div>
      }
    </section>
  `,
  styles: `
    .assistant {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-4) var(--ts-espace-5);
    }

    .assistant h2 {
      margin: 0;
      font-size: var(--ts-taille-m);
    }

    .assistant__cadre,
    .assistant__source,
    .assistant__signature {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .assistant__signature {
      font-size: var(--ts-taille-xs);
      color: var(--ts-texte-discret);
    }

    .assistant__forme {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-end;
      gap: var(--ts-espace-3);
    }

    .assistant__forme .ts-champ {
      flex: 1 1 20rem;
      min-width: 0;
    }

    .assistant__reponse {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      padding: var(--ts-espace-4);
      background: var(--ts-surface-attenuee);
      border-left: 3px solid var(--ts-accent);
      border-radius: var(--ts-rayon-s);
    }

    .assistant__texte {
      margin: 0;
      font-size: var(--ts-taille-m);
    }

    .assistant__transmission {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      gap: var(--ts-espace-2);
      padding-top: var(--ts-espace-3);
      border-top: 1px solid var(--ts-bordure);
    }

    .assistant__propose {
      margin: 0;
      padding: var(--ts-espace-3);
      background: var(--ts-surface);
      border-radius: var(--ts-rayon-s);
    }

    .assistant__confirme {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-succes);
    }

    .assistant__echec {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-critique);
    }
  `,
})
export class Assistant {
  protected readonly t = libellesDeLEcran(LIBELLES_ASSISTANT);
  readonly identifiantUsager = input.required<string>();

  protected readonly service = inject(ServiceAssistant);

  private readonly questionSaisie = signal('');
  private readonly transmissionEnCours = signal(false);
  private readonly dejaTransmis = signal(false);

  protected readonly question = this.questionSaisie.asReadonly();
  protected readonly enTransmission = this.transmissionEnCours.asReadonly();
  protected readonly transmis = this.dejaTransmis.asReadonly();

  protected changerLaQuestion(evenement: Event): void {
    this.questionSaisie.set((evenement.target as HTMLInputElement).value);
  }

  protected async poser(evenement: Event): Promise<void> {
    evenement.preventDefault();
    this.dejaTransmis.set(false);
    await this.service.poser(this.identifiantUsager(), this.questionSaisie());
  }

  protected effacer(): void {
    this.service.oublier();
    this.dejaTransmis.set(false);
  }

  protected async transmettre(message: string): Promise<void> {
    this.transmissionEnCours.set(true);
    try {
      // Le fil se recharge de lui-même en entendant le message arriver en temps réel : il
      // apparaît juste en dessous, à sa place, sans que ce composant ait à le lui dire.
      this.dejaTransmis.set(
        await this.service.transmettreALEquipe(this.identifiantUsager(), message),
      );
    } finally {
      this.transmissionEnCours.set(false);
    }
  }
}
