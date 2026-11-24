/**
 * Configuration à l'exécution.
 *
 * Reprend le mécanisme du socle `angular-tra` (`main.ts` interroge le portail puis dépose
 * `window.env`), en le remplaçant par un module typé : plus de variable globale non typée, plus
 * d'accès `window['env']` dispersés dans le code. Le contrat est ici explicite et vérifié à la
 * compilation.
 */
export interface Configuration {
  /** Racine de l'API. Vide en développement : le mandataire du serveur de développement s'en charge. */
  readonly racineApi: string;
  /** Nom de l'environnement, affiché dans l'en-tête hors production. */
  readonly environnement: 'developpement' | 'recette' | 'formation' | 'production';
  readonly version: string;
  /**
   * Adresse de l'archive PMTiles du fond de carte de l'écran des routes (ADR-0097), servie avec l'application ou par un
   * hébergeur au Canada. Vide : aucun fond de carte, l'écran montre le schéma des routes.
   */
  readonly fondDeCarte: string;
}

const CONFIGURATION_DEFAUT: Configuration = {
  racineApi: '',
  environnement: 'developpement',
  version: '0.1.0',
  fondDeCarte: '',
};

let configuration: Configuration = CONFIGURATION_DEFAUT;

/**
 * Récupère `assets/configuration.json` avant le démarrage. En cas d'absence — développement
 * local — la configuration par défaut s'applique plutôt que de bloquer l'application.
 */
export async function chargerConfiguration(): Promise<Configuration> {
  try {
    const reponse = await fetch('assets/configuration.json', { cache: 'no-store' });
    if (reponse.ok) {
      configuration = { ...CONFIGURATION_DEFAUT, ...((await reponse.json()) as Partial<Configuration>) };
    }
  } catch {
    // Aucune configuration déployée : on reste sur les valeurs de développement.
  }
  return configuration;
}

export function config(): Configuration {
  return configuration;
}

export function urlApi(chemin: string): string {
  return `${configuration.racineApi}${chemin}`;
}
