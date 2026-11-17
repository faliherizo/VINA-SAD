import { ChangeDetectionStrategy, Component, computed, input, output, signal } from '@angular/core';

import { QuestionSaisie } from '../fonctionnalites/questionnaires/service-questionnaires';

/** Un formulaire publié, tel que le serveur le décrit : la version fait foi, l'écran ne l'invente pas. */
export interface FormulairePublie {
  readonly code: string;
  readonly numeroVersion: number;
  readonly titre: string;
  readonly questions: readonly QuestionSaisie[];
}

/**
 * Questions effectivement posées, au vu des réponses : même règle que le domaine
 * ({@code VersionQuestionnaire.questionsPosees}). Une réponse donnée à une question ensuite masquée
 * n'appelle plus rien — sans quoi l'écran afficherait une branche que le serveur refusera.
 */
export function questionsPosees(
  questions: readonly QuestionSaisie[],
  reponses: Readonly<Record<string, string>>,
): readonly QuestionSaisie[] {
  const retenues: Record<string, string> = {};
  const posees: QuestionSaisie[] = [];
  for (const question of questions) {
    const condition = question.condition;
    if (condition && !condition.valeursAttendues.includes(retenues[condition.codeQuestion] ?? '')) {
      continue;
    }
    posees.push(question);
    const reponse = reponses[question.code];
    if (reponse) {
      retenues[question.code] = reponse;
    }
  }
  return posees;
}

/**
 * Rendu générique d'un formulaire publié (DYN-07) : chaque type de question a son contrôle, les
 * conditions d'affichage s'appliquent à la saisie, et seules les réponses aux questions posées
 * partent au serveur — qui refait de toute façon le calcul.
 */
@Component({
  selector: 'ts-formulaire-dynamique',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form class="formulaire" (submit)="soumettre($event)" novalidate>
      @if (manquantes().length > 0) {
        <div class="erreurs" role="alert">
          Réponse attendue pour :
          @for (question of manquantes(); track question.code; let dernier = $last) {
            {{ question.libelle }}{{ dernier ? '.' : ',' }}
          }
        </div>
      }
      @for (question of posees(); track question.code) {
        @switch (question.type) {
          @case ('TEXTE') {
            <div class="ts-champ">
              <label class="ts-champ__intitule" [for]="identifiant(question)">
                {{ question.libelle }}{{ question.obligatoire ? ' (obligatoire)' : '' }}
              </label>
              @if (question.aide) {
                <p class="aide" [id]="identifiant(question) + '-aide'">{{ question.aide }}</p>
              }
              <textarea
                class="ts-champ__controle"
                rows="3"
                [id]="identifiant(question)"
                [attr.aria-describedby]="question.aide ? identifiant(question) + '-aide' : null"
                [value]="reponses()[question.code] ?? ''"
                (input)="repondre(question.code, $event)"
              ></textarea>
            </div>
          }
          @case ('NUMERIQUE') {
            <div class="ts-champ">
              <label class="ts-champ__intitule" [for]="identifiant(question)">
                {{ question.libelle }}{{ question.obligatoire ? ' (obligatoire)' : '' }}
              </label>
              @if (question.aide) {
                <p class="aide" [id]="identifiant(question) + '-aide'">{{ question.aide }}</p>
              }
              <input
                type="text"
                inputmode="decimal"
                class="ts-champ__controle"
                [id]="identifiant(question)"
                [attr.aria-describedby]="question.aide ? identifiant(question) + '-aide' : null"
                [value]="reponses()[question.code] ?? ''"
                (input)="repondre(question.code, $event)"
              />
            </div>
          }
          @default {
            <fieldset class="groupe" [attr.aria-describedby]="question.aide ? identifiant(question) + '-aide' : null">
              <legend>{{ question.libelle }}{{ question.obligatoire ? ' (obligatoire)' : '' }}</legend>
              @if (question.aide) {
                <p class="aide" [id]="identifiant(question) + '-aide'">{{ question.aide }}</p>
              }
              @for (option of options(question); track option.code) {
                <label class="option">
                  <input
                    type="radio"
                    [name]="identifiant(question)"
                    [value]="option.code"
                    [checked]="reponses()[question.code] === option.code"
                    (change)="repondre(question.code, $event)"
                  />
                  {{ option.libelle }}
                </label>
              }
            </fieldset>
          }
        }
      }
      <button type="submit" class="ts-bouton ts-bouton--principal">{{ libelleEnvoi() }}</button>
    </form>
  `,
  styles: `
    .formulaire {
      display: grid;
      gap: var(--ts-espace-3);
    }
    .groupe {
      border: 1px solid var(--ts-bordure);
      border-radius: 0.5rem;
      padding: var(--ts-espace-3);
      margin: 0;
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2) var(--ts-espace-4);
    }
    .groupe legend {
      font-weight: 600;
      padding: 0 var(--ts-espace-1);
    }
    .option {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: 2.75rem;
    }
    .option input {
      inline-size: 1.25rem;
      block-size: 1.25rem;
    }
    .aide {
      margin: 0;
      flex-basis: 100%;
      color: var(--ts-texte-attenue);
    }
    .erreurs {
      border: 2px solid var(--ts-danger, #b3261e);
      border-radius: 0.5rem;
      padding: var(--ts-espace-3);
    }
    button {
      justify-self: start;
    }
  `,
})
export class FormulaireDynamique {
  readonly formulaire = input.required<FormulairePublie>();
  readonly libelleEnvoi = input('Enregistrer la fiche');
  readonly soumis = output<Record<string, string>>();

  protected readonly reponses = signal<Record<string, string>>({});
  protected readonly manquantes = signal<readonly QuestionSaisie[]>([]);
  protected readonly posees = computed(() =>
    questionsPosees(this.formulaire().questions, this.reponses()),
  );

  protected identifiant(question: QuestionSaisie): string {
    return `${this.formulaire().code}-${question.code}`.toLowerCase();
  }

  protected options(question: QuestionSaisie): readonly { code: string; libelle: string }[] {
    return question.type === 'OUI_NON'
      ? [
          { code: 'OUI', libelle: 'Oui' },
          { code: 'NON', libelle: 'Non' },
        ]
      : question.choix;
  }

  protected repondre(code: string, evenement: Event): void {
    const valeur = (evenement.target as HTMLInputElement).value;
    this.reponses.update((courantes) => ({ ...courantes, [code]: valeur }));
  }

  protected soumettre(evenement: Event): void {
    evenement.preventDefault();
    const posees = this.posees();
    const manquantes = posees.filter(
      (question) => question.obligatoire && !(this.reponses()[question.code] ?? '').trim(),
    );
    this.manquantes.set(manquantes);
    if (manquantes.length > 0) {
      return;
    }
    const envoyees: Record<string, string> = {};
    for (const question of posees) {
      const valeur = (this.reponses()[question.code] ?? '').trim();
      if (valeur) {
        envoyees[question.code] = valeur;
      }
    }
    this.soumis.emit(envoyees);
  }

  /** Après un enregistrement, la saisie repart d'une page blanche. */
  reinitialiser(): void {
    this.reponses.set({});
    this.manquantes.set([]);
  }
}
