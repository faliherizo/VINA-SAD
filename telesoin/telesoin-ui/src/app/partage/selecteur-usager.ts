import { HttpClient, HttpParams } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, input, model, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../noyau/configuration';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_SELECTEUR_USAGER } from './libelles-selecteur-usager';
import { ChampAutocompletion, Suggestion } from './champ-autocompletion';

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
 *
 * <p>La recherche passe par la combobox partagée (`ts-champ-autocompletion`, US-635, ADR-0239) : dès trois
 * caractères, au clavier comme à la souris, avec le nombre de suggestions annoncé. Le serveur tient le même seuil et
 * ne rend que dix usagers de la portée de la personne.
 */
@Component({
  selector: 'ts-selecteur-usager',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ChampAutocompletion],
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
      <ts-champ-autocompletion
        [identifiant]="identifiant()"
        [intitule]="intitule() ?? t('ecran.selecteur-usager.usager')"
        [aide]="t('ecran.selecteur-usager.cherchez-parmi-les-usagers-que-vous-suivez')"
        [rechercher]="chercher"
        (choisie)="retenir($event)"
      />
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

    .choisi__details {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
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
  /** Deux sélecteurs sur un même écran ne partagent pas leurs identifiants de champ, de liste et d'état. */
  readonly identifiant = input('selecteur-usager');

  private readonly http = inject(HttpClient);

  protected readonly choisi = signal<UsagerTrouve | null>(null);
  /**
   * Les usagers déjà proposés, par identifiant : la suggestion ne porte que la valeur et les libellés. On les cumule
   * plutôt que de remplacer : une réponse lente, que la combobox écarte, ne doit pas effacer la liste affichée.
   */
  private readonly trouves = new Map<string, UsagerTrouve>();

  /** Les suggestions de la combobox : dix usagers suivis au plus, dès trois caractères (seuil tenu au serveur). */
  protected readonly chercher = async (saisie: string): Promise<readonly Suggestion[]> => {
    const usagers = await firstValueFrom(
      this.http.get<readonly UsagerTrouve[]>(urlApi('/api/tableau-bord/cohorte/suggestions'), {
        params: new HttpParams().set('saisie', saisie),
      }),
    );
    usagers.forEach((usager) => this.trouves.set(usager.usager, usager));
    return usagers.map((usager) => ({
      valeur: usager.usager,
      libelle: this.nommer(usager),
      details: this.t('ecran.selecteur-usager.jour', {
        codeProtocole: usager.codeProtocole,
        libelleEtat: usager.libelleEtat,
        joursDeSuivi: usager.joursDeSuivi,
      }),
    }));
  };

  protected retenir(suggestion: Suggestion): void {
    this.choisi.set(this.trouves.get(suggestion.valeur) ?? null);
    this.usager.set(suggestion.valeur);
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
}
