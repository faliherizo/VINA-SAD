import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';

import { PanneauDeSignature } from '../../partage/panneau-de-signature';
import { ETAPES_EN_CLAIR, ServiceSignatures, VueATraiter } from '../../partage/service-signatures';
import { STYLES_SIGNATURES } from './styles-signatures';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SIGNATURES } from './libelles-signatures';
import { LIBELLES_SERVICE_SIGNATURES } from '../../partage/libelles-service-signatures';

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
        <h1>{{ t('ecran.signatures.documents-a-cosigner-ou-a-approuver') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.signatures.les-plans-et-les-fiches-signes-par-leur-auteur') }}
        </p>
      </div>
    </header>

    <section class="ts-carte" aria-labelledby="titre-file">
      <div class="ts-carte__entete">
        <h2 id="titre-file">{{ t('ecran.signatures.a-decider') }}</h2>
        <button type="button" class="ts-bouton ts-bouton--discret" (click)="charger()">{{ t('ecran.signatures.actualiser') }}</button>
      </div>
      <div class="ts-carte__corps">
        <ul class="liste">
          @for (item of file(); track item.type + item.document) {
            <li class="ligne">
              <div class="ligne__principal">
                <h3 class="ligne__titre">{{ etape(item) }} — {{ item.titre }}</h3>
                <p class="ligne__meta">{{ t('ecran.signatures.usager', { libelleDuType: item.libelleDuType, nomDeLUsager: item.nomDeLUsager }) }}</p>
                <p class="ligne__meta">
                  {{ t('ecran.signatures.signe-par-le-role-exige', { auteur: item.auteur, signeLeLocal: item.signeLeLocal, role: item.role.libelle }) }}
                </p>
              </div>
              <div class="actions">
                <button
                  type="button"
                  class="ts-bouton"
                  [attr.aria-expanded]="ouvert() === cle(item)"
                  [attr.aria-label]="t('ecran.signatures.ouvrir', { item: item.titre, nomDeLUsager: item.nomDeLUsager })"
                  (click)="basculer(item)"
                >
                  {{ t(ouvert() === cle(item) ? 'ecran.signatures.fermer' : 'ecran.signatures.ouvrir-2') }}
                </button>
              </div>
              @if (ouvert() === cle(item)) {
                <div class="detail">
                  <ts-panneau-de-signature [usager]="item.usager" [type]="item.type" [document]="item.document" />
                </div>
              }
            </li>
          } @empty {
            <li class="vide">{{ t('ecran.signatures.rien-a-cosigner-ni-a-approuver') }}</li>
          }
        </ul>
      </div>
    </section>
  `,
})
export class Signatures {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_SIGNATURES, ...LIBELLES_SERVICE_SIGNATURES });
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
    const attendue = this.t('ecran.signatures.attendue', { etape: ETAPES_EN_CLAIR(this.t)[item.etape] });
    return item.rang ? this.t('ecran.signatures.a-l-etape', { attendue, rang: item.rang }) : attendue;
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
