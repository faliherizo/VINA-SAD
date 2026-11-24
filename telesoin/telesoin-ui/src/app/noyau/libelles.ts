import { HttpClient, HttpContext, HttpHeaders } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from './configuration';
import { SANS_ANNONCE } from './intercepteurs';

/** Paramètre d'interpolation d'un libellé : {@code {{nom}}}, espaces tolérés. */
const PARAMETRE = /\{\{\s*([A-Za-z]\w*)\s*\}\}/g;

/** Substitue à chaque {@code {{nom}}} sa valeur; un paramètre sans valeur reste tel quel. */
export function interpoler(texte: string, parametres: Readonly<Record<string, string>>): string {
  return texte.replace(PARAMETRE, (trouve, nom: string) => parametres[nom] ?? trouve);
}

/**
 * Libellés de l'interface que l'établissement a pu renommer (critère 1.2, ADR-0087).
 *
 * <p>Le serveur rend, pour l'établissement de la personne connectée et dans la langue de la page,
 * chaque libellé tel qu'il s'affiche : la surcharge de l'établissement, sinon la valeur livrée. Ils
 * sont lus à chaque connexion, et relus après une modification : une surcharge s'applique sans
 * redémarrage.
 *
 * <p>Tant qu'ils ne sont pas connus — avant la connexion, ou si le serveur ne répond pas —, l'écran
 * montre le libellé livré qu'il porte lui-même : une panne de cette lecture ne vide aucun menu.
 */
@Injectable({ providedIn: 'root' })
export class LibellesDeLInterface {
  private readonly http = inject(HttpClient);
  private readonly effectifs = signal<Readonly<Record<string, string>>>({});

  /**
   * Le libellé qui s'affiche pour cette clé.
   *
   * @param repli la valeur livrée, que l'écran porte, montrée tant que le serveur n'a rien dit
   */
  libelle(cle: string, repli: string, parametres: Readonly<Record<string, string>> = {}): string {
    return interpoler(this.effectifs()[cle] ?? repli, parametres);
  }

  /** Lit les libellés effectifs; en cas d'échec, garde ceux qu'elle avait. */
  async charger(): Promise<void> {
    try {
      this.effectifs.set(
        await firstValueFrom(
          this.http.get<Record<string, string>>(urlApi('/api/interface/libelles'), {
            headers: new HttpHeaders({ 'Accept-Language': document.documentElement.lang || 'fr' }),
            context: new HttpContext().set(SANS_ANNONCE, true),
          }),
        ),
      );
    } catch {
      // Les libellés livrés restent affichés : voir la documentation de la classe.
    }
  }

  /** À la déconnexion : les libellés d'un établissement ne servent pas au suivant. */
  oublier(): void {
    this.effectifs.set({});
  }
}
