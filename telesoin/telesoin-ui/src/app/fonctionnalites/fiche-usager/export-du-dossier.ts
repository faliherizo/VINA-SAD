import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';

import {
  ExportImpossible,
  FORMATS_D_EXPORT,
  FormatDExport,
  ServiceExportDuDossier,
} from './service-export-du-dossier';
import { libellesDeLEcran } from '../../noyau/libelles';
import { PhraseAvecRefus } from '../../noyau/annonce-du-refus';
import { LIBELLES_EXPORT_DU_DOSSIER } from './libelles-export-du-dossier';
import { LIBELLES_SERVICE_EXPORT_DU_DOSSIER } from './libelles-service-export-du-dossier';

/**
 * Bouton « Exporter le dossier » (critère 3.8, ADR-0054) : télécharge le dossier au format choisi — l'archive ZIP
 * (document lisible, contenu structuré par rubrique, manifeste des empreintes et des rubriques exclues) ou le
 * Bundle FHIR R4 (critère 22.2, ADR-0088) —, puis dit son nom et son empreinte, ou pourquoi l'export a échoué.
 *
 * <p>L'hôte s'efface (`display: contents`) : le bouton s'aligne avec les autres liens de l'en-tête, et le
 * message prend toute une ligne sous eux, sans recouvrir ni pousser les liens voisins.
 */
@Component({
  selector: 'ts-export-du-dossier',
  imports: [PhraseAvecRefus],
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    :host {
      display: contents;
    }

    .format {
      display: inline-flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2);
      max-width: 100%;
    }

    .format select {
      min-width: 0;
      max-width: 100%;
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
    <label class="format">
      <span>{{ t('ecran.export-du-dossier.format-de-l-export') }}</span>
      <select class="ts-champ__controle" [disabled]="enCours()" (change)="choisir($event)">
        @for (choix of formats; track choix.code) {
          <option [value]="choix.code" [selected]="choix.code === format()">{{ choix.libelle }}</option>
        }
      </select>
    </label>
    <button type="button" class="ts-bouton" [disabled]="enCours()" [attr.aria-busy]="enCours()"
            (click)="exporter()">
      {{ t(enCours() ? 'ecran.export-du-dossier.export-en-cours' : 'ecran.export-du-dossier.exporter-le-dossier') }}
    </button>
    @if (erreur(); as raison) {
      <p class="message message--erreur" role="alert"><ts-phrase-avec-refus [phrase]="t('ecran.export-du-dossier.l-export-du-dossier-a-echoue', { raison })" /></p>
    }
    <p class="message" role="status">{{ resultat() }}</p>
  `,
})
export class ExportDuDossier {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_EXPORT_DU_DOSSIER, ...LIBELLES_SERVICE_EXPORT_DU_DOSSIER });
  private readonly service = inject(ServiceExportDuDossier);

  /** Identifiant de l'usager au registre. */
  readonly usager = input.required<string>();

  protected readonly formats = FORMATS_D_EXPORT(this.t);
  protected readonly format = signal<FormatDExport>(FORMATS_D_EXPORT(this.t)[0].code);
  protected readonly enCours = signal(false);
  protected readonly resultat = signal('');
  protected readonly erreur = signal<string | null>(null);

  protected choisir(evenement: Event): void {
    this.format.set((evenement.target as HTMLSelectElement).value as FormatDExport);
  }

  protected async exporter(): Promise<void> {
    this.enCours.set(true);
    this.erreur.set(null);
    this.resultat.set('');
    try {
      const archive = await this.service.exporter(this.usager(), this.format());
      this.service.enregistrer(archive);
      this.resultat.set(this.t('ecran.export-du-dossier.dossier-exporte-empreinte-sha-256-du-fichier', { archive: archive.nom, empreinte: archive.empreinte ?? this.t('ecran.export-du-dossier.non-transmise') }));
    } catch (echec) {
      this.erreur.set(echec instanceof ExportImpossible ? echec.message : this.t('ecran.export-du-dossier.le-fichier-n-a-pas-pu-etre-enregistre'));
    } finally {
      this.enCours.set(false);
    }
  }
}
