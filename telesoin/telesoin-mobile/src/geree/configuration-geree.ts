import type { StockageBrut } from '../intervenant/ports';

/**
 * Configuration gérée par la console MDM de l'organisme (critère 23.8 du Devis, ADR-0129) : Android Managed
 * Configurations (restrictions d'application) et iOS AppConfig (`com.apple.configuration.managed`). Ce fichier ne
 * dépend ni de React Native ni d'Expo : la lecture native passe par le port `SourceDeConfigurationGeree`.
 *
 * <p>Ce que l'organisme règle prime sur ce que la personne saisit. Une valeur illisible n'est jamais appliquée : elle
 * est écartée, et l'écran de connexion dit laquelle et pourquoi — une adresse mal tapée dans une console ne doit ni
 * envoyer l'application vers un serveur inattendu, ni passer inaperçue.
 */

/** Les clés que l'application lit; le plugin Android (`plugins/configuration-geree.js`) déclare les mêmes. */
export const CLES_GEREES = ['racineApi', 'etablissement', 'ordreDEffacement'] as const;

export type CleGeree = (typeof CLES_GEREES)[number];

/** Port de lecture : les paires clé-valeur brutes que le système a reçues de la console MDM. */
export interface SourceDeConfigurationGeree {
  lire(): Promise<Readonly<Record<string, unknown>>>;
  /** Appelle `surChangement` quand la configuration a pu changer; rend de quoi arrêter l'écoute. */
  ecouter(surChangement: () => void): () => void;
}

export interface RefusDeConfiguration {
  readonly cle: CleGeree | 'source';
  readonly motif: string;
}

/** Ce que l'organisme impose; `null` : rien d'imposé, la configuration locale vaut. */
export interface ConfigurationGeree {
  readonly racineApi: string | null;
  readonly etablissement: string | null;
  readonly ordreDEffacement: string | null;
  readonly refus: readonly RefusDeConfiguration[];
}

export const AUCUNE_CONFIGURATION_GEREE: ConfigurationGeree = {
  racineApi: null, etablissement: null, ordreDEffacement: null, refus: [],
};

export const libellesDeLaConfigurationGeree = {
  racineApi: 'l’adresse de l’API doit commencer par https:// et ne désigner qu’un serveur',
  etablissement: 'le code d’établissement ne prend que lettres, chiffres, point, tiret et soulignement (64 au plus)',
  ordreDEffacement: 'l’ordre d’effacement est un texte d’une ligne, de 128 caractères au plus',
  source: 'la configuration de l’organisation n’a pas pu être lue',
  type: 'une valeur texte est attendue',
  refusee: 'Réglage de votre organisation écarté — ',
  serveurImpose: 'Serveur réglé par votre organisation : ',
  autreEtablissement: 'Cet appareil est réservé à l’établissement « %s » : ce compte n’y est pas inscrit.',
  effacee: 'Votre organisation a effacé de cet appareil la tournée, les saisies en attente et la session.',
} as const;

const RACINE = /^https:\/\/[A-Za-z0-9.-]+(:\d{1,5})?(\/[A-Za-z0-9._~\/-]*)?$/;
const ETABLISSEMENT = /^[A-Za-z0-9][A-Za-z0-9_.-]{0,63}$/;
const ORDRE = /^[^\r\n]{1,128}$/;

type Lecture = { readonly valeur: string | null } | { readonly refus: RefusDeConfiguration };

/** Une chaîne, ou un nombre pour l'ordre (certaines consoles n'offrent qu'un entier); vide vaut absent. */
function texteDe(cle: CleGeree, brut: unknown): Lecture {
  if (brut === undefined || brut === null) {
    return { valeur: null };
  }
  if (typeof brut === 'number' && cle === 'ordreDEffacement' && Number.isFinite(brut)) {
    return { valeur: String(brut) };
  }
  if (typeof brut !== 'string') {
    return { refus: { cle, motif: libellesDeLaConfigurationGeree.type } };
  }
  return { valeur: brut.trim() === '' ? null : brut.trim() };
}

const FORME: Readonly<Record<CleGeree, RegExp>> = {
  racineApi: RACINE, etablissement: ETABLISSEMENT, ordreDEffacement: ORDRE,
};

function lireUneCle(cle: CleGeree, brut: unknown): Lecture {
  const lue = texteDe(cle, brut);
  if ('refus' in lue || lue.valeur === null || FORME[cle].test(lue.valeur)) {
    return lue;
  }
  return { refus: { cle, motif: libellesDeLaConfigurationGeree[cle] } };
}

/** Lit les valeurs brutes; les clés inconnues (une console en ajoute parfois) sont ignorées. */
export function interpreter(brut: Readonly<Record<string, unknown>>): ConfigurationGeree {
  const refus: RefusDeConfiguration[] = [];
  const valeurs: Partial<Record<CleGeree, string | null>> = {};
  for (const cle of CLES_GEREES) {
    const lue = lireUneCle(cle, brut[cle]);
    if ('refus' in lue) {
      refus.push(lue.refus);
      valeurs[cle] = null;
    } else {
      valeurs[cle] = lue.valeur;
    }
  }
  return {
    racineApi: valeurs.racineApi?.replace(/\/+$/, '') ?? null,
    etablissement: valeurs.etablissement ?? null,
    ordreDEffacement: valeurs.ordreDEffacement ?? null,
    refus,
  };
}

/** Lit la source; une source qui échoue n'impose rien, et le dit. */
export async function lireLaConfigurationGeree(source: SourceDeConfigurationGeree): Promise<ConfigurationGeree> {
  try {
    return interpreter(await source.lire());
  } catch {
    return { ...AUCUNE_CONFIGURATION_GEREE, refus: [{ cle: 'source', motif: libellesDeLaConfigurationGeree.source }] };
  }
}

/** L'adresse du serveur : celle de l'organisation si elle en impose une, sinon celle de l'appareil. */
export function racineEnVigueur(geree: ConfigurationGeree, locale: string): string {
  return geree.racineApi ?? locale;
}

/** Un compte d'un autre établissement que celui imposé n'ouvre pas de session sur l'appareil. */
export function etablissementPermis(geree: ConfigurationGeree, etablissement: string): boolean {
  return geree.etablissement === null || geree.etablissement.toLowerCase() === etablissement.toLowerCase();
}

/** Le refus d'établissement, dit à l'écran. */
export function refusDEtablissement(geree: ConfigurationGeree): string {
  return libellesDeLaConfigurationGeree.autreEtablissement.replace('%s', geree.etablissement ?? '');
}

/** Les réglages écartés, une phrase chacun. */
export function refusADire(geree: ConfigurationGeree): readonly string[] {
  return geree.refus.map((refus) => `${libellesDeLaConfigurationGeree.refusee}${refus.cle} : ${refus.motif}`);
}

export type IssueDEffacement = 'aucun-ordre' | 'deja-applique' | 'efface' | 'echec';

const CLE_DERNIER_ORDRE = 'telesoin.geree.dernierOrdre';

/**
 * Effacement sélectif ordonné par la console : une valeur d'ordre jamais appliquée sur cet appareil efface les données
 * de l'organisation — coffres de la tournée et des mesures, clés, session — sans désinstaller l'application. L'ordre
 * appliqué est retenu (il n'a rien de sensible) pour ne pas effacer à chaque ouverture; un effacement incomplet n'est
 * pas retenu, et sera repris à la lecture suivante.
 */
export class EffacementSelectif {
  constructor(
    private readonly memoire: StockageBrut,
    private readonly effacer: () => Promise<boolean>,
  ) {}

  async appliquer(ordre: string | null): Promise<IssueDEffacement> {
    if (ordre === null) {
      return 'aucun-ordre';
    }
    if ((await this.memoire.getItem(CLE_DERNIER_ORDRE)) === ordre) {
      return 'deja-applique';
    }
    if (!(await this.effacer())) {
      return 'echec';
    }
    await this.memoire.setItem(CLE_DERNIER_ORDRE, ordre);
    return 'efface';
  }
}

export interface EtatGere {
  readonly configuration: ConfigurationGeree;
  readonly effacement: IssueDEffacement;
}

/**
 * Lit la configuration, applique un ordre d'effacement nouveau, et dit l'état — au départ puis à chaque changement
 * annoncé par la source. Les lectures se suivent, jamais deux à la fois : un même ordre n'efface qu'une fois.
 *
 * @returns de quoi arrêter le suivi, et la promesse de la première lecture
 */
export function suivreLaConfigurationGeree(
  source: SourceDeConfigurationGeree,
  effacement: EffacementSelectif,
  surEtat: (etat: EtatGere) => void,
): { readonly arreter: () => void; readonly premiereLecture: Promise<void> } {
  let file: Promise<void> = Promise.resolve();
  const relire = () => {
    file = file.then(async () => {
      const configuration = await lireLaConfigurationGeree(source);
      const issue = await effacement.appliquer(configuration.ordreDEffacement).catch((): IssueDEffacement => 'echec');
      surEtat({ configuration, effacement: issue });
    });
    return file;
  };
  const premiereLecture = relire();
  return { arreter: source.ecouter(() => void relire()), premiereLecture };
}

/** Adaptateur d'essai : une configuration posée à la main, et un changement annoncé sur demande. */
export class SourceDeConfigurationDEssai implements SourceDeConfigurationGeree {
  private ecouteurs = new Set<() => void>();

  constructor(private valeurs: Readonly<Record<string, unknown>> = {}) {}

  async lire(): Promise<Readonly<Record<string, unknown>>> {
    return this.valeurs;
  }

  ecouter(surChangement: () => void): () => void {
    this.ecouteurs.add(surChangement);
    return () => {
      this.ecouteurs.delete(surChangement);
    };
  }

  /** La console pousse une nouvelle configuration. */
  pousser(valeurs: Readonly<Record<string, unknown>>): void {
    this.valeurs = valeurs;
    this.ecouteurs.forEach((ecouteur) => ecouteur());
  }
}
