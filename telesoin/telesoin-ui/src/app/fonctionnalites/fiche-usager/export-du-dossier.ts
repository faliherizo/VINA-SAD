import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';

import { ExportImpossible, ServiceExportDuDossier } from './service-export-du-dossier';

/**
 * Bouton « Exporter le dossier » (critère 3.8, ADR-0054) : télécharge l'archive ZIP du dossier — document
 * lisible, contenu structuré par rubrique, manifeste des empreintes et des rubriques exclues —, puis dit son
 * nom et son empreinte, ou pourquoi l'export a échoué.
 *
 * <p>L'hôte s'efface (`display: contents`) : le bouton s'aligne avec les autres liens de l'en-tête, et le
 * message prend toute une ligne sous eux, sans recouvrir ni pousser les liens voisins.
 */
@Component({
  selector: 'ts-export-du-dossier',
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    :host {
      display: contents;
    }

    .message {
      flex-basis: 100%;
      margin: 0;
      overflow-wrap: anywhere;
    }

    .message--erreur {
      color: var(--ts-critique);
      font-weight: var(--ts-graisse-moyenne);
    }
  `,
  template: `
    <button type="button" class="ts-bouton" [disabled]="enCours()" [attr.aria-busy]="enCours()"
            (click)="exporter()">
      {{ enCours() ? 'Export en cours…' : 'Exporter le dossier' }}
    </button>
    @if (erreur(); as raison) {
      <p class="message message--erreur" role="alert">L'export du dossier a échoué : {{ raison }}</p>
    }
    <p class="message" role="status">{{ resultat() }}</p>
  `,
})
export class ExportDuDossier {
  private readonly service = inject(ServiceExportDuDossier);

  /** Identifiant de l'usager au registre. */
  readonly usager = input.required<string>();

  protected readonly enCours = signal(false);
  protected readonly resultat = signal('');
  protected readonly erreur = signal<string | null>(null);

  protected async exporter(): Promise<void> {
    this.enCours.set(true);
    this.erreur.set(null);
    this.resultat.set('');
    try {
      const archive = await this.service.exporter(this.usager());
      this.service.enregistrer(archive);
      this.resultat.set(`Dossier exporté : ${archive.nom}. Empreinte SHA-256 de l'archive : `
        + `${archive.empreinte ?? 'non transmise'}.`);
    } catch (echec) {
      this.erreur.set(echec instanceof ExportImpossible ? echec.message : "l'archive n'a pas pu être enregistrée.");
    } finally {
      this.enCours.set(false);
    }
  }
}
