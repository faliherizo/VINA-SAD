import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { libellesDeLEcran } from '../../noyau/libelles';
import { PiecesJointes } from '../dossier-sante/pieces-jointes';
import { ExportDuDossier } from '../fiche-usager/export-du-dossier';
import { LIBELLES_ONGLET_DOCUMENTS } from './libelles-onglet-documents';

/** Ce que contient l'archive exportée, dit en clair avant le geste (maquette E06, repère ⑦). */
const CONTENU_DE_L_ARCHIVE = [
  'ecran.onglet-documents.contenu-document',
  'ecran.onglet-documents.contenu-structure',
  'ecran.onglet-documents.contenu-pieces',
  'ecran.onglet-documents.contenu-manifeste',
] as const;

/**
 * Onglet « Documents » de l'espace de l'usager (critères 3.7 et 3.8 du Devis, ADR-0054, ADR-0061; maquette E06,
 * US-570) : les pièces jointes au dossier — déposer, télécharger, retirer avec motif, sous les règles de conservation
 * —, puis l'export complet du dossier, son contenu dit en clair avant le geste.
 *
 * <p>Chaque partie n'est rendue que sous sa permission, recopiée des appels exigerPermission du serveur; une
 * personne qui n'a ni l'une ni l'autre ne voit que la phrase de l'onglet, l'onglet lui-même n'étant pas offert.
 */
@Component({
  selector: 'ts-onglet-documents',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [PiecesJointes, ExportDuDossier],
  template: `
    <header class="entete">
      <h2>{{ t('ecran.onglet-documents.documents') }}</h2>
      <p class="precision">{{ t('ecran.onglet-documents.precision') }}</p>
    </header>

    @if (peutLireLesPieces()) {
      <ts-pieces-jointes [usager]="identifiant()" [peutDeposer]="peutDeposer()" />
    }

    @if (peutExporter()) {
      <section class="ts-carte" aria-labelledby="titre-export-du-dossier">
        <div class="ts-carte__entete">
          <h2 id="titre-export-du-dossier">{{ t('ecran.onglet-documents.export-du-dossier') }}</h2>
        </div>
        <div class="ts-carte__corps corps-export">
          <p>{{ t('ecran.onglet-documents.contenu-de-l-archive') }}</p>
          <ul class="contenu">
            @for (cle of contenu; track cle) {
              <li>{{ t(cle) }}</li>
            }
          </ul>
          <p class="precision">{{ t('ecran.onglet-documents.export-fhir-et-journal') }}</p>
          <div class="geste">
            <ts-export-du-dossier [usager]="identifiant()" />
          </div>
        </div>
      </section>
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
    p {
      margin: 0;
    }

    .precision {
      color: var(--ts-texte-attenue);
      overflow-wrap: anywhere;
    }

    .corps-export {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
    }

    .contenu {
      margin: 0;
      padding-left: var(--ts-espace-5);
      overflow-wrap: anywhere;
    }

    /* L'export s'efface (display: contents) : ses contrôles s'alignent ici et passent à la ligne sans déborder. */
    .geste {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2) var(--ts-espace-3);
      min-width: 0;
    }
  `,
})
export class OngletDocuments {
  protected readonly t = libellesDeLEcran(LIBELLES_ONGLET_DOCUMENTS);
  private readonly contexte = inject(ContexteUtilisateur);

  /** Fourni par la route de l'onglet, qui le tient de l'espace (app.routes.ts). */
  readonly identifiant = input.required<string>();

  protected readonly contenu = CONTENU_DE_L_ARCHIVE;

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
