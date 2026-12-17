import { Injectable } from '@angular/core';

/**
 * Les vidéos des exigences fonctionnelles, telles que l'assemblage les a produites (ADR-0147, US-546).
 *
 * <p>Le manifeste est écrit par `outils/assembler-videos-des-exigences.mjs` à côté des vidéos, dans un dossier
 * jamais versionné : il dit quels cas ont été filmés et ont réussi, lesquels ont été exclus, et où trouver chaque
 * fichier. La vitrine n'invente rien : sans manifeste, elle dit qu'aucune vidéo n'est disponible.
 */

/** Un fichier vidéo, ses encodages et sa vignette, en chemins relatifs à {@link Manifeste.base}. */
export interface Video {
  readonly mp4: string;
  /** Absent des films narrés de la campagne OVH, livrés en MP4 seulement. */
  readonly webm?: string;
  readonly poster: string;
  /** En secondes, à vitesse réelle. */
  readonly duree: number;
  /** Présent quand le film est la démonstration par profil (US-628) : ses actes, décrits à côté du film. */
  readonly actes?: readonly ActeDuFilm[];
}

/** Une diapositive de la démonstration par profil : une exigence montrée, et ce que la voix en dit. */
export interface ChapitreDuFilm {
  readonly id: string;
  readonly titre: string;
  readonly criteres: readonly string[];
  /** En secondes, depuis le début du film. */
  readonly debut: number;
  readonly description: string;
}

/** Un acte de la démonstration : un profil, de sa connexion à sa dernière diapositive. */
export interface ActeDuFilm {
  readonly titre: string;
  /** En secondes, depuis le début du film. */
  readonly debut: number;
  readonly chapitres: readonly ChapitreDuFilm[];
}

/** Ce qui est advenu du cas à l'enregistrement. */
export type ResultatDuCas = 'reussi' | 'echoue' | 'non-filme' | 'non-applicable';

export interface CasFilme {
  readonly id: string;
  readonly titre: string;
  readonly resultat: ResultatDuCas;
  /** Motif de non-applicabilité, repris des données de la campagne. */
  readonly motif?: string;
  /** Ce que la narration dit du cas, écrit à côté de la vidéo (WCAG 1.2.3) — présent pour la campagne OVH. */
  readonly description?: string;
  readonly video?: Video;
}

export interface CritereFilme {
  readonly id: string;
  readonly titre: string;
  readonly statut: 'implementee' | 'partielle';
  readonly section: number;
  readonly titreDeLaSection: string;
  readonly video: Video | null;
  readonly cas: readonly CasFilme[];
}

export interface Totaux {
  readonly criteres: number;
  readonly cas: number;
  readonly applicables: number;
  readonly reussis: number;
  readonly echoues: number;
  readonly nonFilmes: number;
  readonly nonApplicables: number;
  readonly dureeDuFilm: number;
}

export interface Manifeste {
  readonly version: 1;
  /** Adresse des fichiers quand un stockage les sert; vide, ils sont à côté du manifeste. */
  readonly base: string;
  readonly totaux: Totaux;
  readonly film: Video | null;
  readonly criteres: readonly CritereFilme[];
}

/** Dossier servi par l'interface, celui où l'assemblage écrit par défaut. */
export const DOSSIER_DES_VIDEOS = 'assets/videos-des-exigences/';

/** L'adresse d'un fichier du manifeste : relative au dossier servi, ou au stockage que le manifeste désigne. */
export function adresseDuFichier(manifeste: Manifeste, chemin: string): string {
  return `${manifeste.base || DOSSIER_DES_VIDEOS}${chemin}`;
}

function estUnManifeste(valeur: unknown): valeur is Manifeste {
  const candidat = valeur as Partial<Manifeste> | null;
  return candidat?.version === 1 && Array.isArray(candidat.criteres) && typeof candidat.totaux === 'object';
}

/** Lit le manifeste; absent, illisible ou d'une autre version, il ne vaut rien — et l'écran le dit. */
@Injectable({ providedIn: 'root' })
export class VideosDesExigences {
  async lire(): Promise<Manifeste | null> {
    try {
      const reponse = await fetch(`${DOSSIER_DES_VIDEOS}manifeste.json`, { cache: 'no-store' });
      if (!reponse.ok) {
        return null;
      }
      const contenu: unknown = await reponse.json();
      return estUnManifeste(contenu) ? contenu : null;
    } catch {
      return null;
    }
  }
}
