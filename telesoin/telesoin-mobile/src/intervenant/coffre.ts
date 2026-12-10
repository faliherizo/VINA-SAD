import { Chiffrement, Horloge, StockageBrut, Trousseau } from './ports';

/**
 * Coffre de la tournée (critères 6.8, 16.11 et 23.9 du Devis, ADR-0050).
 *
 * <p>Ce qu'il garde est <strong>minimisé</strong> : le paquet de tournée, la file des saisies, les brouillons de
 * notes en cours (critère 4.5, ADR-0057) et à qui il est; dans son propre espace, la file des mesures de l'usager
 * (ADR-0118). Rien d'autre ne touche l'appareil. Ce qu'il écrit est
 * <strong>chiffré</strong> (AES-GCM) par une clé tirée au premier usage et gardée dans le trousseau du
 * système — jamais à côté des données. Ce qui porte une échéance <strong>expire</strong> : passé
 * `expireA`, l'entrée est effacée à la première lecture, réseau ou non, et ne se relit plus. La
 * déconnexion <strong>efface</strong> tout, clé comprise : sans la clé, une copie du stockage ne se lit
 * plus.
 *
 * <p>Sans trousseau sécurisé ou sans chiffrement, le coffre ne laisse rien sur l'appareil : il garde en
 * mémoire, le temps que l'application reste ouverte, et {@link persistant} le dit à l'écran.
 */

/**
 * `repereDuJour` : les visites du jour telles que le premier paquet du jour les donnait, pour dire à l'intervenante ce
 * qui a changé depuis (US-590, critère 6.5). `reponsesEnAttente` : les réponses aux messages de l'équipe écrites sans
 * réseau (US-592, critère 10.1). `visitesEnCours` : l'heure « sur place » et les interventions cochées de chaque visite
 * (US-593, critère 7.1), échues avec le paquet. `transitionsEnAttente` et `tachesLues` : les changements d'état des
 * tâches demandés sans réseau et la dernière lecture de la file (US-597, critères 5.6 et 6.8). `traceEnAttente` : les
 * positions de la tournée pas encore envoyées, si l'établissement en recueille le tracé (critère 6.6, ADR-0207).
 * Effacés avec le reste.
 */
export type EntreeDuCoffre =
  'paquet' | 'file' | 'brouillons' | 'mesures' | 'proprietaire' | 'repereDuJour' | 'reponsesEnAttente'
  | 'visitesEnCours' | 'transitionsEnAttente' | 'tachesLues' | 'traceEnAttente';

/** Un coffre par usage, chacun avec sa clé : effacer l'un ne touche pas l'autre. */
export type EspaceDuCoffre = 'tournee' | 'mesures';

const ENTREES: readonly EntreeDuCoffre[] = [
  'paquet', 'file', 'brouillons', 'mesures', 'proprietaire', 'repereDuJour', 'reponsesEnAttente', 'visitesEnCours',
  'transitionsEnAttente', 'tachesLues', 'traceEnAttente',
];

interface Enveloppe {
  readonly expireA: string | null;
  readonly donnees: unknown;
}

export interface DependancesDuCoffre {
  readonly trousseau: Trousseau;
  readonly chiffrement: Chiffrement | null;
  readonly stockage: StockageBrut;
  readonly horloge: Horloge;
}

export class CoffreDeTournee {
  private readonly memoire = new Map<EntreeDuCoffre, string>();

  constructor(
    private readonly dependances: DependancesDuCoffre,
    private readonly espace: EspaceDuCoffre = 'tournee',
  ) {}

  /**
   * Donne le coffre à cette personne : celui d'une autre s'efface d'abord. Une session échue ne vide pas le coffre —
   * les saisies qui attendent doivent survivre —, et la personne suivante ne doit ni lire ni envoyer celles d'avant.
   */
  async attribuerA(personne: string): Promise<void> {
    const proprietaire = await this.lire<string>('proprietaire');
    if (proprietaire !== null && proprietaire !== personne) {
      await this.effacerTout();
    }
    await this.ecrire('proprietaire', personne);
  }

  /** Vrai si le coffre écrit sur l'appareil, chiffré; faux s'il garde en mémoire seulement. */
  get persistant(): boolean {
    return this.dependances.trousseau.estSecurise && this.dependances.chiffrement !== null;
  }

  async ecrire(entree: EntreeDuCoffre, donnees: unknown, expireA: string | null = null): Promise<void> {
    const clair = JSON.stringify({ expireA, donnees } satisfies Enveloppe);
    if (!this.persistant) {
      this.memoire.set(entree, clair);
      return;
    }
    const chiffre = await this.chiffrement().chiffrer(await this.cle(), clair);
    await this.dependances.stockage.setItem(this.prefixe() + entree, chiffre);
  }

  /** L'entrée, ou `null` si elle manque, a expiré (elle est alors effacée) ou ne se déchiffre pas. */
  async lire<T>(entree: EntreeDuCoffre): Promise<T | null> {
    const clair = await this.clair(entree);
    if (clair === null) {
      return null;
    }
    const enveloppe = JSON.parse(clair) as Enveloppe;
    if (enveloppe.expireA !== null && this.dependances.horloge().getTime() >= Date.parse(enveloppe.expireA)) {
      await this.effacer(entree);
      return null;
    }
    return enveloppe.donnees as T;
  }

  async effacer(entree: EntreeDuCoffre): Promise<void> {
    this.memoire.delete(entree);
    await this.dependances.stockage.removeItem(this.prefixe() + entree);
  }

  /** À la déconnexion : les données, puis la clé qui les ouvrait. */
  async effacerTout(): Promise<void> {
    for (const entree of ENTREES) {
      await this.effacer(entree);
    }
    await this.dependances.trousseau.effacer(this.cleDeChiffrement());
  }

  private async clair(entree: EntreeDuCoffre): Promise<string | null> {
    if (!this.persistant) {
      return this.memoire.get(entree) ?? null;
    }
    const chiffre = await this.dependances.stockage.getItem(this.prefixe() + entree);
    const cle = await this.dependances.trousseau.lire(this.cleDeChiffrement());
    if (chiffre === null || cle === null) {
      return null;
    }
    try {
      return await this.chiffrement().dechiffrer(cle, chiffre);
    } catch {
      // Altéré, ou chiffré par une clé effacée depuis : illisible, donc retiré.
      await this.effacer(entree);
      return null;
    }
  }

  private async cle(): Promise<string> {
    const existante = await this.dependances.trousseau.lire(this.cleDeChiffrement());
    if (existante !== null) {
      return existante;
    }
    const nouvelle = await this.chiffrement().genererCle();
    await this.dependances.trousseau.ecrire(this.cleDeChiffrement(), nouvelle);
    return nouvelle;
  }

  private prefixe() {
    return `telesoin.${this.espace}.`;
  }

  private cleDeChiffrement() {
    return `${this.prefixe()}cle`;
  }

  private chiffrement() {
    return this.dependances.chiffrement as Chiffrement;
  }
}
