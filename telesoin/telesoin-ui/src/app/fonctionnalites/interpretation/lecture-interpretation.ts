import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, OnInit, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { Synthese } from '../../partage/modeles-sante';
import { ServiceInterpretation } from './service-interpretation';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_LECTURE_INTERPRETATION } from './libelles-lecture-interpretation';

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
  imports: [DateRegionale, RouterLink],
  template: `
    <section class="entete">
      <div>
        <h1>{{ t('ecran.lecture-interpretation.lecture-assistee') }}</h1>
        <p class="sous-titre">
          {{ t('ecran.lecture-interpretation.une-aide-a-l-interpretation-relue') }}
        </p>
      </div>
      <a class="ts-bouton ts-bouton--compact" routerLink="/interpretations">
        {{ t('ecran.lecture-interpretation.revenir-a-la-file') }}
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
              {{ t('ecran.lecture-interpretation.lecture-ancienne') }}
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
            {{ t('ecran.lecture-interpretation.relue', { auteur: revue.auteur, faiteA: (revue.faiteA | date: 'medium') }) }}
            @if (revue.commentaire) {
              : « {{ revue.commentaire }} »
            }
          }
        </p>

        @if (synthese.observations.length > 0) {
          <section class="bloc" [attr.aria-label]="t('ecran.lecture-interpretation.ce-qui-a-ete-observe')">
            <h2>{{ t('ecran.lecture-interpretation.ce-qui-a-ete-observe') }}</h2>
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
          <section class="bloc" [attr.aria-label]="t('ecran.lecture-interpretation.pistes-proposees')">
            <h2>{{ t('ecran.lecture-interpretation.pistes-proposees') }}</h2>
            <ul>
              @for (piste of synthese.pistes; track piste.intitule) {
                <li>
                  <strong>{{ piste.intitule }}</strong> ({{ piste.certitude }}) —
                  {{ piste.raisonnement }}
                  @if (piste.elementsAVerifier.length > 0) {
                    <span class="appui">{{ t('ecran.lecture-interpretation.a-verifier', { elementsAVerifier: piste.elementsAVerifier.join(', ') }) }}</span>
                  }
                </li>
              }
            </ul>
          </section>
        }

        @if (synthese.recommandations.length > 0) {
          <section class="bloc" [attr.aria-label]="t('ecran.lecture-interpretation.recommandations')">
            <h2>{{ t('ecran.lecture-interpretation.recommandations') }}</h2>
            <ul>
              @for (recommandation of synthese.recommandations; track recommandation.libelle) {
                <li>
                  <strong>{{ recommandation.libelle }}</strong>
                  {{ t('ecran.lecture-interpretation.dans-h', { delaiEnHeures: recommandation.delaiEnHeures }) }}
                  <span class="appui">{{ recommandation.justification }}</span>
                </li>
              }
            </ul>
          </section>
        }

        <footer class="lecture__pied">
          <span class="signature">
            {{ t('ecran.lecture-interpretation.redigee-par-donnee-s-lue', { signature: synthese.signature, sourcesLues: synthese.sourcesLues }) }}
          </span>
          <a
            class="ts-bouton ts-bouton--compact ts-bouton--principal"
            [routerLink]="['/usagers', synthese.usager, 'sante']"
            fragment="interpretation"
          >
            {{ t('ecran.lecture-interpretation.ouvrir-le-dossier-pour-statuer') }}
          </a>
        </footer>
      </article>
    } @else {
      <div class="ts-carte ts-etat-vide">
        <strong>{{ t('ecran.lecture-interpretation.lecture-introuvable') }}</strong>
        <!-- Le motif est utile : une lecture d'un autre établissement est refusée, non absente,
             et distinguer les deux évite de chercher une pièce qui existe ailleurs. -->
        <span>
          {{ t('ecran.lecture-interpretation.elle-n-existe-pas-ou-elle-appartient') }}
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
  protected readonly t = libellesDeLEcran(LIBELLES_LECTURE_INTERPRETATION);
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
