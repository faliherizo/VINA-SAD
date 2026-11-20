import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';

import { PanneauDeSignature } from '../../partage/panneau-de-signature';
import { ETAPES_EN_CLAIR, ServiceSignatures, VueATraiter } from '../../partage/service-signatures';
import { STYLES_SIGNATURES } from './styles-signatures';

/**
 * Documents à cosigner ou à approuver (critère 4.8 du Devis, ADR-0041) : la file de la personne
 * connectée — les documents signés dont l'étape suivante revient à un rôle qu'elle tient, dans sa portée
 * d'équipe. « Ouvrir » affiche le panneau de signature du document, d'où elle décide.
 */
@Component({
  selector: 'ts-signatures',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [PanneauDeSignature],
  styles: STYLES_SIGNATURES,
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Documents à cosigner ou à approuver</h1>
        <p class="ts-entete-page__precision">
          Les plans et les fiches signés par leur auteur dont la cosignature ou l’approbation revient à un
          rôle que vous tenez. Chaque décision demande de confirmer votre identité.
        </p>
      </div>
    </header>

    <section class="ts-carte" aria-labelledby="titre-file">
      <div class="ts-carte__entete">
        <h2 id="titre-file">À décider</h2>
        <button type="button" class="ts-bouton ts-bouton--discret" (click)="charger()">Actualiser</button>
      </div>
      <div class="ts-carte__corps">
        <ul class="liste">
          @for (item of file(); track item.type + item.document) {
            <li class="ligne">
              <div class="ligne__principal">
                <h3 class="ligne__titre">{{ etape(item) }} — {{ item.titre }}</h3>
                <p class="ligne__meta">{{ item.libelleDuType }} · usager : {{ item.nomDeLUsager }}</p>
                <p class="ligne__meta">
                  Signé par {{ item.auteur }} le {{ item.signeLeLocal }} · rôle exigé : {{ item.role.libelle }}
                </p>
              </div>
              <div class="actions">
                <button
                  type="button"
                  class="ts-bouton"
                  [attr.aria-expanded]="ouvert() === cle(item)"
                  [attr.aria-label]="'Ouvrir ' + item.titre + ' (' + item.nomDeLUsager + ')'"
                  (click)="basculer(item)"
                >
                  {{ ouvert() === cle(item) ? 'Fermer' : 'Ouvrir' }}
                </button>
              </div>
              @if (ouvert() === cle(item)) {
                <div class="detail">
                  <ts-panneau-de-signature [usager]="item.usager" [type]="item.type" [document]="item.document" />
                </div>
              }
            </li>
          } @empty {
            <li class="vide">Rien à cosigner ni à approuver.</li>
          }
        </ul>
      </div>
    </section>
  `,
})
export class Signatures {
  private readonly service = inject(ServiceSignatures);

  protected readonly file = signal<readonly VueATraiter[]>([]);
  protected readonly ouvert = signal<string | null>(null);

  constructor() {
    void this.charger();
  }

  protected cle(item: VueATraiter): string {
    return `${item.type}:${item.document}`;
  }

  protected etape(item: VueATraiter): string {
    return `${ETAPES_EN_CLAIR[item.etape]} attendue`;
  }

  protected basculer(item: VueATraiter): void {
    const cle = this.cle(item);
    this.ouvert.set(this.ouvert() === cle ? null : cle);
  }

  protected async charger(): Promise<void> {
    try {
      this.file.set(await this.service.aTraiter());
    } catch {
      this.file.set([]);
    }
  }
}
