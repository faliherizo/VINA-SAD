import { Injectable, inject, signal } from '@angular/core';

import { SignalDesCompteurs } from './signal-des-compteurs';

/**
 * Le signal qu'une lecture vient d'être consignée.
 *
 * <p>Le fil d'un usager vit dans son écran, la pastille des non-lus dans l'en-tête : sans ce relais, la pastille
 * attendait le relevé suivant — jusqu'à une minute — pour constater qu'un message ouvert avait été lu. Une pastille
 * qui persiste après lecture cesse d'être crue.
 */
@Injectable({ providedIn: 'root' })
export class LecturesDesMessages {
  private readonly compte = signal(0);
  private readonly ailleurs = inject(SignalDesCompteurs);

  /** Change à chaque lecture consignée; qui tient un compte de non-lus le relève alors. */
  readonly consignees = this.compte.asReadonly();

  signaler(): void {
    this.compte.update((nombre) => nombre + 1);
    // Les autres onglets de la personne relisent aussi leur pastille (US-632).
    this.ailleurs.signaler();
  }
}
