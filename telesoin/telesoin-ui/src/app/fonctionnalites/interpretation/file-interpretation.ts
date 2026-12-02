import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Synthese, tonDePreoccupation } from '../../partage/modeles-sante';
import { ServiceInterpretation } from './service-interpretation';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_FILE_INTERPRETATION } from './libelles-file-interpretation';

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
  imports: [RouterLink, DateRegionale],
  styleUrl: './interpretation.css',
  // L'en-tête, l'annonce et la file se suivent espacés : « Actualiser » touchait la première lecture (ADR-0146).
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
      min-width: 0;
    }
  `,
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.file-interpretation.lectures-en-attente-de-revue') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.file-interpretation.chaque-lecture-attend-qu-une-personne') }}
        </p>
      </div>
      <div class="ts-entete-page__actions">
        <button type="button" class="ts-bouton ts-bouton--compact" (click)="rafraichir()">
          {{ t('ecran.file-interpretation.actualiser') }}
        </button>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (chargement()) {
      <div class="ts-squelette" style="height: 12rem"></div>
    } @else if (service.file().length === 0) {
      <div class="ts-carte ts-etat-vide">
        <strong>{{ t('ecran.file-interpretation.aucune-lecture-en-attente') }}</strong>
        <span>
          {{ t('ecran.file-interpretation.toutes-les-lectures-produites-ont-ete-relues-c') }}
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
                    {{ t('ecran.file-interpretation.lecture-ancienne') }}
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
                  {{ t('ecran.file-interpretation.ouvrir-le-dossier-pour-relire') }}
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
                    {{ t('ecran.file-interpretation.valider-sans-commentaire') }}
                  </button>
                }
              </div>

              <span class="synthese__signature">
                {{ t('ecran.file-interpretation.redigee-par-donnee-s-lue', { signature: synthese.signature, sourcesLues: synthese.sourcesLues }) }}
              </span>
            </article>
          </li>
        }
      </ul>
    }
  `,
})
export class FileInterpretation {
  protected readonly t = libellesDeLEcran(LIBELLES_FILE_INTERPRETATION);
  protected readonly service = inject(ServiceInterpretation);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly chargement = signal(true);
  protected readonly annonce = signal('');

  /** Le pilotage lit la file pour juger de l'outil ; statuer sur une situation est un acte de soin. */
  protected readonly peutStatuer = computed(() =>
    // Même permission que StatuerUneSynthese et RetenirUneRecommandation (DYN-09).
    this.contexte.possedeLaPermission('telesurveillance.interpretations.statuer', 'ROLE_TS_INTERVENANT'),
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
      this.annonce.set(this.t('ecran.file-interpretation.lecture-s-en-attente-de-revue', { file: this.service.file().length }));
    } finally {
      this.chargement.set(false);
    }
  }

  protected async valider(synthese: Synthese): Promise<void> {
    try {
      await this.service.statuer(synthese.identifiant, 'VALIDEE', null);
      this.annonce.set(this.t('ecran.file-interpretation.lecture-validee-elle-quitte-la-file'));
    } catch {
      // Présenté par l'intercepteur.
    }
  }
}
