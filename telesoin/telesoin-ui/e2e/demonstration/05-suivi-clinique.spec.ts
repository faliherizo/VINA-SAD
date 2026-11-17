import { BASE, etape, expect, ouvrirLeSegment, seConnecter, test } from './film';

/**
 * Segment 5 — le travail de l'intervenante.
 *
 * <p>Elle prend une alerte en charge, ouvre le dossier, documente son intervention et remet une
 * fiche d'enseignement. Chacun de ces gestes est réellement accompli : la note existe au dossier
 * après coup, et le film échoue si l'enregistrement est refusé.
 */

const USAGERE = '11111111-1111-4111-8111-111111111111';

test.describe.configure({ mode: 'serial' });

test('traiter une alerte et documenter le suivi', async ({ page }) => {
  test.setTimeout(300_000);
  ouvrirLeSegment('05-suivi-clinique');

  await seConnecter(page, 'intervenante');
  await page.goto(`${BASE}/tableau-bord`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await etape(page, 'La file d’alertes — la plus prioritaire d’abord',
      "L'infirmière ouvre sa file d'alertes. La plus prioritaire vient en premier, et le tri est fait par le serveur : trier après avoir limité la liste laisserait la plus grave hors de l'écran.");

  // La valeur qui a déclenché s'affiche à côté du seuil qui s'appliquait ce jour-là : sans lui, on
  // relit un chiffre sans savoir ce qu'on attendait.
  await expect(page.getByText(/seuil/i).first()).toBeVisible();
  await etape(page, 'La valeur, et le seuil qui s’appliquait ce jour-là',
      "Chaque alerte affiche la valeur qui l'a déclenchée et le seuil qui s'appliquait ce jour-là. Modifier un seuil aujourd'hui ne réécrit pas les alertes d'hier.");

  await page.goto(`${BASE}/cohorte`);
  await expect(page.getByRole('table')).toBeVisible();
  await etape(page, 'La cohorte — y compris ceux dont on n’entend plus parler',
      "La cohorte présente toutes les personnes suivies, y compris celles dont on n'entend plus parler : c'est précisément celles-là qu'un tableau d'alertes ne montre jamais.");

  await page.goto(`${BASE}/usagers/${USAGERE}`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await etape(page, 'Le dossier de télésuivi : mesures, tendance, seuils',
      "Le dossier de télésuivi réunit les tendances par paramètre, la bande de normalité propre à la personne, et l'adhésion décomposée par cause : une mesure jamais prise et une mesure prise mais non transmise appellent deux gestes différents.");

  // ------------------------------------------------------ Documenter l'intervention
  await page.mouse.wheel(0, 1200);
  const resume = `Appel de suivi — saturation revue avec l'usagère (${new Date().toLocaleTimeString('fr-CA')})`;
  await page.getByLabel(/Résumé|Ce qui a été fait/).first().fill(resume);

  const duree = page.getByLabel(/Durée/).first();
  if (await duree.count()) {
    await duree.fill('10');
  }
  await etape(page, 'L’intervention se documente sur place',
      "L'infirmière documente son intervention sans quitter le dossier, avec sa durée : c'est ce qui rend mesurable la charge réelle du télésuivi.");

  await page.getByRole('button', { name: /Consigner/ }).first().click();
  await expect(page.getByText(resume)).toBeVisible({ timeout: 15_000 });
  await etape(page, 'La note est au dossier — elle ne s’effacera plus',
      "La note est au dossier, et elle ne s'effacera plus. Une correction s'écrit comme une note rectificative qui désigne la précédente, exactement comme au dossier papier.");

  // ---------------------------------------------------------- Remettre une fiche
  const fiche = page.getByLabel(/Fiche à remettre/);
  if (await fiche.count()) {
    await fiche.selectOption({ index: 0 });
    await page.getByRole('button', { name: 'Remettre' }).click();
    await etape(page, 'Une fiche d’enseignement est remise à l’usagère',
      "Une fiche d'enseignement est remise à l'usagère. Elle la lira dans son espace, et son accusé de lecture évitera qu'on la lui réexplique au téléphone.");
  }

  await page.goto(`${BASE}/taches`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await etape(page, 'La file de travail de l’équipe',
      "La file de tâches de l'équipe rassemble ce qui a été décidé : rappels, vérifications, suites d'un questionnaire. Chaque tâche porte son échéance et la personne qui la doit.");
});
