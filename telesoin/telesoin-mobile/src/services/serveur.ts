/**
 * À quel serveur l'application s'adresse par défaut.
 *
 * <p>Lu depuis l'environnement de construction, non écrit dans le code. Une adresse en dur y
 * survivait à la construction de production : le paquet déposé sur les magasins pointait vers
 * <code>localhost</code>, et l'application ne trouvait rien sur le téléphone de personne. Le défaut
 * ne se voyait ni à la compilation, ni sur le poste du développeur — où <code>localhost</code> est
 * précisément le bon serveur.
 *
 * <p>Le nom commence par <code>EXPO_PUBLIC_</code> : c'est ce qui permet à Expo de l'inscrire dans
 * le paquet. Rien de secret ne doit y passer — une adresse publique, et rien d'autre.
 *
 * <p>Le repli reste <code>localhost</code>, pour qu'un poste de développement fonctionne sans
 * réglage. Il ne peut pas atteindre la production par accident : sur les deux systèmes, une adresse
 * en clair est refusée hors développement.
 */
export const RACINE_PAR_DEFAUT =
  process.env.EXPO_PUBLIC_RACINE_API?.trim().replace(/\/+$/, '') || 'http://localhost:8080';

/**
 * Où l'application lit le fond de carte de la tournée (ADR-0097, ADR-0104) : l'archive PMTiles hébergée avec la
 * plateforme, réglée par environnement comme la racine de l'API — chemin sur le serveur de l'API, ou adresse absolue.
 * Vide : aucune carte, la liste des visites demeure.
 */
export const FOND_DE_CARTE = process.env.EXPO_PUBLIC_FOND_DE_CARTE;
