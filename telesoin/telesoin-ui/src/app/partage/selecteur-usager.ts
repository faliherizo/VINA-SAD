import { HttpClient, HttpParams } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  model,
  signal,
} from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../noyau/configuration';
import { Page } from './modeles-pagination';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_SELECTEUR_USAGER } from './libelles-selecteur-usager';
import { CARACTERES_AVANT_SUGGESTION } from './champ-autocompletion';

/** Un usager de la cohorte, tel qu'on le choisit. */
export interface UsagerTrouve {
  readonly usager: string;
  /** Nom de la personne, ou {@code null} si aucune fiche ne la porte au registre. */
  readonly nomAffichage: string | null;
  readonly codeProtocole: string;
  readonly libelleEtat: string;
  readonly joursDeSuivi: number;
}

/**
 * Choix d'un usager par recherche, plutôt que par saisie de son identifiant.
 *
 * <p>Le formulaire de tâche demandait de <strong>taper un identifiant de trente-six caractères</strong>.
 * Personne n'y arrive : la valeur saisie n'était pas un identifiant valable, le serveur ne pouvait
 * même pas lire la demande, et l'écran affichait « 400 » sans rien dire d'utile. Une tâche
 * impossible à ouvrir est une tâche qui n'est pas faite.
 *
 * <p>Trois partis pris :
 *
 * <ul>
 *   <li>on cherche <strong>dans sa cohorte</strong>, pas dans un annuaire : un intervenant ne doit
 *       pas pouvoir désigner un usager qu'il ne suit pas, et la recherche hérite du cloisonnement
 *       par établissement appliqué en base ;</li>
 *   <li>le choix se fait <strong>sur une ligne complète</strong> — protocole, état, ancienneté du
 *       suivi — parce que deux identifiants voisins ne se distinguent pas à l'œil ;</li>
 *   <li>tant que personne n'est choisi, la valeur reste <strong>vide</strong>. Le bouton
 *       d'ouverture s'en sert pour rester inactif, et une requête invalide ne peut plus partir.</li>
 * </ul>
 */
@Component({
  selector: 'ts-selecteur-usager',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (choisi(); as usager) {
      <div class="choisi">
        <span class="choisi__identite">
          <strong>{{ nommer(usager) }}</strong>
          <span class="choisi__details">
            {{ t('ecran.selecteur-usager.jour-s-de-suivi', { codeProtocole: usager.codeProtocole, libelleEtat: usager.libelleEtat, joursDeSuivi: usager.joursDeSuivi }) }}
          </span>
        </span>
        <button type="button" class="ts-bouton ts-bouton--compact" (click)="reprendre()">
          {{ t('ecran.selecteur-usager.changer') }}
        </button>
      </div>
    } @else {
      <label class="ts-champ">
        <span class="ts-champ__intitule">{{ intitule() ?? t('ecran.selecteur-usager.usager') }}</span>
        <input
          type="search"
          class="ts-champ__controle"
          autocomplete="off"
          [value]="terme()"
          (input)="chercher($any($event.target).value)"
          (focus)="chercher(terme())"
          [attr.aria-describedby]="'aide-recherche-usager'"
        />
        <span id="aide-recherche-usager" class="ts-champ__aide">
          {{ t('ecran.selecteur-usager.cherchez-parmi-les-usagers-que-vous-suivez') }}
        </span>
      </label>

      @if (tropCourt()) {
        <p class="etat" role="status">{{ t('ecran.selecteur-usager.au-moins-trois-caracteres') }}</p>
      } @else if (enRecherche()) {
        <p class="etat" role="status">{{ t('ecran.selecteur-usager.recherche') }}</p>
      } @else if (resultats().length === 0 && terme().length > 0) {
        <p class="etat" role="status">{{ t('ecran.selecteur-usager.aucun-usager-suivi-ne-correspond', { terme: terme() }) }}</p>
      } @else if (resultats().length > 0) {
        <ul class="resultats" [attr.aria-label]="t('ecran.selecteur-usager.usagers-trouves')">
          @for (usager of resultats(); track usager.usager) {
            <li>
              <button type="button" class="resultat" (click)="retenir(usager)">
                <strong>{{ nommer(usager) }}</strong>
                <span class="resultat__details">
                  {{ t('ecran.selecteur-usager.jour', { codeProtocole: usager.codeProtocole, libelleEtat: usager.libelleEtat, joursDeSuivi: usager.joursDeSuivi }) }}
                </span>
              </button>
            </li>
          }
        </ul>
      }
    }
  `,
  styles: `
    :host {
      display: block;
      min-width: 0;
    }

    .choisi {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-3);
      background: var(--ts-surface-attenuee);
      border-radius: var(--ts-rayon-s);
    }

    .choisi__identite {
      display: flex;
      flex-direction: column;
      min-width: 0;
    }

    .choisi__details,
    .resultat__details {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .resultats {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      max-height: 16rem;
      overflow-y: auto;
      margin: var(--ts-espace-2) 0 0;
      /* La liste défile : sans marge intérieure, l'anneau de focus d'un résultat, tracé 4 px au-delà
         du bouton, était coupé sur ses côtés (2.4.11, ADR-0146). */
      padding: var(--ts-espace-1);
      list-style: none;
    }

    .resultat {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      gap: 2px;
      width: 100%;
      /* Cible confortable : on choisit un usager avant d'ouvrir une tâche, souvent en marchant. */
      min-height: 44px;
      padding: var(--ts-espace-2) var(--ts-espace-3);
      text-align: left;
      background: var(--ts-surface);
      /* Le cadre est la limite du bouton : 3:1 au moins (1.4.11, ADR-0146). */
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-s);
      cursor: pointer;
      color: inherit;
      font: inherit;
    }

    .resultat:hover,
    .resultat:focus-visible {
      background: var(--ts-surface-survol);
    }

    .etat {
      margin: var(--ts-espace-2) 0 0;
      color: var(--ts-texte-attenue);
    }

    .choisi .ts-bouton {
      min-height: 44px;
    }
  `,
})
export class SelecteurUsager {
  protected readonly t = libellesDeLEcran(LIBELLES_SELECTEUR_USAGER);
  /** Identifiant retenu, vide tant que personne n'est choisi. */
  readonly usager = model<string>('');

  readonly intitule = model<string>();

  private readonly http = inject(HttpClient);

  protected readonly terme = signal('');
  protected readonly resultats = signal<readonly UsagerTrouve[]>([]);
  protected readonly choisi = signal<UsagerTrouve | null>(null);
  protected readonly enRecherche = signal(false);

  private minuterie?: ReturnType<typeof setTimeout>;

  protected chercher(terme: string): void {
    this.terme.set(terme);
    clearTimeout(this.minuterie);
    const cherche = terme.trim();
    // Une ou deux lettres désignent la moitié de la cohorte : les suggestions attendent trois caractères. Le champ
    // vide, lui, montre le début de la cohorte.
    if (cherche.length > 0 && cherche.length < CARACTERES_AVANT_SUGGESTION) {
      this.resultats.set([]);
      return;
    }

    // Une requête par frappe interrogerait la base à chaque lettre : la recherche part quand la
    // frappe s'arrête, ce qui est aussi le moment où le terme a un sens.
    this.minuterie = setTimeout(() => void this.interroger(cherche), 250);
  }

  /** Une ou deux lettres saisies : trop peu pour chercher. */
  protected readonly tropCourt = computed(() => {
    const longueur = this.terme().trim().length;
    return longueur > 0 && longueur < CARACTERES_AVANT_SUGGESTION;
  });

  protected retenir(usager: UsagerTrouve): void {
    this.choisi.set(usager);
    this.usager.set(usager.usager);
    this.resultats.set([]);
    this.terme.set('');
  }

  protected reprendre(): void {
    this.choisi.set(null);
    this.usager.set('');
  }

  /**
   * Ce qu'on lit sur la ligne : le nom, à défaut l'identifiant abrégé.
   *
   * <p>La cohorte ne rendait que des identifiants techniques. Personne ne reconnaît quelqu'un à
   * « 1111…1111 », et le sélecteur — dont le but est précisément d'éviter la saisie d'un
   * identifiant — n'en présentait pas d'autres. Le nom vient du registre des usagers ; un épisode
   * plus ancien que le registre n'en a pas, et sa ligne reste alors identifiée comme avant.
   */
  protected nommer(usager: UsagerTrouve): string {
    return usager.nomAffichage ?? this.abrege(usager.usager);
  }

  /** Identifiant abrégé : trente-six caractères ne se lisent pas, huit se comparent. */
  protected abrege(identifiant: string): string {
    return identifiant.length > 13 ? `${identifiant.slice(0, 8)}…${identifiant.slice(-4)}` : identifiant;
  }

  private async interroger(terme: string): Promise<void> {
    this.enRecherche.set(true);
    try {
      let parametres = new HttpParams()
        .set('page', 0)
        .set('taille', 10)
        .append('etats', 'ACTIF')
        .append('etats', 'SUSPENDU');

      // Sans terme, on montre le début de la cohorte : un champ vide qui n'affiche rien oblige à
      // deviner quoi taper, alors que l'intervenante reconnaît ses usagers dans une liste.
      if (terme.length > 0) {
        parametres = parametres.set('terme', terme);
      }

      const page = await firstValueFrom(
        this.http.get<Page<UsagerTrouve>>(urlApi('/api/tableau-bord/cohorte'), {
          params: parametres,
        }),
      );
      this.resultats.set(page.elements);
    } catch {
      // L'intercepteur d'erreurs a déjà informé : une liste vide vaut mieux qu'une liste périmée,
      // qui ferait ouvrir une tâche pour le mauvais usager.
      this.resultats.set([]);
    } finally {
      this.enRecherche.set(false);
    }
  }
}
