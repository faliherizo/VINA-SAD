import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';

import { ServiceAide } from './service-aide';

/**
 * Guide conversationnel de l'application.
 *
 * <p>Il répond à « comment fait-on ceci ? » à partir du mode d'emploi, filtré par le serveur sur ce
 * que la personne peut réellement ouvrir. Il ne connaît aucun dossier — la structure qui porte la
 * question n'a aucun champ où en mettre —, ce qui explique qu'il soit ouvert à l'équipe soignante
 * alors que l'assistant du domicile lui reste fermé.
 *
 * <p>L'avertissement précède la saisie et n'est pas un ornement : rien n'empêche d'écrire un nom
 * dans une question, et une question peut partir chez un fournisseur si l'établissement a configuré
 * un moteur distant. Le dire avant qu'on écrive est le seul moment où cela sert ; le dire après
 * serait un regret.
 */
@Component({
  selector: 'ts-guide-d-usage',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="ts-panneau guide-usage" aria-labelledby="titre-guide-usage">
      <h2 class="section__titre" id="titre-guide-usage">Une question sur l'application ?</h2>
      <p class="precision">
        Posez-la en une phrase. Je réponds à partir du mode d'emploi ci-dessous, et je cite ce dont
        je tire ma réponse. <strong>Je ne réponds pas sur le soin</strong> — je ne connais aucun
        dossier.
      </p>

      <form class="guide-usage__forme" (submit)="poser($event)">
        <label class="ts-champ">
          <span class="ts-champ__intitule" for="question-guide">Votre question</span>
          <input
            id="question-guide"
            class="ts-champ__controle"
            name="question"
            maxlength="500"
            [value]="question()"
            (input)="changerLaQuestion($event)"
            placeholder="Ex. : comment escalader une alerte ?"
          />
        </label>
        <button
          type="submit"
          class="ts-bouton ts-bouton--principal"
          [disabled]="question().trim().length === 0 || service.enCours()"
        >
          {{ service.enCours() ? 'Un instant…' : 'Demander' }}
        </button>
      </form>

      <p class="guide-usage__avertissement">
        N'écrivez aucun renseignement sur une personne suivie — ni nom, ni numéro d'assurance
        maladie. Ce guide n'en a pas besoin, et n'en tiendrait aucun compte.
      </p>

      @if (service.echec(); as echec) {
        <p class="ts-avis ts-avis--avertissement" role="alert">{{ echec }}</p>
      }

      @if (service.reponse(); as reponse) {
        <div class="guide-usage__reponse" role="status">
          @if (reponse.issue === 'HORS_SUJET_CLINIQUE') {
            <span class="ts-etiquette">Question de soin</span>
          }
          <p class="guide-usage__texte">{{ reponse.texte }}</p>

          @if (reponse.sources.length > 0) {
            <!-- Citer sa source n'est pas une formalité : c'est ce qui permet de vérifier, et ce
                 qui distingue une réponse tirée du mode d'emploi d'une réponse inventée. -->
            <p class="guide-usage__source">D’après « {{ reponse.sources.join(' », « ') }} ».</p>
          }

          <p class="guide-usage__signature">{{ reponse.signature }}</p>

          <button type="button" class="ts-bouton ts-bouton--efface" (click)="service.oublier()">
            Effacer cette réponse
          </button>
        </div>
      }
    </section>
  `,
  styles: `
    .guide-usage__forme {
      display: flex;
      align-items: flex-end;
      gap: var(--ts-espace-3);
      flex-wrap: wrap;
    }

    .guide-usage__forme .ts-champ {
      flex: 1 1 20rem;
      /* Sans cela, la largeur du champ suit son contenu et déborde sur un téléphone. */
      min-width: 0;
    }

    .guide-usage__avertissement,
    .guide-usage__source,
    .guide-usage__signature {
      margin: var(--ts-espace-2) 0 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .guide-usage__reponse {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      gap: var(--ts-espace-2);
      margin-top: var(--ts-espace-4);
      padding: var(--ts-espace-4);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
    }

    .guide-usage__texte {
      margin: 0;
      /* Le mode d'emploi est rendu tel quel : ses retours à la ligne portent le découpage. */
      white-space: pre-line;
    }
  `,
})
export class GuideDUsage {
  protected readonly service = inject(ServiceAide);

  private readonly questionSaisie = signal('');
  protected readonly question = this.questionSaisie.asReadonly();

  protected changerLaQuestion(evenement: Event): void {
    this.questionSaisie.set((evenement.target as HTMLInputElement).value);
  }

  protected async poser(evenement: Event): Promise<void> {
    evenement.preventDefault();
    await this.service.poser(this.questionSaisie());
  }
}
