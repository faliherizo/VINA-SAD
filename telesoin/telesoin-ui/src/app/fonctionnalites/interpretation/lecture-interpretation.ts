import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { Synthese } from '../../partage/modeles-sante';
import { ServiceInterpretation } from './service-interpretation';

/**
 * Une lecture, ouverte seule.
 *
 * <p>La file des lectures en attente existait déjà ; l'ouverture d'<strong>une</strong> lecture par
 * son adresse, non. C'est pourtant ce que réclame un lien : une notification annonce qu'une lecture
 * attend une revue, et cliquer dessus doit mener à celle-là — pas à la file, où il faut ensuite la
 * retrouver parmi les autres. Le même besoin vaut pour un signet, ou pour une adresse copiée dans
 * un message d'équipe.
 *
 * <p>L'écran montre la lecture <em>entière</em>, observations et pistes comprises, là où la file
 * n'en donne que le résumé. C'est la différence entre survoler une file et statuer sur une pièce :
 * on ne valide pas une lecture dont on n'a pas vu le raisonnement.
 */
@Component({
  selector: 'ts-lecture-interpretation',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, RouterLink],
  template: `
    <section class="entete">
      <div>
        <h1>Lecture assistée</h1>
        <p class="sous-titre">
          Une aide à l'interprétation, relue par une personne soignante avant de valoir quoi que ce
          soit.
        </p>
      </div>
      <a class="ts-bouton ts-bouton--compact" routerLink="/interpretations">
        Revenir à la file
      </a>
    </section>

    @if (enChargement()) {
      <div class="ts-squelette squelette-bloc"></div>
    } @else if (lecture(); as synthese) {
      <article class="ts-carte lecture">
        <header class="lecture__entete">
          <span class="ts-badge" [class]="classeNiveau(synthese.niveau)">
            {{ synthese.niveauLibelle }}
          </span>
          <span class="lecture__contexte">
            {{ synthese.declencheur }} · {{ synthese.redigeeA | date: 'medium' }}
            @if (synthese.perimee) {
              · lecture ancienne
            }
          </span>
        </header>

        <p class="lecture__resume">{{ synthese.resume }}</p>

        <!--
          L'état est dit avant le contenu, non après : « validée » et « écartée » changent la façon
          dont on lit ce qui suit, et l'apprendre en fin de page fait relire depuis le début.
        -->
        <p class="lecture__etat">
          <strong>{{ synthese.etat }}</strong>
          @if (synthese.revue; as revue) {
            — relue par {{ revue.auteur }} le {{ revue.faiteA | date: 'medium' }}
            @if (revue.commentaire) {
              : « {{ revue.commentaire }} »
            }
          }
        </p>

        @if (synthese.observations.length > 0) {
          <section class="bloc" aria-label="Ce qui a été observé">
            <h2>Ce qui a été observé</h2>
            <ul>
              @for (observation of synthese.observations; track observation.sujet) {
                <li>
                  <strong>{{ observation.sujet }}</strong> — {{ observation.constat }}
                  <span class="appui">{{ observation.appui }}</span>
                </li>
              }
            </ul>
          </section>
        }

        @if (synthese.pistes.length > 0) {
          <section class="bloc" aria-label="Pistes proposées">
            <h2>Pistes proposées</h2>
            <ul>
              @for (piste of synthese.pistes; track piste.intitule) {
                <li>
                  <strong>{{ piste.intitule }}</strong> ({{ piste.certitude }}) —
                  {{ piste.raisonnement }}
                  @if (piste.elementsAVerifier.length > 0) {
                    <span class="appui">À vérifier : {{ piste.elementsAVerifier.join(', ') }}</span>
                  }
                </li>
              }
            </ul>
          </section>
        }

        @if (synthese.recommandations.length > 0) {
          <section class="bloc" aria-label="Recommandations">
            <h2>Recommandations</h2>
            <ul>
              @for (recommandation of synthese.recommandations; track recommandation.libelle) {
                <li>
                  <strong>{{ recommandation.libelle }}</strong>
                  — dans {{ recommandation.delaiEnHeures }} h
                  <span class="appui">{{ recommandation.justification }}</span>
                </li>
              }
            </ul>
          </section>
        }

        <footer class="lecture__pied">
          <span class="signature">
            Rédigée par {{ synthese.signature }} · {{ synthese.sourcesLues }} donnée(s) lue(s)
          </span>
          <a
            class="ts-bouton ts-bouton--compact ts-bouton--principal"
            [routerLink]="['/usagers', synthese.usager, 'sante']"
            fragment="interpretation"
          >
            Ouvrir le dossier pour statuer
          </a>
        </footer>
      </article>
    } @else {
      <div class="ts-carte ts-etat-vide">
        <strong>Lecture introuvable</strong>
        <!-- Le motif est utile : une lecture d'un autre établissement est refusée, non absente,
             et distinguer les deux évite de chercher une pièce qui existe ailleurs. -->
        <span>
          Elle n'existe pas, ou elle appartient au dossier d'un autre établissement.
        </span>
      </div>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

    .entete {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-start;
      justify-content: space-between;
      gap: var(--ts-espace-3);
    }

    .sous-titre {
      margin: var(--ts-espace-1) 0 0;
      max-width: 52rem;
      color: var(--ts-texte-attenue);
    }

    .lecture {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
      padding: var(--ts-espace-4) var(--ts-espace-5);
    }

    .lecture__entete {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-3);
    }

    .lecture__contexte,
    .appui,
    .signature {
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .lecture__resume {
      margin: 0;
      font-size: var(--ts-taille-m);
    }

    .lecture__etat {
      margin: 0;
      font-size: var(--ts-taille-s);
    }

    .bloc h2 {
      margin: 0 0 var(--ts-espace-2);
      font-size: var(--ts-taille-s);
      text-transform: uppercase;
      letter-spacing: 0.04em;
      color: var(--ts-texte-discret);
    }

    .bloc ul {
      margin: 0;
      padding-left: var(--ts-espace-4);
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .appui {
      display: block;
    }

    .lecture__pied {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-3);
      padding-top: var(--ts-espace-3);
      border-top: 1px solid var(--ts-bordure);
    }

    .squelette-bloc {
      height: 14rem;
    }
  `,
})
export class LectureInterpretation implements OnInit {
  /** Identifiant de la lecture, lu dans l'adresse. */
  readonly identifiant = input.required<string>();

  private readonly service = inject(ServiceInterpretation);

  private readonly synthese = signal<Synthese | null>(null);
  private readonly chargement = signal(true);

  protected readonly lecture = this.synthese.asReadonly();
  protected readonly enChargement = this.chargement.asReadonly();

  async ngOnInit(): Promise<void> {
    try {
      this.synthese.set(await this.service.chargerUneSynthese(this.identifiant()));
    } catch {
      // L'intercepteur d'erreurs a déjà informé l'utilisateur ; l'écran dit l'absence à sa façon.
      this.synthese.set(null);
    } finally {
      this.chargement.set(false);
    }
  }

  protected classeNiveau(niveau: string): string {
    switch (niveau) {
      case 'PREOCCUPANT':
        return 'ts-badge--urgente';
      case 'A_EVALUER':
        return 'ts-badge--vigilance';
      default:
        return 'ts-badge--neutre';
    }
  }
}
