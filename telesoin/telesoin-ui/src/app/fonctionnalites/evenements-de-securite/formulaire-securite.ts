import { ChangeDetectionStrategy, Component, OnInit, input, output, signal } from '@angular/core';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_FORMULAIRE_SECURITE } from './libelles-formulaire-securite';

export type TypeDeChamp = 'texte' | 'zone' | 'date' | 'instant' | 'nombre' | 'case' | 'choix';

/** Un champ d'une saisie au registre : son libellé dit la rubrique du contrat qu'il remplit. */
export interface ChampDeSaisie {
  readonly cle: string;
  readonly libelle: string;
  readonly type: TypeDeChamp;
  readonly obligatoire?: boolean;
  readonly choix?: readonly { readonly valeur: string; readonly libelle: string }[];
  /** Ce qu'il faut savoir pour bien répondre, lié au champ par aria-describedby. */
  readonly aide?: string;
  readonly defaut?: string;
}

export type ValeursSaisies = Readonly<Record<string, string | boolean>>;

/**
 * Saisie au registre des événements de sécurité, décrite par ses champs plutôt qu'écrite huit fois :
 * chaque libellé est relié à son contrôle, chaque aide à son champ, et le bouton d'envoi dit l'action.
 * Les règles (rubrique manquante, date incohérente) sont celles du serveur, affichées par
 * l'intercepteur; le navigateur ne fait que signaler les champs obligatoires laissés vides.
 */
@Component({
  selector: 'ts-formulaire-securite',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form (submit)="$event.preventDefault(); envoyer()">
      @if (introduction()) {
        <p class="attenue">{{ introduction() }}</p>
      }
      @for (champ of champs(); track champ.cle) {
        @switch (champ.type) {
          @case ('case') {
            <label class="case">
              <input type="checkbox" [id]="id(champ)" [checked]="valeurs()[champ.cle] === true"
                     (change)="saisir(champ.cle, $any($event.target).checked)" />
              {{ champ.libelle }}
            </label>
          }
          @case ('choix') {
            <div class="ts-champ">
              <label class="ts-champ__intitule" [for]="id(champ)">{{ champ.libelle }}</label>
              <select class="ts-champ__controle" [id]="id(champ)" [required]="champ.obligatoire ?? false"
                      [attr.aria-describedby]="champ.aide ? id(champ) + '-aide' : null"
                      (change)="saisir(champ.cle, $any($event.target).value)">
                @for (option of champ.choix ?? []; track option.valeur) {
                  <option [value]="option.valeur" [selected]="valeurs()[champ.cle] === option.valeur">{{ option.libelle }}</option>
                }
              </select>
              @if (champ.aide) {
                <p class="attenue" [id]="id(champ) + '-aide'">{{ champ.aide }}</p>
              }
            </div>
          }
          @case ('zone') {
            <div class="ts-champ">
              <label class="ts-champ__intitule" [for]="id(champ)">{{ champ.libelle }}</label>
              <textarea class="ts-champ__controle" rows="2" maxlength="4000" [id]="id(champ)"
                        [required]="champ.obligatoire ?? false"
                        [attr.aria-describedby]="champ.aide ? id(champ) + '-aide' : null"
                        (input)="saisir(champ.cle, $any($event.target).value)"></textarea>
              @if (champ.aide) {
                <p class="attenue" [id]="id(champ) + '-aide'">{{ champ.aide }}</p>
              }
            </div>
          }
          @default {
            <div class="ts-champ">
              <label class="ts-champ__intitule" [for]="id(champ)">{{ champ.libelle }}</label>
              <input class="ts-champ__controle" [id]="id(champ)" [type]="typeHtml(champ)"
                     [attr.min]="champ.type === 'nombre' ? 0 : null" [attr.maxlength]="champ.type === 'texte' ? 200 : null"
                     [required]="champ.obligatoire ?? false"
                     [attr.aria-describedby]="champ.aide ? id(champ) + '-aide' : null"
                     (input)="saisir(champ.cle, $any($event.target).value)" />
              @if (champ.aide) {
                <p class="attenue" [id]="id(champ) + '-aide'">{{ champ.aide }}</p>
              }
            </div>
          }
        }
      }
      <div class="actions">
        <button type="button" class="ts-bouton" (click)="annule.emit()">{{ t('ecran.formulaire-securite.annuler') }}</button>
        <button type="submit" class="ts-bouton ts-bouton--principal">{{ envoi() }}</button>
      </div>
    </form>
  `,
  styles: `
    .ts-champ,
    .case {
      margin-top: var(--ts-espace-3);
    }

    .case {
      display: flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: 32px;
    }

    .case input {
      width: 24px;
      height: 24px;
      flex: none;
    }

    .attenue {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      justify-content: flex-end;
      gap: var(--ts-espace-2);
      margin-top: var(--ts-espace-3);
    }
  `,
})
export class FormulaireSecurite implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_FORMULAIRE_SECURITE);
  readonly champs = input.required<readonly ChampDeSaisie[]>();
  /** Préfixe des identifiants : deux saisies ouvertes l'une après l'autre ne partagent pas leurs id. */
  readonly prefixe = input.required<string>();
  readonly envoi = input.required<string>();
  readonly introduction = input('');
  readonly soumis = output<ValeursSaisies>();
  readonly annule = output<void>();

  protected readonly valeurs = signal<ValeursSaisies>({});

  ngOnInit(): void {
    const depart: Record<string, string | boolean> = {};
    for (const champ of this.champs()) {
      depart[champ.cle] = champ.type === 'case' ? false : (champ.defaut ?? '');
    }
    this.valeurs.set(depart);
  }

  protected id(champ: ChampDeSaisie): string {
    return `${this.prefixe()}-${champ.cle}`;
  }

  protected typeHtml(champ: ChampDeSaisie): string {
    switch (champ.type) {
      case 'date':
        return 'date';
      case 'instant':
        return 'datetime-local';
      case 'nombre':
        return 'number';
      default:
        return 'text';
    }
  }

  protected saisir(cle: string, valeur: string | boolean): void {
    this.valeurs.update((courantes) => ({ ...courantes, [cle]: valeur }));
  }

  protected envoyer(): void {
    this.soumis.emit(this.valeurs());
  }
}
