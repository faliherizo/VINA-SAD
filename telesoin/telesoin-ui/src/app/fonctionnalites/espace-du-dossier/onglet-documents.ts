import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { libellesDeLEcran } from '../../noyau/libelles';
import { PiecesJointes } from '../dossier-sante/pieces-jointes';
import { ExportDuDossier } from '../fiche-usager/export-du-dossier';
import { LIBELLES_ONGLET_DOCUMENTS } from './libelles-onglet-documents';

/**
 * Onglet « Documents » de l'espace de l'usager (US-569) : les pièces jointes au dossier (critère 3.7) et son export
 * (critère 3.8), réunis tels qu'ils sont aujourd'hui; la story US-570 les refond selon la maquette E06.
 */
@Component({
  selector: 'ts-onglet-documents',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [PiecesJointes, ExportDuDossier],
  template: `
    <header class="entete">
      <h2>{{ t('ecran.onglet-documents.documents') }}</h2>
      <p class="precision">{{ t('ecran.onglet-documents.precision') }}</p>
      @if (peutExporter()) {
        <ts-export-du-dossier [usager]="identifiant()" />
      }
    </header>

    @if (peutLireLesPieces()) {
      <ts-pieces-jointes [usager]="identifiant()" [peutDeposer]="peutDeposer()" />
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
      flex-direction: column;
      align-items: flex-start;
      gap: var(--ts-espace-2);
    }

    h2,
    .precision {
      margin: 0;
    }

    .precision {
      color: var(--ts-texte-attenue);
    }
  `,
})
export class OngletDocuments {
  protected readonly t = libellesDeLEcran(LIBELLES_ONGLET_DOCUMENTS);
  private readonly contexte = inject(ContexteUtilisateur);

  /** Fourni par la route de l'onglet, qui le tient de l'espace (app.routes.ts). */
  readonly identifiant = input.required<string>();

  /** Mêmes permissions que la page du dossier de santé, qui les montrait jusqu'ici (ADR-0061). */
  protected readonly peutLireLesPieces = computed(() =>
    this.contexte.possedeLaPermission('dossier-sante.pieces-jointes.consulter', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
  );
  protected readonly peutDeposer = computed(() =>
    this.contexte.possedeLaPermission('dossier-sante.pieces-jointes.deposer', 'ROLE_TS_INTERVENANT'),
  );
  /** Recopie l'appel exigerPermission de l'export du dossier (ExporterLeDossier, ADR-0054). */
  protected readonly peutExporter = computed(() =>
    this.contexte.possedeLaPermission('usager.dossier.exporter', 'ROLE_TS_PILOTAGE'),
  );
}
