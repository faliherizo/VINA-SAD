import { ReponseDeSynchronisation, SaisieDeTerrain } from './contrats';
import { FileDeSaisies } from './file-de-saisies';

/**
 * Synchronisation de la file au retour du réseau (critère 6.9 du Devis, ADR-0050).
 *
 * <p>Les lots partent dans l'ordre de la saisie. Un échec de réseau — le « mode avion » — arrête la
 * tentative sans rien perdre : tout reste en attente pour la suivante. Une réponse ne retire de la file
 * que ce qu'elle nomme. Renvoyer un lot déjà reçu est sans effet au serveur : l'identifiant client le
 * rend idempotent, et la réponse dit alors l'issue de la première réception.
 *
 * <p>Un 409 signale un identifiant déjà employé pour une autre saisie : le lot est alors renvoyé saisie
 * par saisie, et seule celle qui le provoque reçoit un nouvel identifiant.
 */

export type EnvoiDeLot = (saisies: readonly SaisieDeTerrain[]) => Promise<ReponseDeSynchronisation>;

export interface BilanDeSynchronisation {
  readonly envoyees: number;
  readonly enConflit: number;
  readonly refusees: number;
  readonly restantes: number;
  /** Vrai si le réseau a manqué : la file repartira à la prochaine tentative. */
  readonly horsLigne: boolean;
  /** Code HTTP d'un refus qui a interrompu l'envoi (400, 403, 422, 5xx…), s'il y en a eu un. */
  readonly refusDuServeur: number | null;
}

const CONFLIT_D_IDENTIFIANT = 409;

/** Code HTTP porté par l'erreur, ou `null` si elle vient du réseau. */
export function statutDe(erreur: unknown): number | null {
  const statut = (erreur as { statut?: unknown } | null)?.statut;
  return typeof statut === 'number' ? statut : null;
}

export class Synchroniseur {
  private enCours: Promise<BilanDeSynchronisation> | null = null;

  constructor(
    private readonly file: FileDeSaisies,
    private readonly envoyer: EnvoiDeLot,
  ) {}

  /** Une seule synchronisation à la fois : un second appel attend la première. */
  synchroniser(): Promise<BilanDeSynchronisation> {
    if (!this.enCours) {
      this.enCours = this.executer().finally(() => {
        this.enCours = null;
      });
    }
    return this.enCours;
  }

  private async executer(): Promise<BilanDeSynchronisation> {
    const compte = { envoyees: 0, enConflit: 0, refusees: 0 };
    let horsLigne = false;
    let refusDuServeur: number | null = null;
    for (const lot of await this.file.lots()) {
      const issue = await this.envoyerLeLot(lot, compte);
      if (issue !== null) {
        horsLigne = issue === 'reseau';
        refusDuServeur = issue === 'reseau' ? null : issue;
        break;
      }
    }
    return { ...compte, restantes: (await this.file.enAttente()).length, horsLigne, refusDuServeur };
  }

  /** `null` si le lot est passé; `'reseau'` ou le code du refus sinon. */
  private async envoyerLeLot(
    lot: readonly SaisieDeTerrain[],
    compte: { envoyees: number; enConflit: number; refusees: number },
  ): Promise<'reseau' | number | null> {
    try {
      const reponse = await this.envoyer(lot);
      await this.file.accuser(reponse.resultats);
      for (const resultat of reponse.resultats) {
        if (resultat.issue === 'APPLIQUEE') compte.envoyees += 1;
        else if (resultat.issue === 'EN_CONFLIT') compte.enConflit += 1;
        else compte.refusees += 1;
      }
      return null;
    } catch (erreur) {
      const statut = statutDe(erreur);
      if (statut === CONFLIT_D_IDENTIFIANT && lot.length > 1) {
        return this.uneParUne(lot, compte);
      }
      if (statut === CONFLIT_D_IDENTIFIANT) {
        await this.file.renouveler(lot[0]!.identifiantClient);
        return null;
      }
      return statut ?? 'reseau';
    }
  }

  private async uneParUne(
    lot: readonly SaisieDeTerrain[],
    compte: { envoyees: number; enConflit: number; refusees: number },
  ): Promise<'reseau' | number | null> {
    for (const saisie of lot) {
      const issue = await this.envoyerLeLot([saisie], compte);
      if (issue !== null) {
        return issue;
      }
    }
    return null;
  }
}
