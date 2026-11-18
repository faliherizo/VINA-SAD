import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Synthese, tonDePreoccupation } from '../../partage/modeles-sante';
import { ServiceInterpretation } from './service-interpretation';

/**
 * File des lectures que personne n'a encore relues.
 *
 * <p>C'est ce qui empêche l'aide à l'interprétation de devenir une pile de textes non lus. Une
 * synthèse produite et jamais relue n'a servi à rien, et le savoir est la condition pour retirer la
 * fonction si elle n'apporte pas — ce qui est un résultat aussi utile qu'un autre.
 *
 * <p>La plus préoccupante d'abord, et le tri vient du serveur : trier après avoir limité
 * n'ordonnerait que les vingt lignes ramenées, et la plus préoccupante pourrait n'y figurer pas.
 */
@Component({
  selector: 'ts-file-interpretation',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, DatePipe],
  styleUrl: './interpretation.css',
  template: `
    <section class="entete">
      <div>
        <h1>Lectures en attente de revue</h1>
        <p class="vide">
          Chaque lecture attend qu'une personne soignante la valide, la corrige ou l'écarte. Tant
          qu'elle ne l'est pas, elle ne fonde aucune décision et n'ouvre aucune tâche.
        </p>
      </div>
      <button type="button" class="ts-bouton ts-bouton--compact" (click)="rafraichir()">
        Actualiser
      </button>
    </section>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (chargement()) {
      <div class="ts-squelette" style="height: 12rem"></div>
    } @else if (service.file().length === 0) {
      <div class="ts-carte ts-etat-vide">
        <strong>Aucune lecture en attente</strong>
        <span>
          Toutes les lectures produites ont été relues. C'est l'état normal d'un service qui se
          sert de cette aide.
        </span>
      </div>
    } @else {
      <ul style="list-style: none; margin: 0; padding: 0">
        @for (synthese of service.file(); track synthese.identifiant) {
          <li>
            <article class="synthese">
              <div class="synthese__entete">
                <span
                  class="synthese__niveau"
                  [class]="'synthese__niveau synthese__niveau--' + ton(synthese.niveau)"
                >{{ synthese.niveauLibelle }}</span>
                <span class="vide">
                  {{ synthese.declencheur }} · {{ synthese.redigeeA | date: 'medium' }}
                  @if (synthese.perimee) {
                    · lecture ancienne
                  }
                </span>
              </div>

              <p class="synthese__resume">{{ synthese.resume }}</p>

              <div class="actions">
                <a
                  class="ts-bouton ts-bouton--compact"
                  [routerLink]="['/usagers', synthese.usager, 'sante']"
                  fragment="interpretation"
                >
                  Ouvrir le dossier pour relire
                </a>
                @if (peutStatuer()) {
                  <!--
                    Bordé, non « discret » : valider rend la lecture opposable, donc capable
                    d'ouvrir des tâches assignées à des soignants. Le style discret efface à la fois
                    le fond et le contour — il convient au « Mode d'emploi » de l'en-tête, pas à un
                    geste qui engage. Sans contour, le libellé se lisait comme une simple mention
                    posée à côté du vrai bouton.
                  -->
                  <button
                    type="button"
                    class="ts-bouton ts-bouton--compact"
                    (click)="valider(synthese)"
                  >
                    Valider sans commentaire
                  </button>
                }
              </div>

              <span class="synthese__signature">
                Rédigée par {{ synthese.signature }} · {{ synthese.sourcesLues }} donnée(s) lue(s)
              </span>
            </article>
          </li>
        }
      </ul>
    }
  `,
})
export class FileInterpretation {
  protected readonly service = inject(ServiceInterpretation);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly chargement = signal(true);
  protected readonly annonce = signal('');

  /** Le pilotage lit la file pour juger de l'outil ; statuer sur une situation est un acte de soin. */
  protected readonly peutStatuer = computed(() =>
    // Même permission que StatuerUneSynthese et RetenirUneRecommandation (DYN-09).
    this.contexte.possedeLaPermission('dossier-sante.interpretations.statuer', 'ROLE_TS_INTERVENANT'),
  );

  constructor() {
    void this.rafraichir();
  }

  protected ton(niveau: string): string {
    return tonDePreoccupation(niveau);
  }

  protected async rafraichir(): Promise<void> {
    this.chargement.set(true);
    try {
      await this.service.chargerLaFile();
      this.annonce.set(`${this.service.file().length} lecture(s) en attente de revue.`);
    } finally {
      this.chargement.set(false);
    }
  }

  protected async valider(synthese: Synthese): Promise<void> {
    try {
      await this.service.statuer(synthese.identifiant, 'VALIDEE', null);
      this.annonce.set('Lecture validée ; elle quitte la file.');
    } catch {
      // Présenté par l'intercepteur.
    }
  }
}
