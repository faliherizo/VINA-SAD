import { HttpClient, HttpParams } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, effect, inject, input, model, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../noyau/configuration';
import { LibellesDeLInterface, libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_SELECTION_REFERENTIEL } from './libelles-selection-referentiel';
import { AnnonceDuRefus } from '../noyau/refus-du-serveur';

/** Une valeur de référentiel, telle que l'API la rend (US-203). */
export interface ValeurDeReferentiel {
  readonly id: string;
  readonly code: string;
  readonly libelle: string;
  readonly active: boolean;
  readonly parent: string | null;
  /** Attributs sémantiques de la valeur (ADR-0004), sous leur forme canonique textuelle. */
  readonly attributs?: Readonly<Record<string, string>>;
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
 * <p>Le chargement est annoncé ({@code aria-busy}); un échec est dit, en clair, à côté du champ. Un changement de
 * langue relit la liste, dans la nouvelle langue.
 */
@Component({
  selector: 'ts-selection-referentiel',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus],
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
      <p class="erreur" [id]="identifiant + '-erreur'" role="alert" [tsRefusDuServeur]="erreur()">{{ erreur() }}</p>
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
      color: var(--ts-critique);
      font-size: var(--ts-taille-s);
    }
  `,
})
export class SelectionReferentiel {
  protected readonly t = libellesDeLEcran(LIBELLES_SELECTION_REFERENTIEL);
  private readonly http = inject(HttpClient);

  /** Clé du type, par exemple « type-d-intervention ». */
  readonly type = input.required<string>();
  readonly libelle = input.required<string>();
  /** Valeur du type parent, pour une liste dépendante. */
  readonly parent = input<string | null>(null);
  /** Identifiant de la valeur choisie. */
  readonly valeur = model<string | null>(null);
  /**
   * Ne propose que les valeurs qui satisfont ce critère, lu sur leurs attributs — jamais sur leur
   * code. Le serveur refuse de toute façon une valeur qui ne convient pas : le filtre évite d'offrir
   * un choix qui serait aussitôt refusé.
   */
  readonly retenir = input<(valeur: ValeurDeReferentiel) => boolean>(() => true);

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

  private readonly libelles = inject(LibellesDeLInterface);

  /*
   * Relue au changement de langue (critère 1.2, ADR-0123) : le serveur rend les libellés du référentiel dans la
   * langue que la requête demande, et la valeur retenue — un identifiant — survit à la relecture.
   */
  private readonly chargement = effect(() => {
    this.libelles.langueChoisie();
    void this.charger(this.type(), this.parent(), this.retenir());
  });

  private async charger(
    type: string,
    parent: string | null,
    retenir: (valeur: ValeurDeReferentiel) => boolean,
  ): Promise<void> {
    this.enChargement.set(true);
    this.erreur.set(null);
    try {
      const parametres = parent ? new HttpParams().set('parent', parent) : undefined;
      const recues = await firstValueFrom(
        this.http.get<ValeurDeReferentiel[]>(urlApi(`/api/referentiels/${encodeURIComponent(type)}`), {
          params: parametres,
        }),
      );
      const options = recues.filter(retenir);
      this.options.set(options);
      if (!options.some((option) => option.id === this.valeur())) {
        this.valeur.set(options[0]?.id ?? null);
      }
    } catch {
      this.options.set([]);
      this.valeur.set(null);
      this.erreur.set(this.t('ecran.selection-referentiel.la-liste-n-a-pas-pu-etre-chargee-reessayez'));
    } finally {
      this.enChargement.set(false);
    }
  }
}
