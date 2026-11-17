import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';

import { ServiceQuestionsDeRecuperation } from './service-questions-recuperation';

/** Une ligne du formulaire : la question qu'on écrit, et la réponse qu'on donnera un jour. */
interface Ligne {
  enonce: string;
  reponse: string;
}

/**
 * Questions de récupération, rédigées par la personne elle-même.
 *
 * <p>L'écran dit d'emblée ce que ces questions <strong>ne font pas</strong> : elles n'ouvrent
 * aucune session. Le taire laisserait croire à une voie de secours autonome, et l'on choisirait
 * ses questions en conséquence — au plus commode, non au moins devinable.
 *
 * <p>Aucune liste imposée. Une liste pousse vers « nom de jeune fille de votre mère », dont la
 * réponse figure dans un acte d'état civil ; les exemples proposés ici en montrent d'autres, sans
 * les préremplir.
 */
@Component({
  selector: 'ts-questions-de-recuperation',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="ts-carte bloc" aria-labelledby="titre-questions">
      <div class="ts-carte__entete">
        <h2 id="titre-questions">Questions de récupération</h2>
      </div>

      <div class="ts-carte__corps">
        <p class="explication">
          Si vous perdez l'accès à votre compte, votre administration vous posera ces questions pour
          s'assurer que c'est bien vous. <strong>Elles n'ouvrent aucune session</strong> : c'est
          l'administration qui rétablit l'accès, après vous avoir reconnu.
        </p>
        <p class="explication">
          Écrivez-les vous-même, et choisissez des réponses que personne d'autre ne connaît — ni un
          proche, ni un collègue. La casse et les accents n'ont pas d'importance.
        </p>

        @if (service.etat(); as etat) {
          @if (etat.definies) {
            <p class="ts-avis ts-avis--information" role="status">
              {{ etat.nombre }} questions sont enregistrées. Les réponses ne sont pas conservées :
              les remplacer efface les précédentes.
            </p>
          }
        }

        <form class="formulaire" (submit)="enregistrer($event)">
          @for (ligne of lignes(); track $index) {
            <fieldset class="ligne">
              <legend class="ts-lecteur-ecran">Question {{ $index + 1 }}</legend>

              <label class="ts-champ">
                <span class="ts-champ__intitule" [attr.for]="'enonce-' + $index">
                  Question {{ $index + 1 }}
                </span>
                <input
                  [id]="'enonce-' + $index"
                  class="ts-champ__controle"
                  [value]="ligne.enonce"
                  (input)="changerLEnonce($index, $event)"
                  [attr.placeholder]="exemples[$index % exemples.length]"
                />
              </label>

              <label class="ts-champ">
                <span class="ts-champ__intitule" [attr.for]="'reponse-' + $index">Réponse</span>
                <input
                  [id]="'reponse-' + $index"
                  class="ts-champ__controle"
                  autocomplete="off"
                  [value]="ligne.reponse"
                  (input)="changerLaReponse($index, $event)"
                />
              </label>
            </fieldset>
          }

          <div class="actions">
            @if (lignes().length < 5) {
              <button type="button" class="ts-bouton" (click)="ajouterUneLigne()">
                Ajouter une question
              </button>
            }
            <button
              type="submit"
              class="ts-bouton ts-bouton--principal"
              [disabled]="service.enCours() || !complet()"
            >
              Enregistrer mes questions
            </button>
            @if (service.etat()?.definies) {
              <button
                type="button"
                class="ts-bouton ts-bouton--danger"
                [disabled]="service.enCours()"
                (click)="service.retirer()"
              >
                Retirer mes questions
              </button>
            }
          </div>
        </form>

        @if (service.succes(); as message) {
          <p class="ts-avis ts-avis--information" role="status">{{ message }}</p>
        }
        @if (service.echec(); as echec) {
          <p class="ts-avis ts-avis--avertissement" role="alert">{{ echec }}</p>
        }
      </div>
    </section>
  `,
  styles: `
    .explication {
      margin: 0 0 var(--ts-espace-3);
      color: var(--ts-texte-attenue);
      max-width: 66ch;
    }

    .formulaire {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
    }

    .ligne {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(18rem, 100%), 1fr));
      gap: var(--ts-espace-3);
      margin: 0;
      padding: 0;
      border: none;
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }
  `,
})
export class QuestionsDeRecuperation implements OnInit {
  protected readonly service = inject(ServiceQuestionsDeRecuperation);

  /** Exemples montrés en filigrane, jamais préremplis : ce sont les siennes qui protègent. */
  protected readonly exemples = [
    'Ex. : le surnom que me donnait mon grand-père ?',
    'Ex. : la marque de mon premier vélo ?',
    'Ex. : le plat que je rate toujours ?',
    'Ex. : le nom de mon voisin d’enfance ?',
    'Ex. : la chanson que je fredonne sans raison ?',
  ];

  private readonly lignesSaisies = signal<readonly Ligne[]>([
    { enonce: '', reponse: '' },
    { enonce: '', reponse: '' },
    { enonce: '', reponse: '' },
  ]);

  protected readonly lignes = this.lignesSaisies.asReadonly();

  ngOnInit(): void {
    void this.service.charger();
  }

  /** Le bouton reste inactif tant que la règle du domaine ne peut pas être satisfaite. */
  protected complet(): boolean {
    return (
      this.lignesSaisies().length >= 3 &&
      this.lignesSaisies().every(
        (ligne) => ligne.enonce.trim().length > 0 && ligne.reponse.trim().length >= 3,
      )
    );
  }

  protected ajouterUneLigne(): void {
    this.lignesSaisies.update((lignes) => [...lignes, { enonce: '', reponse: '' }]);
  }

  protected changerLEnonce(rang: number, evenement: Event): void {
    this.modifier(rang, { enonce: (evenement.target as HTMLInputElement).value });
  }

  protected changerLaReponse(rang: number, evenement: Event): void {
    this.modifier(rang, { reponse: (evenement.target as HTMLInputElement).value });
  }

  private modifier(rang: number, champ: Partial<Ligne>): void {
    this.lignesSaisies.update((lignes) =>
      lignes.map((ligne, index) => (index === rang ? { ...ligne, ...champ } : ligne)),
    );
  }

  protected async enregistrer(evenement: Event): Promise<void> {
    evenement.preventDefault();
    const enregistre = await this.service.definir(
      this.lignesSaisies().map((ligne) => ({
        enonce: ligne.enonce.trim(),
        reponse: ligne.reponse.trim(),
      })),
    );
    if (enregistre) {
      // Les réponses ne restent pas à l'écran : elles n'ont plus à y être, et une tablette
      // partagée les montrerait à la personne suivante.
      this.lignesSaisies.update((lignes) => lignes.map((ligne) => ({ ...ligne, reponse: '' })));
    }
  }
}
