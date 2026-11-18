import { HttpClient, HttpParams } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, effect, inject, input, model, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../noyau/configuration';

/** Une valeur de référentiel, telle que l'API la rend (US-203). */
export interface ValeurDeReferentiel {
  readonly id: string;
  readonly code: string;
  readonly libelle: string;
  readonly active: boolean;
  readonly parent: string | null;
}

let compteur = 0;

/**
 * Liste de choix alimentée par un référentiel de l'établissement (ADR-0006, US-203).
 *
 * <p>C'est le <strong>seul</strong> moyen d'afficher une liste métier : aucune option n'est écrite
 * dans un gabarit. Une valeur ajoutée, renommée ou désactivée par l'administration paraît donc ici
 * sans livraison. La valeur retenue est l'identifiant — jamais le code ni le libellé, que
 * l'administration peut changer.
 *
 * <p>Le chargement est annoncé ({@code aria-busy}); un échec est dit, en clair, à côté du champ.
 */
@Component({
  selector: 'ts-selection-referentiel',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <label class="ts-champ__intitule" [for]="identifiant">{{ libelle() }}</label>
    <select
      class="ts-champ__controle"
      [id]="identifiant"
      [attr.aria-busy]="enChargement()"
      [attr.aria-describedby]="decritPar()"
      [disabled]="enChargement() || options().length === 0"
      (change)="valeur.set($any($event.target).value)"
    >
      @for (option of options(); track option.id) {
        <option [value]="option.id" [selected]="option.id === valeur()">{{ option.libelle }}</option>
      }
    </select>
    @if (aide()) {
      <span class="aide" [id]="identifiant + '-aide'">{{ aide() }}</span>
    }
    @if (erreur()) {
      <p class="erreur" [id]="identifiant + '-erreur'" role="alert">{{ erreur() }}</p>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
    }

    .aide {
      margin-top: var(--ts-espace-1);
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .erreur {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-erreur, var(--ts-danger));
      font-size: var(--ts-taille-s);
    }
  `,
})
export class SelectionReferentiel {
  private readonly http = inject(HttpClient);

  /** Clé du type, par exemple « type-d-intervention ». */
  readonly type = input.required<string>();
  readonly libelle = input.required<string>();
  /** Valeur du type parent, pour une liste dépendante. */
  readonly parent = input<string | null>(null);
  /** Identifiant de la valeur choisie. */
  readonly valeur = model<string | null>(null);
  /** Consigne sous le champ, reliée à la liste par {@code aria-describedby} (WCAG 3.3.2). */
  readonly aide = input<string | null>(null);

  protected readonly identifiant = `selection-referentiel-${++compteur}`;
  protected readonly options = signal<readonly ValeurDeReferentiel[]>([]);
  protected readonly enChargement = signal(false);
  protected readonly erreur = signal<string | null>(null);

  /** L'aide, puis l'erreur éventuelle : un lecteur d'écran annonce les deux avec la liste. */
  protected decritPar(): string | null {
    const references = [
      this.aide() ? `${this.identifiant}-aide` : null,
      this.erreur() ? `${this.identifiant}-erreur` : null,
    ].filter((reference) => reference !== null);
    return references.length > 0 ? references.join(' ') : null;
  }

  private readonly chargement = effect(() => {
    void this.charger(this.type(), this.parent());
  });

  private async charger(type: string, parent: string | null): Promise<void> {
    this.enChargement.set(true);
    this.erreur.set(null);
    try {
      const parametres = parent ? new HttpParams().set('parent', parent) : undefined;
      const options = await firstValueFrom(
        this.http.get<ValeurDeReferentiel[]>(urlApi(`/api/referentiels/${encodeURIComponent(type)}`), {
          params: parametres,
        }),
      );
      this.options.set(options);
      if (!options.some((option) => option.id === this.valeur())) {
        this.valeur.set(options[0]?.id ?? null);
      }
    } catch {
      this.options.set([]);
      this.valeur.set(null);
      this.erreur.set('La liste n’a pas pu être chargée. Réessayez dans un instant.');
    } finally {
      this.enChargement.set(false);
    }
  }
}
