import { ChangeDetectionStrategy, Component, computed, input, model } from '@angular/core';

import { LANGUES_OFFERTES } from '../../noyau/langues';
import { libellesDeLEcran } from '../../noyau/libelles';
import { CANAUX_DU_LIEN, CANAUX_EN_MAIN_PROPRE, CanalDuCode, canauxDuCode, estADistance } from './canaux-de-remise';
import { LIBELLES_REMISE_DE_L_INVITATION } from './libelles-remise-de-l-invitation';
import { CanalDeRemise, DemandeDeRemise, LangueDeRemise } from './service-portail-de-l-usager';

/** La clé de libellé de chaque canal du lien. */
const CLE_DU_LIEN: Readonly<Record<CanalDeRemise, 'en-personne' | 'lettre' | 'courriel' | 'texto'>> = {
  EN_PERSONNE: 'en-personne', LETTRE: 'lettre', COURRIEL: 'courriel', TEXTO: 'texto',
};

/** La clé de libellé de chaque canal du code : jamais le courriel. */
const CLE_DU_CODE: Readonly<Record<CanalDuCode, 'en-personne' | 'lettre' | 'texto'>> = {
  EN_PERSONNE: 'en-personne', LETTRE: 'lettre', TEXTO: 'texto',
};

const LANGUES: readonly LangueDeRemise[] = ['fr-CA', 'en-CA'];

/**
 * Le choix des canaux de remise d'une invitation au portail (US-644, ADR-0244) : le lien d'abord, puis le code parmi
 * les seuls canaux que la règle des deux canaux admet, et la langue des messages qui partent à distance. Aucune
 * adresse ni aucun numéro ne se saisit : la remise à distance part aux coordonnées de la fiche.
 */
@Component({
  selector: 'ts-choix-de-la-remise',
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    :host {
      display: grid;
      gap: var(--ts-espace-3);
      min-width: 0;
    }

    fieldset {
      margin: 0;
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      min-width: 0;
    }

    legend {
      padding: 0 var(--ts-espace-1);
      font-weight: 600;
    }

    .case {
      display: flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: 44px;
      overflow-wrap: anywhere;
    }

    .case input {
      width: 24px;
      height: 24px;
      margin: 0;
      flex: none;
    }

    .aide {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
      overflow-wrap: anywhere;
    }
  `,
  template: `
    <fieldset [attr.aria-describedby]="identifiant() + '-aide-lien'">
      <legend>{{ t('ecran.remise-de-l-invitation.legende-lien') }}</legend>
      @for (canal of canauxDuLien(); track canal) {
        <label class="case">
          <input type="radio" [name]="identifiant() + '-lien'" [value]="canal" [checked]="remise().canalDuLien === canal"
                 (change)="choisirLeLien(canal)" />
          {{ libelleDuLien(canal) }}
        </label>
      }
      <p class="aide" [id]="identifiant() + '-aide-lien'">{{ aideDuLien() }}</p>
    </fieldset>
    @if (lienADistance()) {
      <fieldset [attr.aria-describedby]="identifiant() + '-aide-code'">
        <legend>{{ t('ecran.remise-de-l-invitation.legende-code') }}</legend>
        @for (canal of canauxDuCode(); track canal) {
          <label class="case">
            <input type="radio" [name]="identifiant() + '-code'" [value]="canal"
                   [checked]="remise().canalDuCode === canal" (change)="choisirLeCode(canal)" />
            {{ libelleDuCode(canal) }}
          </label>
        }
        <p class="aide" [id]="identifiant() + '-aide-code'">{{ t('ecran.remise-de-l-invitation.aide-code') }}</p>
      </fieldset>
      <fieldset>
        <legend>{{ t('ecran.remise-de-l-invitation.legende-langue') }}</legend>
        @for (langue of langues; track langue) {
          <label class="case">
            <input type="radio" [name]="identifiant() + '-langue'" [value]="langue"
                   [checked]="remise().langue === langue" (change)="choisirLaLangue(langue)" />
            <span [attr.lang]="langue">{{ nomDeLaLangue(langue) }}</span>
          </label>
        }
      </fieldset>
    }
  `,
})
export class ChoixDeLaRemise {
  protected readonly t = libellesDeLEcran(LIBELLES_REMISE_DE_L_INVITATION);
  protected readonly langues = LANGUES;

  /** La remise choisie, liée au formulaire qui l'émet. */
  readonly remise = model.required<DemandeDeRemise>();
  /** Préfixe des identifiants : deux choix sur un même écran ne partagent aucun nom de groupe. */
  readonly identifiant = input.required<string>();
  /** Vrai pour un proche : en main propre seulement. */
  readonly enMainPropreSeulement = input(false);

  protected readonly canauxDuLien = computed(() =>
    this.enMainPropreSeulement() ? CANAUX_EN_MAIN_PROPRE : CANAUX_DU_LIEN);
  protected readonly lienADistance = computed(() => estADistance(this.remise().canalDuLien));
  protected readonly canauxDuCode = computed(() => canauxDuCode(this.remise().canalDuLien));

  /** Chaque langue nommée dans sa propre langue : c'est ainsi qu'on la reconnaît (WCAG 3.1.2). */
  protected nomDeLaLangue(langue: LangueDeRemise): string {
    return LANGUES_OFFERTES.find((offerte) => langue.startsWith(offerte.code))?.nom ?? langue;
  }

  protected libelleDuLien(canal: CanalDeRemise): string {
    return this.t(`ecran.remise-de-l-invitation.lien.${CLE_DU_LIEN[canal]}`);
  }

  protected libelleDuCode(canal: CanalDuCode): string {
    return this.t(`ecran.remise-de-l-invitation.code.${CLE_DU_CODE[canal]}`);
  }

  protected aideDuLien(): string {
    return this.lienADistance()
      ? this.t('ecran.remise-de-l-invitation.aide-lien-a-distance')
      : this.t('ecran.remise-de-l-invitation.aide-lien-en-main-propre');
  }

  /** Un nouveau lien garde le code choisi s'il reste admis, sinon prend le premier canal admis. */
  protected choisirLeLien(canal: CanalDeRemise): void {
    const admis = canauxDuCode(canal);
    const actuel = this.remise().canalDuCode;
    const code = admis.find((admisPourLeCode) => admisPourLeCode === actuel) ?? admis[0];
    this.remise.update((remise) => ({ ...remise, canalDuLien: canal, canalDuCode: code }));
  }

  protected choisirLeCode(canal: CanalDuCode): void {
    this.remise.update((remise) => ({ ...remise, canalDuCode: canal }));
  }

  protected choisirLaLangue(langue: LangueDeRemise): void {
    this.remise.update((remise) => ({ ...remise, langue }));
  }
}
