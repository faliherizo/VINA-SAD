import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { JournalEffacement } from './journal-effacement';
import {
  VueInstructionDeDestruction,
  classeSituation,
  libellePortee,
  libelleSituation,
  telechargerLAttestation,
} from './modeles-destruction';

/**
 * Destruction des renseignements, côté établissement (FONC-S06, FONC-S07; Contrat 10.23.06).
 *
 * <p>En lecture seule : c'est l'exploitation qui consigne l'instruction de l'organisme et qui détruit.
 * L'administration voit ici chaque instruction donnée pour son organisme, son échéance, et, une fois
 * exécutée, le journal d'effacement et le compte rendu à télécharger (10.23.06 a : « rendre compte »).
 */
@Component({
  selector: 'ts-destructions',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, JournalEffacement],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Destruction des renseignements</h1>
        <p class="ts-entete-page__precision">
          Les instructions de destruction données pour l’organisme, leur exécution par le fournisseur, et le compte
          rendu ou l’attestation qui en font foi (Contrat 10.23.06).
        </p>
      </div>
    </header>

    <section class="ts-carte" aria-labelledby="titre-instructions">
      <div class="ts-carte__entete">
        <h2 id="titre-instructions">Instructions de l’organisme</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="attenue">
          Pour demander la destruction des renseignements d’un usager, adressez l’instruction au fournisseur : il la
          consigne avec votre nom, l’exécute dans le délai fixé, et le journal d’effacement est conservé au moins
          3 ans. Le document téléchargé dit exactement ce qui a été effacé, ce qui a été conservé et pourquoi, et ce
          que le traitement ne couvre pas.
        </p>
        <ul class="instructions" aria-labelledby="titre-instructions">
          @for (instruction of instructions(); track instruction.identifiant) {
            <li class="instruction">
              <h3 class="instruction__titre">{{ portee(instruction) }}</h3>
              <p>
                <span [class]="'ts-badge ' + classe(instruction)">{{ situation(instruction) }}</span>
              </p>
              <p class="attenue">
                Instruction de {{ instruction.donneePar }} du {{ instruction.recueLe }}; échéance le
                {{ instruction.echeance }}; consignée par {{ instruction.consigneePar }} le
                {{ instruction.consigneeA | date: 'yyyy-MM-dd HH:mm' }}.
              </p>
              @if (instruction.execution; as execution) {
                <ts-journal-effacement [execution]="execution" [intitule]="portee(instruction)" />
                <button type="button" class="ts-bouton ts-bouton--compact telecharger" (click)="telecharger(instruction)">
                  Télécharger le document (PDF)<span class="ts-lecteur-ecran"> — {{ portee(instruction) }}</span>
                </button>
              }
            </li>
          } @empty {
            <li class="attenue">Aucune instruction de destruction.</li>
          }
        </ul>
        <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>
      </div>
    </section>
  `,
  styles: `
    .attenue {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .instructions {
      list-style: none;
      margin: var(--ts-espace-3) 0 0;
      padding: 0;
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: var(--ts-espace-4);
    }

    .instruction {
      min-width: 0;
      border-top: 1px solid var(--ts-bordure);
      padding-top: var(--ts-espace-3);
    }

    .instruction p {
      margin: var(--ts-espace-2) 0 0;
    }

    .instruction__titre {
      margin: 0;
      font-size: var(--ts-taille-m);
      overflow-wrap: anywhere;
    }

    .telecharger {
      margin-top: var(--ts-espace-3);
    }
  `,
})
export class Destructions implements OnInit {
  private readonly http = inject(HttpClient);

  protected readonly instructions = signal<readonly VueInstructionDeDestruction[]>([]);
  protected readonly annonce = signal('');

  protected readonly portee = libellePortee;
  protected readonly situation = libelleSituation;

  ngOnInit(): void {
    void this.charger();
  }

  protected classe(instruction: VueInstructionDeDestruction): string {
    return classeSituation(instruction.situation);
  }

  protected async telecharger(instruction: VueInstructionDeDestruction): Promise<void> {
    try {
      const nom = await telechargerLAttestation(this.http, `/api/destructions/${instruction.identifiant}/attestation`);
      this.annonce.set(`Document téléchargé : ${nom}.`);
    } catch {
      // L'intercepteur d'erreurs a déjà informé l'utilisateur.
    }
  }

  private async charger(): Promise<void> {
    this.instructions.set(
      await firstValueFrom(this.http.get<VueInstructionDeDestruction[]>(urlApi('/api/destructions'))).catch(() => []),
    );
  }
}
