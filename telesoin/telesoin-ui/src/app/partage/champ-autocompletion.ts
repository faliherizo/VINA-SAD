import { ChangeDetectionStrategy, Component, computed, input, model, output, signal } from '@angular/core';

import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_CHAMP_AUTOCOMPLETION } from './libelles-champ-autocompletion';

/** Une proposition : la valeur que le champ retient, le texte qu'on lit, et ce qui la distingue d'une voisine. */
export interface Suggestion {
  readonly valeur: string;
  readonly libelle: string;
  readonly details?: string;
}

/** En deçà, une recherche nommerait la moitié d'un établissement : les suggestions attendent trois caractères. */
export const CARACTERES_AVANT_SUGGESTION = 3;

/** Une requête par frappe interrogerait le serveur à chaque lettre : la recherche part quand la frappe s'arrête. */
const PAUSE_DE_FRAPPE_MS = 250;

/** Un sélecteur propose, il ne liste pas : au-delà de dix, on précise la saisie plutôt que de parcourir. */
export const SUGGESTIONS_MAXIMUM = 10;

const sansAccent = (texte: string): string =>
  texte.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();

/**
 * Les suggestions tirées d'une liste que l'écran a déjà reçue du serveur, donc déjà bornée à la portée de la personne
 * (ADR-0206, ADR-0239) : dès trois caractères, accents et casse ignorés, sur le libellé, la valeur ou les détails, et
 * dix au plus. Une requête de plus ne protégerait rien.
 */
export function suggererParmi(suggestions: readonly Suggestion[], saisie: string): readonly Suggestion[] {
  const cherche = sansAccent(saisie.trim());
  if (cherche.length < CARACTERES_AVANT_SUGGESTION) {
    return [];
  }
  return suggestions
    .filter((suggestion) =>
      [suggestion.libelle, suggestion.valeur, suggestion.details ?? ''].some((texte) => sansAccent(texte).includes(cherche)),
    )
    .slice(0, SUGGESTIONS_MAXIMUM);
}

type EtatDesSuggestions = 'trop-court' | 'recherche' | 'aucune' | 'offertes' | 'erreur';

/**
 * Un champ de saisie qui propose, dès trois caractères, les valeurs que le serveur admettra.
 *
 * <p>La saisie reste libre — le serveur tranche — mais choisir une suggestion remplit la valeur exacte : un
 * identifiant mal orthographié n'est plus le seul moyen de nommer quelqu'un. Le motif suit la combobox de l'APG
 * ARIA : le focus reste dans le champ, les flèches parcourent la liste, Entrée choisit, Échap la referme, et l'état
 * (trop court, recherche, aucune, combien) est annoncé dans une zone polie (WCAG 4.1.3). La liste s'insère dans le
 * flux, sous le champ : elle ne recouvre rien.
 */
@Component({
  selector: 'ts-champ-autocompletion',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <label class="ts-champ" [for]="identifiant()">
      <span class="ts-champ__intitule">{{ intitule() }}</span>
    </label>
    <input
      class="ts-champ__controle"
      role="combobox"
      autocomplete="off"
      aria-autocomplete="list"
      [id]="identifiant()"
      [attr.name]="nom() ?? null"
      [required]="requis()"
      [attr.placeholder]="indication() ?? null"
      [attr.aria-expanded]="ouverte()"
      [attr.aria-controls]="identifiant() + '-suggestions'"
      [attr.aria-activedescendant]="active() >= 0 ? identifiant() + '-suggestion-' + active() : null"
      [attr.aria-describedby]="(aide() ? identifiant() + '-aide ' : '') + identifiant() + '-etat'"
      [value]="valeur()"
      (input)="saisir($any($event.target).value)"
      (keydown)="naviguer($event)"
      (blur)="refermer()"
    />
    @if (aide(); as texte) {
      <p class="ts-champ__aide aide" [id]="identifiant() + '-aide'">{{ texte }}</p>
    }
    <p class="etat" role="status" [id]="identifiant() + '-etat'">{{ annonce() }}</p>
    <ul
      class="suggestions"
      role="listbox"
      [id]="identifiant() + '-suggestions'"
      [attr.aria-label]="t('ecran.champ-autocompletion.suggestions')"
      [hidden]="!ouverte()"
    >
      <!-- Deux proches homonymes portent la même valeur (leur nom) : le rang seul est unique. -->
      @for (suggestion of suggestions(); track rang; let rang = $index) {
        <li
          role="option"
          class="suggestion"
          [id]="identifiant() + '-suggestion-' + rang"
          [class.suggestion--active]="rang === active()"
          [attr.aria-selected]="rang === active()"
          (mousedown)="$event.preventDefault()"
          (click)="retenir(suggestion)"
        >
          <!-- L'espace final sépare le nom des détails dans le nom accessible de l'option (« Anne Roy proposable »). -->
          <strong>{{ suggestion.libelle }} </strong>
          @if (suggestion.details) {
            <span class="suggestion__details">{{ suggestion.details }}</span>
          }
        </li>
      }
    </ul>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      min-width: 0;
    }

    .aide,
    .etat {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .suggestions {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      max-height: 16rem;
      overflow-y: auto;
      margin: 0;
      padding: var(--ts-espace-1);
      list-style: none;
    }

    .suggestions[hidden] {
      display: none;
    }

    .suggestion {
      display: flex;
      flex-direction: column;
      gap: 2px;
      /* Cible confortable (2.5.8, portée à 44 px) : on choisit souvent en marchant. */
      min-height: 44px;
      padding: var(--ts-espace-2) var(--ts-espace-3);
      background: var(--ts-surface);
      /* Le cadre est la limite de l'option : 3:1 au moins (1.4.11, ADR-0146). */
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-s);
      cursor: pointer;
      overflow-wrap: anywhere;
    }

    .suggestion:hover,
    .suggestion--active {
      background: var(--ts-surface-survol);
      outline: 2px solid var(--ts-accent);
      outline-offset: -2px;
    }

    .suggestion__details {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }
  `,
})
export class ChampAutocompletion {
  protected readonly t = libellesDeLEcran(LIBELLES_CHAMP_AUTOCOMPLETION);

  readonly identifiant = input.required<string>();
  readonly intitule = input.required<string>();
  readonly rechercher = input.required<(saisie: string) => Promise<readonly Suggestion[]>>();
  readonly nom = input<string>();
  readonly indication = input<string>();
  /** Ce qu'on cherche et où, lu avec le champ (aria-describedby) : « parmi les usagers que vous suivez ». */
  readonly aide = input<string>();
  readonly requis = input(false);
  /**
   * Le champ montre le libellé choisi plutôt que la valeur : un usager se lit à son nom, non à son identifiant. L'écran
   * reprend alors la valeur par la sortie `choisie`.
   */
  readonly afficherLeLibelle = input(false);
  /** Ce que le champ porte : la saisie libre, ou la valeur de la suggestion choisie. */
  readonly valeur = model('');
  /** La suggestion choisie, entière : l'écran qui l'accueille peut en reprendre plus que la valeur. */
  readonly choisie = output<Suggestion>();

  protected readonly suggestions = signal<readonly Suggestion[]>([]);
  protected readonly active = signal(-1);
  private readonly etat = signal<EtatDesSuggestions>('trop-court');
  private readonly listeVisible = signal(false);
  private minuterie?: ReturnType<typeof setTimeout>;
  /** Seule la dernière recherche compte : une réponse lente ne remplace pas une liste plus récente. */
  private recherche = 0;

  protected readonly ouverte = computed(() => this.listeVisible() && this.suggestions().length > 0);

  protected readonly annonce = computed(() => {
    switch (this.etat()) {
      case 'recherche':
        return this.t('ecran.champ-autocompletion.recherche');
      case 'aucune':
        return this.t('ecran.champ-autocompletion.aucune-suggestion', { saisie: this.valeur().trim() });
      case 'offertes':
        return this.t('ecran.champ-autocompletion.suggestions-offertes', { nombre: this.suggestions().length });
      case 'erreur':
        return this.t('ecran.champ-autocompletion.erreur');
      default:
        return this.t('ecran.champ-autocompletion.au-moins-trois-caracteres');
    }
  });

  protected saisir(saisie: string): void {
    this.valeur.set(saisie);
    this.active.set(-1);
    clearTimeout(this.minuterie);
    const recherche = ++this.recherche;
    if (saisie.trim().length < CARACTERES_AVANT_SUGGESTION) {
      this.suggestions.set([]);
      this.etat.set('trop-court');
      return;
    }
    this.etat.set('recherche');
    this.minuterie = setTimeout(() => void this.interroger(saisie.trim(), recherche), PAUSE_DE_FRAPPE_MS);
  }

  protected naviguer(evenement: KeyboardEvent): void {
    const nombre = this.suggestions().length;
    if (evenement.key === 'ArrowDown' || evenement.key === 'ArrowUp') {
      if (nombre === 0) {
        return;
      }
      evenement.preventDefault();
      this.listeVisible.set(true);
      const pas = evenement.key === 'ArrowDown' ? 1 : -1;
      // Sans option désignée, la flèche du bas va à la première, celle du haut à la dernière.
      this.active.update((rang) => (rang < 0 ? (pas > 0 ? 0 : nombre - 1) : (rang + pas + nombre) % nombre));
    } else if (evenement.key === 'Enter' && this.ouverte() && this.active() >= 0) {
      // Entrée choisit l'option désignée; elle n'envoie pas le formulaire avec une saisie partielle.
      evenement.preventDefault();
      this.retenir(this.suggestions()[this.active()]);
    } else if (evenement.key === 'Escape' && this.ouverte()) {
      // Échap referme la liste d'abord; un second Échap revient au dialogue qui contient le champ.
      evenement.preventDefault();
      evenement.stopPropagation();
      this.refermer();
    }
  }

  protected retenir(suggestion: Suggestion): void {
    this.valeur.set(this.afficherLeLibelle() ? suggestion.libelle : suggestion.valeur);
    this.choisie.emit(suggestion);
    this.refermer();
  }

  protected refermer(): void {
    this.listeVisible.set(false);
    this.active.set(-1);
  }

  private async interroger(saisie: string, recherche: number): Promise<void> {
    let trouvees: readonly Suggestion[] = [];
    let etat: EtatDesSuggestions;
    try {
      trouvees = await this.rechercher()(saisie);
      etat = trouvees.length > 0 ? 'offertes' : 'aucune';
    } catch {
      // « Aucune suggestion » ferait croire que la personne n'existe pas : un échec se dit comme tel.
      etat = 'erreur';
    }
    if (recherche !== this.recherche) {
      return;
    }
    this.suggestions.set(trouvees);
    this.etat.set(etat);
    this.listeVisible.set(true);
  }
}
