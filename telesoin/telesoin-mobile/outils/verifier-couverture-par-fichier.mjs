#!/usr/bin/env node
/*
 * Seuil de couverture par fichier de la tournée hors ligne (lot F, ADR-0050).
 *
 * Le seuil de `node --test` est global : un fichier critique à 70 % y disparaît sous les autres. Ce
 * contrôle lit le rapport LCOV et nomme chaque fichier sous le seuil, avec son chiffre.
 */
import { readFileSync } from 'node:fs';

const RAPPORT = process.argv[2] ?? '.essais/lcov.info';
const SEUIL = 96;

const fichiers = readFileSync(RAPPORT, 'utf8').split('end_of_record')
  .map((bloc) => ({
    nom: bloc.match(/^SF:(.*)$/m)?.[1],
    trouvees: Number(bloc.match(/^LF:(\d+)$/m)?.[1] ?? 0),
    couvertes: Number(bloc.match(/^LH:(\d+)$/m)?.[1] ?? 0),
  }))
  .filter(({ nom }) => nom && !nom.includes('/essais/'));

if (fichiers.length === 0) {
  console.error(`Aucun fichier dans ${RAPPORT}.`);
  process.exit(1);
}

let fautifs = 0;
for (const { nom, trouvees, couvertes } of fichiers) {
  const taux = trouvees === 0 ? 100 : (100 * couvertes) / trouvees;
  const marque = taux >= SEUIL ? 'ok' : 'SOUS LE SEUIL';
  if (taux < SEUIL) fautifs += 1;
  console.log(`${taux.toFixed(1).padStart(6)} %  ${marque.padEnd(13)} ${nom.replace(/^.*\.essais\//, '')}`);
}
if (fautifs > 0) {
  console.error(`\n${fautifs} fichier(s) sous ${SEUIL} % de lignes couvertes.`);
  process.exit(1);
}
console.log(`\nChaque fichier atteint ${SEUIL} % de lignes couvertes.`);
