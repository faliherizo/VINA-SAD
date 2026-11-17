import { ChangeDetectionStrategy, Component, OnInit, inject } from '@angular/core';
import { RouterLink } from '@angular/router';

import { GuideDUsage } from './guide-d-usage';
import { ServiceAide } from './service-aide';

/**
 * Mode d'emploi de l'application.
 *
 * <p>Organisé par <strong>métier</strong>, non par écran : personne ne cherche « comment utiliser
 * l'écran des tâches », on cherche « comment ouvrir un suivi » ou « comment installer un appareil
 * chez quelqu'un ». Un sommaire d'écrans se lit comme un inventaire, et ne répond à aucune
 * question.
 *
 * <p>Le guide de son propre métier vient en premier ; les autres restent lisibles — c'est ainsi
 * qu'une intervenante comprend ce que le magasinier a déjà fait, et pourquoi l'appareil n'est pas
 * encore apparié.
 *
 * <p>La mise en service d'un appareil <em>précis</em> n'est pas ici : elle est sur la fiche du
 * modèle, à l'écran des objets connectés, où elle est déduite de ce que le modèle déclare. La
 * recopier ici en produirait une seconde version, qui dériverait de la première.
 */
@Component({
  selector: 'ts-aide',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, GuideDUsage],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Mode d'emploi</h1>
        <p class="ts-entete-page__precision">
          Ce qu'on vient faire dans l'application, métier par métier.
          <a routerLink="/integration">Connecter un appareil</a> décrit le chemin technique d'une
          mesure — protocole, format, adresse. Pour un appareil précis, la
          marche à suivre est sur sa fiche, à l'écran
          <a routerLink="/objets-connectes">Objets connectés</a>.
        </p>
      </div>
    </header>

    <!--
      Le guide en tête, le mode d'emploi dessous.

      Qui ouvre cet écran a une question précise, pas l'envie de lire huit guides. Mettre la
      recherche après le contenu obligerait à faire défiler pour poser la question, puis à remonter
      pour lire la réponse.
    -->
    <ts-guide-d-usage />

    @if (service.sectionsDuMetier().length > 0) {
      <section class="ts-panneau" aria-label="Votre métier">
        <h2 class="section__titre">Pour vous</h2>
        @for (guide of service.sectionsDuMetier(); track guide.titre) {
          <article class="guide guide--mien">
            <h3>{{ guide.titre }}</h3>
            <p class="guide__pour-qui">{{ guide.pourQui }}</p>
            <p class="guide__contenu">{{ guide.contenu }}</p>
          </article>
        }
      </section>
    }

    <section class="ts-panneau" aria-label="Les autres métiers">
      <h2 class="section__titre">Ce que font les autres</h2>
      <p class="precision">
        Lisible par tous, et c'est voulu : savoir ce que le magasinier a déjà fait explique pourquoi
        un appareil n'est pas encore apparié.
      </p>

      @for (guide of service.autresSections(); track guide.titre) {
        <details class="guide">
          <summary>
            <strong>{{ guide.titre }}</strong>
            <span class="guide__pour-qui">{{ guide.pourQui }}</span>
          </summary>
          <p class="guide__contenu">{{ guide.contenu }}</p>
        </details>
      }
    </section>

    <section class="ts-panneau" aria-label="Questions fréquentes">
      <h2 class="section__titre">Ce qu'on demande souvent</h2>
      <dl class="questions">
        @for (question of service.questionsCourantes(); track question.titre) {
          <div>
            <dt>{{ question.titre }}</dt>
            <dd>{{ question.contenu }}</dd>
          </div>
        }
      </dl>
    </section>
  `,
  styleUrl: './aide.css',
})
export class Aide implements OnInit {
  protected readonly service = inject(ServiceAide);

  ngOnInit(): void {
    void this.service.charger();
  }

}
