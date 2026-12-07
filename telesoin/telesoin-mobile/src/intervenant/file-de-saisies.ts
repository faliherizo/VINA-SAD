import { CoffreDeTournee } from './coffre';
import {
  ContenuDeConfirmation,
  ContenuDeFormulaire,
  ContenuDeNote,
  NatureDeSaisie,
  ResultatDeSaisie,
  SaisieDeTerrain,
  VisiteDeTournee,
} from './contrats';
import { GenerateurDIdentifiant, Horloge } from './ports';

/**
 * File des saisies faites hors ligne par l'intervenant (critères 6.8 et 6.9 du Devis, ADR-0050).
 *
 * <p>Une saisie entre dans la file <strong>avant</strong> toute tentative d'envoi, avec l'identifiant
 * client tiré à cet instant : c'est lui que le serveur reconnaît si le lot repart deux fois. Elle quitte
 * la file dès l'accusé du serveur — appliquée, en conflit (le serveur la garde alors pour la
 * réconciliation) ou refusée. Ne reste ensuite qu'une trace, sans contenu, pour que l'écran dise ce
 * qu'il en est advenu.
 */

export type EtatDeSaisie = 'en-attente' | 'envoyee' | 'en-conflit' | 'refusee';

/** Ce que l'écran montre d'une saisie : son état, jamais son contenu. */
export interface TraceDeSaisie {
  readonly identifiantClient: string;
  readonly nature: NatureDeSaisie;
  readonly occurrence: string;
  readonly etat: EtatDeSaisie;
  readonly motif: string | null;
  readonly tache: string | null;
  /** Vrai pour une note signée sur l'appareil (ADR-0171); absent sinon. */
  readonly signee?: true;
}

interface ContenuDeLaFile {
  readonly enAttente: readonly SaisieDeTerrain[];
  readonly traces: readonly TraceDeSaisie[];
}

/** Un lot, au plus, par requête : la borne du serveur. */
export const TAILLE_DU_LOT = 100;
/** Saisies en attente au plus : au-delà, l'appareil refuse d'en prendre d'autres plutôt que d'enfler. */
export const MAXIMUM_EN_ATTENTE = 500;
/** Traces gardées pour l'affichage, les plus récentes. */
export const MAXIMUM_DE_TRACES = 200;

const ETAT_DE_L_ISSUE: Readonly<Record<ResultatDeSaisie['issue'], EtatDeSaisie>> = {
  APPLIQUEE: 'envoyee',
  EN_CONFLIT: 'en-conflit',
  REFUSEE: 'refusee',
};

export class FilePleine extends Error {
  constructor() {
    super(`La file compte déjà ${MAXIMUM_EN_ATTENTE} saisies en attente : synchronisez avant d'en ajouter.`);
    this.name = 'FilePleine';
  }
}

export class FileDeSaisies {
  constructor(
    private readonly coffre: CoffreDeTournee,
    private readonly generer: GenerateurDIdentifiant,
    private readonly horloge: Horloge,
  ) {}

  confirmer(visite: VisiteDeTournee, confirmation: ContenuDeConfirmation): Promise<TraceDeSaisie> {
    return this.ajouter(visite, 'CONFIRMATION_DE_SERVICE', { confirmation });
  }

  noter(visite: VisiteDeTournee, note: ContenuDeNote): Promise<TraceDeSaisie> {
    return this.ajouter(visite, 'NOTE_D_INTERVENTION', { note });
  }

  remplir(visite: VisiteDeTournee, formulaire: ContenuDeFormulaire): Promise<TraceDeSaisie> {
    return this.ajouter(visite, 'FORMULAIRE', { formulaire });
  }

  async enAttente(): Promise<readonly SaisieDeTerrain[]> {
    return (await this.contenu()).enAttente;
  }

  /** Les saisies en attente, découpées en lots acceptables par le serveur. */
  async lots(): Promise<readonly (readonly SaisieDeTerrain[])[]> {
    const attente = await this.enAttente();
    const lots: SaisieDeTerrain[][] = [];
    for (let debut = 0; debut < attente.length; debut += TAILLE_DU_LOT) {
      lots.push(attente.slice(debut, debut + TAILLE_DU_LOT));
    }
    return lots;
  }

  /** Les traces, les plus récentes d'abord, saisies en attente comprises. */
  async etats(): Promise<readonly TraceDeSaisie[]> {
    const { enAttente, traces } = await this.contenu();
    return [...enAttente.map((saisie) => trace(saisie, 'en-attente', null, null)).reverse(), ...traces];
  }

  /**
   * Prend acte des réponses du serveur : chaque saisie accusée quitte la file, son contenu avec elle.
   * Une saisie que la réponse ne nomme pas reste en attente.
   */
  async accuser(resultats: readonly ResultatDeSaisie[]): Promise<void> {
    const parIdentifiant = new Map(resultats.map((resultat) => [resultat.identifiantClient, resultat]));
    const { enAttente, traces } = await this.contenu();
    const accusees = enAttente.filter((saisie) => parIdentifiant.has(saisie.identifiantClient));
    const nouvelles = accusees.map((saisie) => {
      const resultat = parIdentifiant.get(saisie.identifiantClient)!;
      return trace(saisie, ETAT_DE_L_ISSUE[resultat.issue], resultat.motif, resultat.tache);
    });
    await this.enregistrer({
      enAttente: enAttente.filter((saisie) => !parIdentifiant.has(saisie.identifiantClient)),
      traces: [...nouvelles.reverse(), ...traces].slice(0, MAXIMUM_DE_TRACES),
    });
  }

  /**
   * Consigne la décision prise sur une saisie en conflit (réconciliation, ADR-0084) : appliquée, elle compte comme
   * envoyée; écartée, comme refusée, avec son motif. Seule une trace « en conflit » change : une décision n'en défait
   * pas une autre.
   */
  async consignerLaDecision(identifiantClient: string, etat: 'envoyee' | 'refusee', motif: string | null): Promise<void> {
    const { enAttente, traces } = await this.contenu();
    await this.enregistrer({
      enAttente,
      traces: traces.map((existante) => (existante.identifiantClient === identifiantClient && existante.etat === 'en-conflit'
        ? { ...existante, etat, motif } : existante)),
    });
  }

  /**
   * Donne un nouvel identifiant à une saisie dont le serveur dit l'identifiant déjà employé pour une autre
   * (409) : c'est une autre saisie que la sienne qui le porte, la renvoyer telle quelle échouerait toujours.
   */
  async renouveler(identifiantClient: string): Promise<void> {
    const { enAttente, traces } = await this.contenu();
    await this.enregistrer({
      enAttente: enAttente.map((saisie) =>
        saisie.identifiantClient === identifiantClient ? { ...saisie, identifiantClient: this.generer() } : saisie),
      traces,
    });
  }

  private async ajouter(
    visite: VisiteDeTournee,
    nature: NatureDeSaisie,
    contenu: Pick<SaisieDeTerrain, 'confirmation' | 'note' | 'formulaire'>,
  ): Promise<TraceDeSaisie> {
    const { enAttente, traces } = await this.contenu();
    if (enAttente.length >= MAXIMUM_EN_ATTENTE) {
      throw new FilePleine();
    }
    const saisie: SaisieDeTerrain = {
      identifiantClient: this.generer(),
      nature,
      occurrence: visite.occurrence,
      versionAttendue: visite.versionDuService,
      saisieA: this.horloge().toISOString(),
      ...contenu,
    };
    await this.enregistrer({ enAttente: [...enAttente, saisie], traces });
    return trace(saisie, 'en-attente', null, null);
  }

  private async contenu(): Promise<ContenuDeLaFile> {
    return (await this.coffre.lire<ContenuDeLaFile>('file')) ?? { enAttente: [], traces: [] };
  }

  private enregistrer(contenu: ContenuDeLaFile): Promise<void> {
    // La file n'expire pas avec le paquet : une saisie non transmise n'est jamais perdue en silence.
    return this.coffre.ecrire('file', contenu);
  }
}

function trace(
  saisie: SaisieDeTerrain,
  etat: EtatDeSaisie,
  motif: string | null,
  tache: string | null,
): TraceDeSaisie {
  return {
    identifiantClient: saisie.identifiantClient,
    nature: saisie.nature,
    occurrence: saisie.occurrence,
    etat,
    motif,
    tache,
    ...(saisie.note?.signature ? { signee: true as const } : {}),
  };
}
