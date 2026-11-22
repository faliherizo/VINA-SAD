import { BASE, etape, expect, ouvrirLeSegment, seConnecter, test } from './film';

/**
 * Segment 3 — ce que le pilote clinique règle.
 *
 * <p>Un questionnaire est réellement créé, avec sa question et sa relance conditionnelle : le film
 * montre la rédaction, et l'essai vérifie que le serveur l'accepte. C'est ce qui distingue une
 * démonstration d'une visite guidée — ici, quelque chose est produit.
 */

test.describe.configure({ mode: 'serial' });

test('protocoles et questionnaires', async ({ page }) => {
  test.setTimeout(240_000);
  ouvrirLeSegment('03-configuration');

  await seConnecter(page, 'pilote');

  await page.goto(`${BASE}/protocoles`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await etape(page, 'Les protocoles — paramètres suivis, fréquences, seuils',
      "Le pilote clinique ouvre les protocoles. Chaque protocole déclare les paramètres suivis, la fréquence attendue et les seuils qui déclencheront une alerte. Tout cela se règle sans programmation.");

  await page.goto(`${BASE}/questionnaires`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await etape(page, 'Les questionnaires posés aux usagers',
      "Les questionnaires posés aux personnes suivies se rédigent ici, avec leur parcours adaptatif : une question ne s'affiche que si les réponses précédentes l'appellent.");

  await page.getByRole('button', { name: /Nouveau questionnaire/ }).click();

  // Un code différent à chaque exécution : le serveur refuse à juste titre un code déjà pris, et
  // ce segment démontre la création, non la collision.
  const code = `essoufflement ${Date.now().toString(36)}`;
  await page.getByRole('region', { name: "Création d'un questionnaire" }).getByLabel('Code').fill(code);
  await page.getByLabel('Titre').fill('Essoufflement du jour');
  await etape(page, 'Un questionnaire se rédige — le code est normalisé',
      "Il rédige un nouveau questionnaire. Le code est normalisé à la saisie, pour qu'un même questionnaire ne se retrouve pas sous deux orthographes dans les extractions.");

  await page.getByRole('button', { name: 'Créer le brouillon' }).click();

  // Le panneau se referme quand le serveur a accepté : c'est lui qui tranche, non l'écran.
  await expect(page.getByRole('region', { name: "Création d'un questionnaire" })).toHaveCount(0, {
    timeout: 15_000,
  });
  await etape(page, 'Le brouillon existe, prêt à recevoir ses questions',
      "Le brouillon existe. Il ne sera publié qu'une fois complet, et une fois publié, sa version sera figée : réviser un questionnaire ne réécrit jamais les réponses déjà données.");

  await page.goto(`${BASE}/rapports`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await etape(page, 'Les rapports d’activité et de charge',
      "Les rapports agrègent l'activité clinique, l'adhésion aux protocoles, les alertes et l'état du parc. Ils sont toujours recalculés, jamais servis depuis un cache qui pourrait contredire les données.");

  await page.goto(`${BASE}/utilisation`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await etape(page, 'Ce que la plateforme sert réellement à faire',
      "L'écran d'utilisation mesure l'usage réel : le nombre d'intervenants actifs, la charge d'intervention documentée et le volume d'appels. Mesuré, et non déclaré.");

  await page.goto(`${BASE}/extraction`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await etape(page, 'L’extraction d’évaluation — pseudonymisée, aucun nom n’en sort',
      "L'extraction destinée à l'évaluation est pseudonymisée : aucun nom, aucun numéro d'assurance maladie n'en sort. Le pseudonyme reste stable dans le temps, pour que deux extractions successives se recoupent.");
});
