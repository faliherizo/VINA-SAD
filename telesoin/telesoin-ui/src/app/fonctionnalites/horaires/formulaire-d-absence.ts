import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { Choix } from '../organisation/service-organisation';
import { CommandeDAbsence, commandeDAbsence } from './service-horaires';
import { STYLES_DES_HORAIRES } from './styles-horaires';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_FORMULAIRE_D_ABSENCE } from './libelles-formulaire-d-absence';

/**
 * Déclarer une absence (critère 5.1, ADR-0033) : son type, une journée entière ou des heures précises,
 * et une précision facultative. Les dates et heures sont celles de l'établissement; la fin n'est pas
 * comprise. Le formulaire s'ouvre dans le flux de la page, sous le bouton qui l'a ouvert.
 */
@Component({
  selector: 'ts-formulaire-d-absence',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  styles: [STYLES_DES_HORAIRES],
  template: `
    <form class="formulaire" (ngSubmit)="declarer()" [attr.aria-label]="t('ecran.formulaire-d-absence.declarer-une-absence')">
      <div class="ts-formulaire">
        <div class="ts-champ">
          <label class="ts-champ__intitule" [for]="prefixe() + '-type'">{{ t('ecran.formulaire-d-absence.type-d-absence') }}</label>
          <select [id]="prefixe() + '-type'" class="ts-champ__controle" name="type" [(ngModel)]="type" required>
            <option value="">{{ t('ecran.formulaire-d-absence.choisissez') }}</option>
            @for (valeur of types(); track valeur.id) {
              <option [value]="valeur.id">{{ valeur.libelle }}</option>
            }
          </select>
        </div>
        <div class="ts-champ">
          <label class="ts-champ__intitule" [for]="prefixe() + '-du'">{{ t('ecran.formulaire-d-absence.du') }}</label>
          <input [id]="prefixe() + '-du'" class="ts-champ__controle" type="date" name="du" [(ngModel)]="du" required />
        </div>
        <div class="ts-champ">
          <label class="ts-champ__intitule" [for]="prefixe() + '-au'">{{ t('ecran.formulaire-d-absence.au') }}</label>
          <input [id]="prefixe() + '-au'" class="ts-champ__controle" type="date" name="au" [(ngModel)]="au" required />
        </div>
      </div>
      <label class="case">
        <input type="checkbox" name="journeeEntiere" [(ngModel)]="journeeEntiere" />
        {{ t('ecran.formulaire-d-absence.journees-entieres') }}
      </label>
      @if (!journeeEntiere) {
        <div class="ts-formulaire">
          <div class="ts-champ">
            <label class="ts-champ__intitule" [for]="prefixe() + '-debut'">{{ t('ecran.formulaire-d-absence.heure-de-debut') }}</label>
            <input [id]="prefixe() + '-debut'" class="ts-champ__controle" type="time" name="debut" [(ngModel)]="debut" />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" [for]="prefixe() + '-fin'">{{ t('ecran.formulaire-d-absence.heure-de-fin-non-comprise') }}</label>
            <input [id]="prefixe() + '-fin'" class="ts-champ__controle" type="time" name="fin" [(ngModel)]="fin" />
          </div>
        </div>
      }
      <div class="champ">
        <label [for]="prefixe() + '-motif'">{{ t('ecran.formulaire-d-absence.precision-facultative') }}</label>
        <input [id]="prefixe() + '-motif'" class="ts-champ__controle" name="motif" maxlength="512" [(ngModel)]="motif" />
      </div>
      <div class="actions">
        <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.formulaire-d-absence.declarer-l-absence') }}</button>
        <button type="button" class="ts-bouton ts-bouton--discret" (click)="abandon.emit()">{{ t('ecran.formulaire-d-absence.annuler') }}</button>
      </div>
    </form>
  `,
})
export class FormulaireDAbsence {
  protected readonly t = libellesDeLEcran(LIBELLES_FORMULAIRE_D_ABSENCE);
  readonly types = input.required<readonly Choix[]>();
  readonly prefixe = input('absence');
  readonly declaration = output<CommandeDAbsence>();
  readonly abandon = output<void>();

  protected type = '';
  protected du = '';
  protected au = '';
  protected debut = '';
  protected fin = '';
  protected motif = '';
  protected journeeEntiere = true;

  protected declarer(): void {
    const au = this.au || this.du;
    this.declaration.emit(
      commandeDAbsence(this.type, this.journeeEntiere, { du: this.du, au, debut: this.debut, fin: this.fin }, this.motif),
    );
  }
}
