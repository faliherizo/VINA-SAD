import { ContenuDeNote, SignatureDeNote } from './contrats';
import { Condenseur, Horloge } from './ports';

/**
 * Signature d'une note sur l'appareil, hors ligne (addenda 1 Q24; critères 4.8, 6.8 et 6.9 du Devis; ADR-0171).
 *
 * <p>Signer fige trois choses : le compte de la personne (celui que nomme le paquet de tournée), l'instant de
 * l'horloge de l'appareil, et l'empreinte SHA-256 du <strong>contenu canonique</strong> — ces deux premiers éléments
 * compris. Le serveur recalcule la même empreinte à la réception et refuse le lot si elle diffère : la forme est
 * donc celle du serveur, ligne pour ligne (`NoteSigneeHorsLigne.contenuCanonique`), instants en millisecondes
 * depuis l'époque, texte de la note en dernier.
 *
 * <p>L'horloge de l'appareil n'est pas sûre : son instant est déclaré tel quel, et le serveur le borne (ni dans son
 * avenir, ni avant l'intervention, à cinq minutes près) puis garde à côté son propre instant de réception.
 */

/** Première ligne du contenu canonique; elle change avec la forme, jamais la forme sans elle. */
export const FORME_DU_CONTENU = 'telesoin/note-hors-ligne/v1';

export class SignatureImpossible extends Error {
  constructor() {
    super('La tournée ne nomme pas la personne connectée : retéléchargez-la pour signer la note.');
    this.name = 'SignatureImpossible';
  }
}

/** Le texte dont l'empreinte est signée; `signeeA` et `realiseeA` en ISO 8601. */
export function contenuCanonique(occurrence: string, note: ContenuDeNote, signataire: string, signeeA: string): string {
  return [
    FORME_DU_CONTENU,
    `occurrence=${occurrence.toLowerCase()}`,
    `type=${note.type.toLowerCase()}`,
    `dureeMinutes=${note.dureeMinutes}`,
    `realiseeA=${Date.parse(note.realiseeA)}`,
    `signataire=${signataire}`,
    `signeeA=${Date.parse(signeeA)}`,
    `resume=${note.resume}`,
  ].join('\n');
}

export class SignataireHorsLigne {
  constructor(
    private readonly condenser: Condenseur,
    private readonly horloge: Horloge,
  ) {}

  /**
   * La note signée par cette personne, maintenant. Le texte n'est plus modifiable ensuite : le modifier ferait
   * refuser la note au serveur.
   */
  async signer(occurrence: string, note: ContenuDeNote, signataire: string): Promise<ContenuDeNote> {
    if (signataire.trim().length === 0) {
      throw new SignatureImpossible();
    }
    const signeeA = this.horloge().toISOString();
    const signature: SignatureDeNote = {
      signataire,
      signeeA,
      empreinte: await this.condenser(contenuCanonique(occurrence, note, signataire, signeeA)),
    };
    return { ...note, signature };
  }
}
