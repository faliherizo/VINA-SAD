import { mkdirSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';

/** Dossier des relevés des sondes : sous `e2e/resultats`, jamais versionné. */
export const DOSSIER_DES_SONDES = join(__dirname, '../../resultats/sondes');

/** Chemin d'un relevé, dossier créé au besoin. */
export function cheminDuReleve(nom: string): string {
  const chemin = join(DOSSIER_DES_SONDES, nom);
  mkdirSync(dirname(chemin), { recursive: true });
  return chemin;
}

/** Écrit un relevé de sonde (texte ou objet mis en JSON). */
export function ecrireLeReleve(nom: string, contenu: unknown): void {
  writeFileSync(cheminDuReleve(nom), typeof contenu === 'string' ? contenu : JSON.stringify(contenu, null, 1));
}
