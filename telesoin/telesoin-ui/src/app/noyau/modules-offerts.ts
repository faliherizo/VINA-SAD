import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from './configuration';

/**
 * Ce que l'interface sait des modules de l'établissement.
 *
 * <p>Quatre états, parce que deux ne suffisent pas : « en cours » n'est pas « inconnu ». Pendant le
 * chargement, une sous-partie attend — l'afficher déclencherait l'appel qu'il s'agit d'éviter. Après
 * une panne, elle s'affiche comme avant : l'API refuse ce qu'elle doit refuser.
 */
export type EtatDesModules =
  | { readonly sorte: 'non-demande' }
  | { readonly sorte: 'en-cours' }
  | { readonly sorte: 'connu'; readonly offerts: ReadonlySet<string> }
  | { readonly sorte: 'inconnu' };

/**
 * Faut-il afficher une sous-partie qui relève de ce module (FONC-T06) ?
 *
 * <p>{@code true} : elle s'affiche — module offert, ou offre inconnue (panne, réponse non
 * demandée). {@code false} : elle est absente, comme l'entrée du menu d'un module éteint.
 * {@code null} : pas encore — la réponse est en route, et l'appel de la sous-partie attend.
 */
export function sousPartieAMontrer(etat: EtatDesModules, module: string): boolean | null {
  switch (etat.sorte) {
    case 'en-cours':
      return null;
    case 'connu':
      return etat.offerts.has(module);
    default:
      return true;
  }
}

function estUneListeDeCles(valeur: unknown): valeur is readonly string[] {
  return Array.isArray(valeur) && valeur.every((cle) => typeof cle === 'string');
}

/**
 * Modules offerts à l'établissement de la personne connectée (FONC-T06).
 *
 * <p>Distinct des écrans ouverts : un module peut n'avoir aucun écran à lui — l'assistance IA vit
 * dans l'espace de l'usager, le contenu éducatif dans le dossier —, et la navigation n'en dit donc
 * rien. Le serveur décide, avec la règle de la garde des modules; l'interface ne fait que retirer
 * ce que l'API refuserait.
 *
 * <p>Même principe que les écrans ouverts : une panne ne masque rien. Retirer l'assistant ou la
 * messagerie parce qu'une requête a échoué transformerait une panne passagère en fonction perdue.
 */
@Injectable({ providedIn: 'root' })
export class ModulesOfferts {
  private readonly http = inject(HttpClient);
  private readonly etat = signal<EtatDesModules>({ sorte: 'non-demande' });
  private chargement: Promise<void> | null = null;
  private identite: string | null = null;
  /** Numéro de la demande en cours : la réponse d'une demande abandonnée ne fait plus foi. */
  private generation = 0;

  /** Décision d'affichage d'une sous-partie de ce module; voir {@link sousPartieAMontrer}. */
  aMontrer(module: string): boolean | null {
    return sousPartieAMontrer(this.etat(), module);
  }

  /** Charge l'offre une fois par session; les appels concurrents attendent la même requête. */
  charger(): Promise<void> {
    if (this.chargement === null) {
      const demande = ++this.generation;
      this.etat.set({ sorte: 'en-cours' });
      this.chargement = firstValueFrom(
        this.http.get<unknown>(urlApi('/api/navigation/modules')),
      ).then(
        (modules) => {
          // Partie avant un changement de personne, elle décrirait l'établissement précédent.
          if (demande !== this.generation) {
            return;
          }
          // Une réponse qui n'est pas une liste de clés (serveur plus ancien, mandataire qui
          // répond à sa place) ne doit rien masquer : elle vaut une offre inconnue.
          this.etat.set(
            estUneListeDeCles(modules)
              ? { sorte: 'connu', offerts: new Set(modules) }
              : { sorte: 'inconnu' },
          );
        },
        () => {
          if (demande !== this.generation) {
            return;
          }
          this.etat.set({ sorte: 'inconnu' });
          this.chargement = null;
        },
      );
    }
    return this.chargement;
  }

  /**
   * Suit l'identité connectée : l'offre est oubliée à la déconnexion ou au changement de personne
   * — celle d'un établissement ne doit pas servir au suivant sur le même poste.
   *
   * <p>À la connexion, rien n'est oublié : une sous-partie a pu demander l'offre avant que la
   * coquille n'apprenne l'identité, et l'effacer la ferait apparaître, le temps d'un appel refusé.
   */
  suivre(identifiant: string | null): void {
    if (identifiant === this.identite) {
      return;
    }
    const precedente = this.identite;
    this.identite = identifiant;
    if (precedente !== null) {
      this.generation++;
      this.etat.set({ sorte: 'non-demande' });
      this.chargement = null;
    }
    if (identifiant !== null) {
      void this.charger();
    }
  }
}
