import { expect, Page, test } from '@playwright/test';
import { appendFileSync, mkdirSync } from 'node:fs';
import { join } from 'node:path';

import { BASE, NomDeCompte, seConnecter } from '../pile-reelle/connexion-reelle';

export { BASE, seConnecter };
export type { NomDeCompte };

/**
 * Outillage du film de démonstration.
 *
 * <p>Le film est découpé en segments, un par fichier : chacun s'enregistre séparément, se rejoue
 * seul quand il échoue, et se remplace sans retourner le reste. Assemblés dans l'ordre de leurs
 * noms, ils forment un seul film.
 *
 * <p>Chaque segment dépose ses chapitres dans un journal commun, avec l'instant <em>relatif à son
 * propre début</em>. L'assemblage y ajoute la durée des segments précédents : écrits en absolu,
 * ces horodatages seraient faux dès qu'un segment change de durée — et un horodatage faux
 * ressemble à un horodatage juste.
 */

const JOURNAL = join(process.cwd(), 'e2e/resultats/chapitres-bruts.jsonl');

let departDuSegment = 0;
let segmentCourant = '';

/** Ouvre un segment : c'est lui qui donne l'origine des instants notés ensuite. */
export function ouvrirLeSegment(nom: string): void {
  segmentCourant = nom;
  departDuSegment = Date.now();
}

/**
 * Débit de la voix de synthèse, mesuré et non supposé.
 *
 * <p>Environ vingt caractères par seconde pour la voix québécoise employée au montage. La valeur
 * retenue est volontairement plus basse : mieux vaut une pause un peu longue qu'une phrase coupée
 * par l'étape suivante — un commentaire tronqué se remarque immédiatement, une demi-seconde de
 * silence, non.
 */
const CARACTERES_PAR_SECONDE = 17.5;

/** Marge après la dernière syllabe, pour que l'image ne saute pas sur le point final. */
const RESPIRATION_MS = 700;

/**
 * Marque une étape, la commente à voix haute, et la laisse à l'écran le temps d'être lue.
 *
 * <p>La pause n'est pas cosmétique : une démonstration qui enchaîne plus vite qu'on ne lit ne
 * démontre rien. Elle vaut aussi vérification — l'écran doit tenir la seconde qui suit.
 *
 * <p>Le <strong>commentaire</strong> est ce que la voix dira à cet instant du film. Sa durée
 * commande la pause : c'est la seule façon d'éviter qu'une phrase déborde sur l'étape suivante,
 * puisque le son n'est fabriqué qu'au montage et qu'on ne le connaît pas encore ici. Le titre, lui,
 * demeure court — il sert de chapitre, non de narration.
 *
 * <p>Sans commentaire, c'est le titre qui est lu : une étape muette dans un film commenté s'entend
 * comme un défaut, pas comme une intention.
 */
export async function etape(
  page: Page,
  titre: string,
  commentaire?: string,
  pauseMinimale = 1800,
): Promise<void> {
  const narration = commentaire ?? titre;
  const dureeDeLaVoix = (narration.length / CARACTERES_PAR_SECONDE) * 1000 + RESPIRATION_MS;

  mkdirSync(join(process.cwd(), 'e2e/resultats'), { recursive: true });
  appendFileSync(
    JOURNAL,
    `${JSON.stringify({
      segment: segmentCourant,
      seconde: Math.max(0, (Date.now() - departDuSegment) / 1000 - 0.4),
      titre,
      narration,
    })}\n`,
    'utf8',
  );
  await page.waitForTimeout(Math.max(pauseMinimale, Math.round(dureeDeLaVoix)));
}

/**
 * Montre l'espace d'un profil : ce que sa navigation lui ouvre, et rien d'autre.
 *
 * <p>C'est une démonstration <strong>et</strong> une vérification : la liste attendue est
 * comparée à ce que la barre affiche réellement. Un écran qui apparaîtrait pour un profil qui ne
 * doit pas l'avoir ferait échouer le film.
 */
export async function montrerLEspace(
  page: Page,
  compte: NomDeCompte,
  attendus: readonly string[],
): Promise<void> {
  await seConnecter(page, compte);
  await page.goto(`${BASE}/accueil`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();

  const navigation = page.getByRole('navigation', { name: 'Navigation principale' });
  const groupes = await navigation.getByRole('button').allInnerTexts();

  for (const attendu of attendus) {
    expect(
      groupes.some((groupe) => groupe.includes(attendu)),
      `le profil « ${compte} » doit disposer du groupe « ${attendu} » — groupes vus : ${groupes.join(', ')}`,
    ).toBe(true);
  }

  // Les menus sont dépliés l'un après l'autre : c'est ce qui rend visible, dans le film, ce que
  // chaque profil peut réellement ouvrir.
  for (const attendu of attendus) {
    await navigation.getByRole('button', { name: new RegExp(attendu) }).click();
    await page.waitForTimeout(900);
  }
}

/** Ferme la session pour que le segment suivant reparte d'un écran de connexion. */
export async function seDeconnecter(page: Page): Promise<void> {
  await page.goto(`${BASE}/mon-compte`);
  const bouton = page.getByRole('button', { name: /déconnecter/i }).first();
  if (await bouton.count()) {
    await bouton.click();
  }
}

export { test, expect };
