import { Injectable } from '@angular/core';

/**
 * L'annonce d'un geste qui change d'adresse (créer un groupe, le quitter), remise à l'écran d'arrivée.
 *
 * <p>`/echanges` et `/echanges/:fil` sont deux routes : passer de l'une à l'autre recrée l'écran, et l'annonce posée
 * avant la navigation disparaissait avec l'ancien — « Groupe créé. » ou « Vous avez quitté le groupe. » n'étaient
 * jamais dits (WCAG 2.2, 4.1.3, messages d'état). Elle est donc déposée ici, et l'écran qui ouvre le fil la prend une
 * fois : rien ne se rejoue à la navigation suivante.
 */
@Injectable({ providedIn: 'root' })
export class AnnonceDuGeste {
  private enAttente: string | undefined;

  /** Dépose l'annonce du geste en cours, ou efface la précédente quand le geste n'en a pas. */
  deposer(annonce: string | undefined): void {
    this.enAttente = annonce;
  }

  /** L'annonce déposée, une seule fois. */
  prendre(): string | undefined {
    const annonce = this.enAttente;
    this.enAttente = undefined;
    return annonce;
  }
}
