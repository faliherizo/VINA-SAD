import { CoffreDeTournee } from './coffre';
import { Horloge } from './ports';

/**
 * Brouillons des notes de terrain (critère 4.5 du Devis, ADR-0057) : le texte en cours d'une note, visite par
 * visite, gardé au coffre de la tournée pour qu'une fermeture de l'application ou une coupure ne le perde pas.
 *
 * <p>Le brouillon suit les règles du coffre, sans exception : <strong>chiffré</strong> sur l'appareil quand le
 * trousseau du système et le chiffrement sont là, en mémoire seulement sinon — jamais en clair. Il
 * <strong>expire</strong> avec le paquet de la tournée : un renseignement de santé ne survit pas sur l'appareil
 * au paquet qui l'a fait naître. Il s'efface quand la note part en file, et à la déconnexion avec tout le coffre.
 *
 * <p>Le brouillon de l'appareil ne monte pas au serveur : seule la note mise en file part, à la synchronisation.
 */

/** Ce que la saisie d'une note de terrain contient, tel que l'écran le tient. */
export interface SaisieDeNote {
  readonly type: string | null;
  readonly texte: string;
  readonly duree: string;
}

/** Un brouillon gardé, avec l'instant de sa dernière écriture. */
export interface BrouillonDeTerrain extends SaisieDeNote {
  readonly modifieA: string;
}

type Brouillons = Readonly<Record<string, BrouillonDeTerrain>>;

export class BrouillonsDeTerrain {
  constructor(
    private readonly coffre: CoffreDeTournee,
    private readonly horloge: Horloge,
  ) {}

  /** Vrai si le brouillon survit à la fermeture de l'application (chiffré); faux s'il reste en mémoire. */
  get persistants(): boolean {
    return this.coffre.persistant;
  }

  async lire(occurrence: string): Promise<BrouillonDeTerrain | null> {
    return (await this.tous())[occurrence] ?? null;
  }

  /**
   * Garde la saisie de cette visite jusqu'à {@code expireA} (l'échéance du paquet). Une saisie vide — ni type,
   * ni texte — efface le brouillon plutôt que de garder une coquille.
   */
  async garder(occurrence: string, saisie: SaisieDeNote, expireA: string | null): Promise<void> {
    if (saisie.type === null && saisie.texte.trim().length === 0) {
      await this.oublier(occurrence, expireA);
      return;
    }
    const brouillon: BrouillonDeTerrain = { ...saisie, modifieA: this.horloge().toISOString() };
    await this.coffre.ecrire('brouillons', { ...(await this.tous()), [occurrence]: brouillon }, expireA);
  }

  /**
   * La note est partie en file, ou la saisie est vidée : le brouillon n'a plus à rester. Les autres sont
   * réécrits avec l'échéance du paquet, que le coffre ne rend pas à la lecture.
   */
  async oublier(occurrence: string, expireA: string | null): Promise<void> {
    const restants = { ...(await this.tous()) };
    if (!(occurrence in restants)) {
      return;
    }
    delete restants[occurrence];
    if (Object.keys(restants).length === 0) {
      await this.coffre.effacer('brouillons');
      return;
    }
    await this.coffre.ecrire('brouillons', restants, expireA);
  }

  private async tous(): Promise<Brouillons> {
    return (await this.coffre.lire<Brouillons>('brouillons')) ?? {};
  }
}
