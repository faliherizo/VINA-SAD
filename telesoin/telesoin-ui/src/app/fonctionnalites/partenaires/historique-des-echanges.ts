import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, effect, inject, input, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_HISTORIQUE_DES_ECHANGES } from './libelles-historique-des-echanges';

export type NatureDEchange =
  | 'ORIENTATION_PROPOSEE' | 'ORIENTATION_ACCEPTEE' | 'ORIENTATION_REFUSEE' | 'ORIENTATION_RETIREE' | 'COMMENTAIRE'
  | 'MESSAGE' | 'SIGNALEMENT' | 'SIGNALEMENT_PRIS_EN_CHARGE' | 'PIECE_PARTAGEE' | 'PARTAGE_RETIRE' | 'PIECE_DEPOSEE'
  | 'PIECE_ACCEPTEE' | 'PIECE_REFUSEE' | 'MANDAT_TERMINE';

type CleDeLibelle<T extends string> = Lowercase<T extends `${infer A}_${infer B}` ? `${A}-${CleDeLibelle<B>}` : T>;

/** La valeur du serveur, en clé de libellé : des mots en minuscules (`PIECE_PARTAGEE` → `piece-partagee`). */
function cleDe<T extends string>(valeur: T): CleDeLibelle<T> {
  return valeur.toLowerCase().replaceAll('_', '-') as CleDeLibelle<T>;
}

export interface EchangeAvecUnPartenaire {
  readonly le: string;
  readonly nature: NatureDEchange;
  readonly cote: 'ETABLISSEMENT' | 'PARTENAIRE';
  readonly auteur: string;
  readonly personne: string;
  readonly organisation: string;
  readonly mandat: string | null;
  readonly contenu: string | null;
}

export interface HistoriqueDesEchangesLu {
  readonly demande: string;
  readonly contenuRetenu: boolean;
  readonly echanges: readonly EchangeAvecUnPartenaire[];
}

/**
 * L'historique des échanges avec les partenaires sur une demande (critères 8.2 et 8.4, addenda 2, Q21, US-599) : une
 * seule chronologie, dans les deux sens — qui (personne et organisation), quand, quoi. L'établissement la lit depuis la
 * demande; le partenaire, depuis une orientation reçue, bornée à ses propres échanges. Le côté de chaque échange est dit
 * en mots, jamais par la seule couleur. Sans droit, la carte ne s'affiche pas.
 */
@Component({
  selector: 'ts-historique-des-echanges',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale],
  template: `
    @if (vue(); as v) {
      <section class="historique" [class.ts-carte]="niveauDeTitre() === 2" [attr.aria-labelledby]="idDuTitre()">
        <div [class.ts-carte__entete]="niveauDeTitre() === 2">
          @if (niveauDeTitre() === 2) {
            <h2 [id]="idDuTitre()">{{ t('ecran.historique-des-echanges.titre') }}</h2>
          } @else {
            <h3 [id]="idDuTitre()">{{ t('ecran.historique-des-echanges.titre') }}</h3>
          }
        </div>
        <div [class.ts-carte__corps]="niveauDeTitre() === 2">
          <p class="attenue">{{ t('ecran.historique-des-echanges.precision') }}</p>
          @if (v.contenuRetenu) {
            <p class="avertissement" role="note">{{ t('ecran.historique-des-echanges.contenu-retenu') }}</p>
          }
          @if (v.echanges.length) {
            <ol class="chronologie" [attr.aria-label]="t('ecran.historique-des-echanges.liste')">
              @for (echange of v.echanges; track $index) {
                <li class="echange" [class.echange--partenaire]="echange.cote === 'PARTENAIRE'">
                  <p class="entete">
                    <time [attr.datetime]="echange.le">{{ echange.le | date: 'medium' }}</time>
                    <span class="ts-badge" [class.ts-badge--information]="echange.cote === 'PARTENAIRE'">{{ cote(echange) }}</span>
                    <strong>{{ nature(echange) }}</strong>
                  </p>
                  <p class="attenue">{{ t('ecran.historique-des-echanges.qui', { personne: echange.personne, organisation: echange.organisation }) }}</p>
                  @if (echange.contenu) {
                    <p class="contenu">{{ echange.contenu }}</p>
                  }
                </li>
              }
            </ol>
          } @else {
            <p class="attenue">{{ t('ecran.historique-des-echanges.aucun') }}</p>
          }
        </div>
      </section>
    }
  `,
  styles: `
    :host { display: block; min-width: 0; }
    .historique.ts-carte { margin-top: var(--ts-espace-5); }
    h3 { margin: var(--ts-espace-3) 0 var(--ts-espace-2); }
    .chronologie { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--ts-espace-3); min-width: 0; }
    .echange { border-left: 4px solid var(--ts-bordure); padding-left: var(--ts-espace-3); min-width: 0; overflow-wrap: anywhere; }
    .echange--partenaire { border-left-color: var(--ts-information); }
    .echange p { margin: 0 0 var(--ts-espace-1); }
    .entete { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); align-items: baseline; }
    .contenu { white-space: pre-line; }
    .attenue { color: var(--ts-texte-attenue); }
    .avertissement { border-left: 4px solid var(--ts-vigilance); padding-left: var(--ts-espace-2); }
  `,
})
export class HistoriqueDesEchanges {
  protected readonly t = libellesDeLEcran(LIBELLES_HISTORIQUE_DES_ECHANGES);
  private readonly http = inject(HttpClient);

  /** La demande, lue par l'établissement. */
  readonly demande = input<string | null>(null);
  /** L'orientation reçue, lue au portail du partenaire; elle l'emporte sur la demande. */
  readonly orientation = input<string | null>(null);
  /** 2 : une carte de la page; 3 : une section dans une carte (le portail). */
  readonly niveauDeTitre = input<2 | 3>(2);

  protected readonly vue = signal<HistoriqueDesEchangesLu | null>(null);

  constructor() {
    effect(() => {
      const adresse = this.adresse();
      untracked(() => void this.charger(adresse));
    });
  }

  protected idDuTitre(): string {
    return `titre-echanges-${this.orientation() ?? this.demande() ?? ''}`;
  }

  protected nature(echange: EchangeAvecUnPartenaire): string {
    return this.t(`ecran.historique-des-echanges.nature.${cleDe(echange.nature)}`);
  }

  protected cote(echange: EchangeAvecUnPartenaire): string {
    return this.t(`ecran.historique-des-echanges.cote.${cleDe(echange.cote)}`);
  }

  private adresse(): string | null {
    const orientation = this.orientation();
    if (orientation) {
      return urlApi(`/api/portail-partenaire/orientations/${encodeURIComponent(orientation)}/historique`);
    }
    const demande = this.demande();
    return demande ? urlApi(`/api/mandats-partenaires/demandes/${encodeURIComponent(demande)}/historique`) : null;
  }

  private async charger(adresse: string | null): Promise<void> {
    if (!adresse) {
      this.vue.set(null);
      return;
    }
    try {
      this.vue.set(await firstValueFrom(this.http.get<HistoriqueDesEchangesLu>(adresse)));
    } catch {
      // Sans droit sur les mandats, module des partenaires inactif ou demande hors de portée : rien ne s'affiche.
      this.vue.set(null);
    }
  }
}
