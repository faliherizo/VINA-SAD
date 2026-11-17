import { readFileSync, readdirSync } from 'node:fs';
import { join } from 'node:path';

import { expect, test } from '@playwright/test';

/**
 * Garde-fou contre la dérive des fixtures.
 *
 * <p>Les scénarios de bout en bout répondent par fichiers plutôt que par un serveur : ils sont
 * hermétiques, reproductibles, et ils échouent quand l'interface régresse plutôt que lorsqu'une base
 * a changé. Le défaut connu de ce choix est qu'une fixture écrite à la main finit par décrire une
 * API qui n'existe plus — et les scénarios passent alors contre une interface cassée.
 *
 * <p>Ce test compare la <strong>forme</strong> des fixtures curées à celle des réponses réellement
 * capturées (`node e2e/capturer-fixtures.mjs`). Il ne compare pas les valeurs : les fixtures portent
 * volontairement plus de cas que le jeu de démonstration. Il compare les clés, à toute profondeur.
 *
 * <p>Concrètement : si le serveur renomme un champ, ajoute un niveau de pagination ou déplace une
 * projection, ce test échoue le jour même, et non trois semaines plus tard sur un écran vide.
 */

const RACINE = join(process.cwd(), 'e2e', 'donnees');
const CAPTURES = join(RACINE, 'captures');

/** Clés d'un objet, à toute profondeur, sous forme de chemins pointés triés. */
function chemins(valeur: unknown, prefixe = ''): string[] {
  if (Array.isArray(valeur)) {
    // Un tableau vide ne décrit rien ; on lit la forme du premier élément, qui vaut pour tous.
    return valeur.length === 0 ? [] : chemins(valeur[0], `${prefixe}[]`);
  }
  if (valeur === null || typeof valeur !== 'object') {
    return prefixe ? [prefixe] : [];
  }
  return Object.entries(valeur as Record<string, unknown>)
    .flatMap(([cle, sousValeur]) => chemins(sousValeur, prefixe ? `${prefixe}.${cle}` : cle))
    .sort();
}

function lire(dossier: string, fichier: string): unknown {
  return JSON.parse(readFileSync(join(dossier, fichier), 'utf8'));
}

/**
 * Fixtures dont la forme est comparée. `comptes.json` en est absent : il décrit des identités de
 * test, non une réponse de l'API. Les fixtures d'état limite le sont aussi — une file vide n'a
 * aucune ligne dont comparer la forme, c'est précisément ce qu'elle éprouve.
 */
const HORS_COMPARAISON = new Set(['comptes.json', 'file-alertes-vide.json']);

test.describe('Contrat des fixtures', () => {
  const fichiers = readdirSync(CAPTURES).filter(
    (fichier) => fichier.endsWith('.json') && !HORS_COMPARAISON.has(fichier),
  );

  test('la liste des captures n’est pas vide', () => {
    expect(
      fichiers.length,
      'aucune capture : exécutez « node e2e/capturer-fixtures.mjs » avec la pile démarrée',
    ).toBeGreaterThan(0);
  });

  for (const fichier of fichiers) {
    test(`« ${fichier} » a la même forme que la réponse réelle du serveur`, () => {
      let curee: unknown;
      try {
        curee = lire(RACINE, fichier);
      } catch {
        // Toutes les captures ne servent pas de fixture de scénario : celles-là n'ont rien à
        // comparer, et leur absence n'est pas un défaut.
        test.skip(true, `« ${fichier} » n'a pas de fixture curée correspondante`);
        return;
      }

      const attendus = chemins(lire(CAPTURES, fichier));
      const obtenus = chemins(curee);

      // Les champs facultatifs absents d'un échantillon réel ne doivent pas faire échouer :
      // seul l'inverse compte — une fixture qui ignore un champ que le serveur renvoie.
      const manquants = attendus.filter((chemin) => !obtenus.includes(chemin));

      expect(
        manquants,
        `La fixture « ${fichier} » ne décrit plus la réponse du serveur : champs absents.`,
      ).toEqual([]);
    });
  }
});
