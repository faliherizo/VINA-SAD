import { execFileSync, spawnSync } from 'node:child_process';

import { BASE, COMPTES, MOT_DE_PASSE } from './connexion-reelle';

/**
 * VINA Banc d'objets connectés (document 16, C2), lancé contre la pile visée.
 *
 * <p>Le produit est un programme séparé, écrit dans un autre langage que le décodeur du serveur : un encodeur écrit à
 * côté de son décodeur partagerait ses erreurs, et une trame malformée des deux côtés paraîtrait correcte. Il ouvre
 * une session comme la passerelle du domicile (compte du magasin), apparie ses appareils — un appareil déjà apparié
 * n'est pas une erreur pour lui — puis dépose ses trames.
 *
 * <p>Il juge lui-même : sortie 0 si toutes ses trames sont acceptées, 1 sinon, 3 si la pile est injoignable ou les
 * identifiants refusés. Une sortie non nulle fait échouer l'essai, avec le compte rendu du banc.
 *
 * <p>L'image se construit dans le dépôt du produit (<code>docker build -t vina-banc-objets:0.1.1 .</code>), ou se
 * désigne par <code>VINA_BANC_OBJETS_IMAGE</code>. Absente, les scénarios qui en dépendent se déclarent sautés.
 */
export const IMAGE_DU_BANC = process.env['VINA_BANC_OBJETS_IMAGE'] ?? 'vina-banc-objets:0.1.1';

/** Préfixe que le banc donne à tous ses numéros de série, pour qu'ils se reconnaissent comme simulés. */
export const PREFIXE_DU_BANC = 'VBO-';

export function bancDisponible(): boolean {
  return spawnSync('docker', ['image', 'inspect', IMAGE_DU_BANC], { stdio: 'ignore' }).status === 0;
}

/** Numéro de série que le banc donnera à cet appareil : l'essai l'apparie sous ce nom avant que le banc émette. */
export function numeroDeSerieDuBanc(appareil: string, suffixe: string): string {
  return `${PREFIXE_DU_BANC}${appareil}-${suffixe}`.toUpperCase();
}

/**
 * Adresse de l'API vue du conteneur : « localhost » y désignerait le conteneur lui-même, l'hôte se joint par la
 * passerelle de Docker.
 */
function adresseVueDuConteneur(): string {
  const adresse = new URL(BASE);
  if (['localhost', '127.0.0.1', '[::1]'].includes(adresse.hostname)) {
    adresse.hostname = 'host.docker.internal';
  }
  return `${adresse.origin}/api`;
}

/** Exécute le banc vers la cible « telesoin »; lève si sa sortie n'est pas 0, son compte rendu joint à l'erreur. */
export function emettreParLeBanc(options: readonly string[], delaiMs = 120_000): void {
  execFileSync(
    'docker',
    [
      'run', '--rm', '--add-host', 'host.docker.internal:host-gateway',
      '-e', 'VBO_IDENTIFIANT', '-e', 'VBO_MOT_DE_PASSE',
      IMAGE_DU_BANC, 'executer', '--cible', 'telesoin', '--adresse', adresseVueDuConteneur(),
      // La pile pose son témoin de session « Secure »; le banc la joint en HTTP par la passerelle de Docker.
      '--temoins-securises-sur-http', ...options,
    ],
    {
      encoding: 'utf8',
      timeout: delaiMs,
      // Le compte rendu humain du banc va sur la sortie d'erreur : capté, il accompagne l'échec.
      stdio: ['ignore', 'pipe', 'pipe'],
      env: { ...process.env, VBO_IDENTIFIANT: COMPTES.magasinier, VBO_MOT_DE_PASSE: MOT_DE_PASSE },
    },
  );
}
