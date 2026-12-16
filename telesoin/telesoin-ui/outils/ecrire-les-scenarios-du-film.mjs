#!/usr/bin/env node
/**
 * Écrit `e2e/demonstration/profil-<nom>.md` à partir de `donnees/profil-<nom>.json`, sa source unique (US-628).
 * Emploi : node outils/ecrire-les-scenarios-du-film.mjs isolation systemes-externes
 */
import { readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

import { ecrireLeScenario } from './film-par-profil/scenario-en-md.mjs';

const DOSSIER = join(process.cwd(), 'e2e/demonstration');

for (const nom of process.argv.slice(2)) {
  const scenario = JSON.parse(readFileSync(join(DOSSIER, 'donnees', `profil-${nom}.json`), 'utf8'));
  writeFileSync(join(DOSSIER, `profil-${nom}.md`), ecrireLeScenario(nom, scenario), 'utf8');
  console.log(`profil-${nom}.md : ${scenario.diapositives.length} diapositives`);
}
