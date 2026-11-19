import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { Choix } from '../organisation/service-organisation';
import { CommandeDAbsence, commandeDAbsence } from './service-horaires';
import { STYLES_DES_HORAIRES } from './styles-horaires';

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
    <form class="formulaire" (ngSubmit)="declarer()" [attr.aria-label]="'Déclarer une absence'">
      <div class="grille">
        <div class="champ">
          <label [for]="prefixe() + '-type'">Type d'absence</label>
          <select [id]="prefixe() + '-type'" class="ts-champ__controle" name="type" [(ngModel)]="type" required>
            <option value="">— Choisissez —</option>
            @for (valeur of types(); track valeur.id) {
              <option [value]="valeur.id">{{ valeur.libelle }}</option>
            }
          </select>
        </div>
        <div class="champ">
          <label [for]="prefixe() + '-du'">Du</label>
          <input [id]="prefixe() + '-du'" class="ts-champ__controle" type="date" name="du" [(ngModel)]="du" required />
        </div>
        <div class="champ">
          <label [for]="prefixe() + '-au'">Au</label>
          <input [id]="prefixe() + '-au'" class="ts-champ__controle" type="date" name="au" [(ngModel)]="au" required />
        </div>
      </div>
      <label class="case">
        <input type="checkbox" name="journeeEntiere" [(ngModel)]="journeeEntiere" />
        Journées entières
      </label>
      @if (!journeeEntiere) {
        <div class="grille">
          <div class="champ">
            <label [for]="prefixe() + '-debut'">Heure de début</label>
            <input [id]="prefixe() + '-debut'" class="ts-champ__controle" type="time" name="debut" [(ngModel)]="debut" />
          </div>
          <div class="champ">
            <label [for]="prefixe() + '-fin'">Heure de fin (non comprise)</label>
            <input [id]="prefixe() + '-fin'" class="ts-champ__controle" type="time" name="fin" [(ngModel)]="fin" />
          </div>
        </div>
      }
      <div class="champ">
        <label [for]="prefixe() + '-motif'">Précision (facultative)</label>
        <input [id]="prefixe() + '-motif'" class="ts-champ__controle" name="motif" maxlength="512" [(ngModel)]="motif" />
      </div>
      <div class="actions">
        <button type="submit" class="ts-bouton ts-bouton--principal">Déclarer l'absence</button>
        <button type="button" class="ts-bouton ts-bouton--discret" (click)="abandon.emit()">Annuler</button>
      </div>
    </form>
  `,
})
export class FormulaireDAbsence {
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
