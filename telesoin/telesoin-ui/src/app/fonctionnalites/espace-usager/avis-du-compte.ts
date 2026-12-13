import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_AVIS_DU_COMPTE } from './libelles-avis-du-compte';

export interface AvisAuCompte {
  readonly identifiant: string;
  readonly nature: 'DOSSIER_REGROUPE' | 'AUTRE_COMPTE_SUSPENDU' | 'FUSION_ANNULEE';
  readonly emisLe: string;
}

const URL_DES_AVIS = '/api/mes-avis-de-compte';

const TEXTE_DE_LA_NATURE = {
  DOSSIER_REGROUPE: 'ecran.avis-du-compte.dossier-regroupe',
  AUTRE_COMPTE_SUSPENDU: 'ecran.avis-du-compte.autre-compte-suspendu',
  FUSION_ANNULEE: 'ecran.avis-du-compte.fusion-annulee',
} as const satisfies Record<AvisAuCompte['nature'], keyof typeof LIBELLES_AVIS_DU_COMPTE>;

/**
 * Les avis du compte de l'usager (critère 19.7, US-647, ADR-0244) : ce qu'une fusion de dossiers a changé à son
 * accès, montré à sa connexion jusqu'à ce qu'il en prenne connaissance. Le texte ne nomme ni l'autre dossier ni rien
 * de clinique. Rien ne s'affiche sans avis; le retrait d'un avis s'annonce aux technologies d'assistance.
 */
@Component({
  selector: 'ts-avis-du-compte',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (avis().length) {
      <section class="ts-carte avis-du-compte" aria-labelledby="titre-avis-du-compte">
        <h2 id="titre-avis-du-compte">{{ t('ecran.avis-du-compte.avis-sur-votre-compte') }}</h2>
        <ul class="liste">
          @for (un of avis(); track un.identifiant) {
            <li class="avis">
              <p>{{ t(texte(un)) }}</p>
              <button type="button" class="ts-bouton" (click)="prendreConnaissance(un)"
                      [attr.aria-label]="t('ecran.avis-du-compte.j-ai-compris-cet-avis', { le: un.emisLe.slice(0, 10) })">
                {{ t('ecran.avis-du-compte.j-ai-compris') }}
              </button>
            </li>
          }
        </ul>
      </section>
    }
    <p class="ts-lecteur-ecran" role="status" aria-live="polite">{{ annonce() }}</p>
  `,
  styles: `
    .avis-du-compte { margin-block-end: var(--ts-espace-3); }
    .avis-du-compte h2 { margin: 0 0 var(--ts-espace-2); }
    .liste { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--ts-espace-3); }
    .avis { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: var(--ts-espace-2);
      border-inline-start: 4px solid var(--ts-bordure-forte, currentColor); padding-inline-start: var(--ts-espace-2); }
    .avis p { margin: 0; flex: 1 1 16rem; overflow-wrap: anywhere; }
    .ts-bouton { min-block-size: 44px; min-inline-size: 44px; }
  `,
})
export class AvisDuCompte implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_AVIS_DU_COMPTE);
  private readonly http = inject(HttpClient);

  protected readonly avis = signal<readonly AvisAuCompte[]>([]);
  protected readonly annonce = signal('');

  async ngOnInit(): Promise<void> {
    try {
      this.avis.set(await firstValueFrom(this.http.get<AvisAuCompte[]>(urlApi(URL_DES_AVIS))));
    } catch {
      this.avis.set([]);
    }
  }

  protected texte(avis: AvisAuCompte): keyof typeof LIBELLES_AVIS_DU_COMPTE {
    return TEXTE_DE_LA_NATURE[avis.nature] ?? TEXTE_DE_LA_NATURE.DOSSIER_REGROUPE;
  }

  protected async prendreConnaissance(lu: AvisAuCompte): Promise<void> {
    try {
      await firstValueFrom(this.http.post<void>(urlApi(`${URL_DES_AVIS}/${encodeURIComponent(lu.identifiant)}/lu`),
        {}));
      this.avis.update((tous) => tous.filter((un) => un.identifiant !== lu.identifiant));
      this.annonce.set(this.t('ecran.avis-du-compte.avis-retire'));
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }
}
