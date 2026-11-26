import { CoffreDeTournee } from '../intervenant/coffre';
import { Horloge, StockageBrut } from '../intervenant/ports';
import type { MesureEnAttente, Parametre } from '../services/contrats';

/**
 * File des mesures de l'usager, au coffre chiffré de l'appareil (critères 16.11 et 23.9 du Devis, ADR-0118).
 *
 * <p>Une mesure prise hors réseau garde son heure de prise et part au retour de la connexion. La file était écrite en
 * clair; elle est désormais chiffrée, et ce qu'une version antérieure a laissé en clair y est versé puis effacé à la
 * première lecture. Sans trousseau, le coffre garde en mémoire seulement : rien ne touche l'appareil.
 *
 * <p>Les opérations se suivent : deux mesures prises coup sur coup ne s'écrasent pas.
 */

const ANCIENNE_CLE = 'telesoin.file-envoi';
/** Refus du serveur (hors réseau absent) après lesquels une mesure est abandonnée. */
export const TENTATIVES_MAXIMUM = 50;

export class FileDesMesures {
  private suite: Promise<unknown> = Promise.resolve();

  constructor(
    private readonly coffre: CoffreDeTournee,
    private readonly ancienStockage: StockageBrut,
    private readonly horloge: Horloge,
  ) {}

  lire(): Promise<readonly MesureEnAttente[]> {
    return this.enSuite(() => this.contenu());
  }

  mettreEnAttente(usager: string, parametre: Parametre, valeur: number, priseA: Date | null = null)
    : Promise<MesureEnAttente> {
    const instant = priseA ?? this.horloge();
    const mesure: MesureEnAttente = {
      // Le dossier entre dans la clé : deux personnes suivies depuis le même appareil peuvent prendre la même mesure
      // à la même seconde, et l'une écraserait l'autre.
      identifiantLocal: `${usager}-${instant.getTime()}-${parametre}`,
      usager,
      parametre,
      valeur,
      priseA: instant.toISOString(),
      tentatives: 0,
    };
    return this.enSuite(async () => {
      const file = await this.contenu();
      await this.ecrire([...file.filter((autre) => autre.identifiantLocal !== mesure.identifiantLocal), mesure]);
      return mesure;
    });
  }

  retirer(identifiantLocal: string): Promise<void> {
    return this.transformer((file) => file.filter((mesure) => mesure.identifiantLocal !== identifiantLocal));
  }

  /** Le dossier n'existe plus au serveur : tout ce qui l'attendait s'efface avec lui (Contrat 10.23.06). */
  oublierLeDossier(usager: string): Promise<void> {
    return this.transformer((file) => file.filter((mesure) => mesure.usager !== usager));
  }

  compterUnRefus(identifiantLocal: string): Promise<void> {
    return this.transformer((file) => file
      .map((mesure) => mesure.identifiantLocal === identifiantLocal
        ? { ...mesure, tentatives: mesure.tentatives + 1 } : mesure)
      .filter((mesure) => mesure.tentatives < TENTATIVES_MAXIMUM));
  }

  private transformer(changer: (file: readonly MesureEnAttente[]) => readonly MesureEnAttente[]): Promise<void> {
    return this.enSuite(async () => this.ecrire(changer(await this.contenu())));
  }

  private async contenu(): Promise<readonly MesureEnAttente[]> {
    const anciennes = await this.anciennes();
    const gardees = (await this.coffre.lire<readonly MesureEnAttente[]>('mesures')) ?? [];
    if (anciennes === null) {
      return gardees;
    }
    const connues = new Set(gardees.map((mesure) => mesure.identifiantLocal));
    const file = [...anciennes.filter((mesure) => !connues.has(mesure.identifiantLocal)), ...gardees];
    // Au coffre d'abord : l'ancienne file ne s'efface qu'une fois son contenu chiffré.
    await this.ecrire(file);
    await this.ancienStockage.removeItem(ANCIENNE_CLE);
    return file;
  }

  /** La file laissée en clair par une version antérieure; `null` s'il n'y en a pas. */
  private async anciennes(): Promise<readonly MesureEnAttente[] | null> {
    const brut = await this.ancienStockage.getItem(ANCIENNE_CLE);
    if (brut === null) {
      return null;
    }
    try {
      // Une mesure sans dossier vient d'une version plus ancienne encore : l'attribuer serait un pari sur l'identité
      // d'une personne.
      return (JSON.parse(brut) as MesureEnAttente[])
        .filter((mesure) => typeof mesure.usager === 'string' && mesure.usager.length > 0);
    } catch {
      return [];
    }
  }

  private ecrire(file: readonly MesureEnAttente[]): Promise<void> {
    return file.length === 0 ? this.coffre.effacer('mesures') : this.coffre.ecrire('mesures', file);
  }

  private enSuite<T>(operation: () => Promise<T>): Promise<T> {
    const resultat = this.suite.then(operation, operation);
    this.suite = resultat.catch(() => undefined);
    return resultat;
  }
}

export type SuiteDeLEnvoi = 'retirer' | 'oublier-le-dossier' | 'compter' | 'garder';

/**
 * Ce que devient une mesure après une tentative. `null` désigne le réseau absent : la mesure attend, sans limite de
 * tentatives — un territoire sans réseau ne doit pas la faire abandonner. Une session à rouvrir (401) ou un serveur qui
 * demande d'attendre (408, 429) ne dit rien de la mesure : elle attend aussi.
 */
export function suiteDeLEnvoi(statut: number | null): SuiteDeLEnvoi {
  if (statut === null || statut === 401 || statut === 408 || statut === 429) {
    return 'garder';
  }
  if (statut === 404 || statut === 410) {
    return 'oublier-le-dossier';
  }
  // 403 : jeton anti-rejeu périmé ou accès retiré — on compte, sans conclure au premier refus.
  return statut === 403 || statut >= 500 ? 'compter' : 'retirer';
}
