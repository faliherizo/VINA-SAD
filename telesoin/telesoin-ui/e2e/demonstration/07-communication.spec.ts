import { entetesDEcriture, ouvrirUneSessionApi } from '../pile-reelle/connexion-reelle';
import { BASE, etape, expect, ouvrirLeSegment, seConnecter, test } from './film';

/**
 * Segment 7 — la conversation.
 *
 * <p>Un message part de l'équipe et arrive chez l'usagère, puis un appel vidéo s'établit entre
 * elles deux. La preuve de l'appel n'est pas l'affichage d'« Appel en cours » — celui-ci apparaît
 * dès que la signalisation aboutit, avant qu'un seul paquet ait circulé : c'est la
 * <strong>piste reçue</strong> par l'autre navigateur qui l'établit.
 */

const USAGERE = '11111111-1111-4111-8111-111111111111';

test.describe.configure({ mode: 'serial' });

test('messagerie et appel vidéo entre deux personnes', async ({ page, browser }) => {
  test.setTimeout(480_000);
  ouvrirLeSegment('07-communication');

  // ---------------------------------------------------------------------- Messagerie
  await seConnecter(page, 'intervenante');
  await page.goto(`${BASE}/usagers/${USAGERE}`);
  await page.mouse.wheel(0, 2200);

  const message = `Bonjour, avez-vous pu vous peser ce matin ? (${new Date().toLocaleTimeString('fr-CA')})`;
  const redaction = page.getByRole('textbox', { name: /message/i }).first();
  await redaction.fill(message);
  await etape(page, 'L’équipe écrit à l’usagère — rien ne part par courriel',
      "L'équipe écrit à l'usagère depuis la plateforme. Rien ne part par courriel : un renseignement de santé ne quitte pas le système.");

  await page.getByRole('button', { name: /Envoyer/ }).first().click();
  await expect(page.getByText(message)).toBeVisible({ timeout: 15_000 });
  await etape(page, 'Le message est au dossier, avec le rôle de son auteur',
      "Le message est au dossier, avec le nom et le rôle de son auteur. Une personne âgée qui reçoit un message doit savoir qui lui écrit.");

  // ------------------------------------------------- L'avis arrive, et conduit au fil
  /*
   * C'est l'usagère qui répond, et l'avis est démontré sur l'écran de l'intervenante.
   *
   * L'inverse serait plus naturel à raconter, mais Playwright ne filme que la page de l'essai :
   * commenter l'écran de l'usagère par-dessus celui de l'intervenante décrirait quelque chose que
   * le spectateur ne voit pas. La réponse part donc par l'interface de programmation, avec la
   * session de l'usagère — c'est bien elle qui écrit.
   *
   * L'ordre compte : l'intervenante est déjà sur un écran quelconque, hors du dossier. Le relevé
   * périodique n'annonce que ce qui arrive après son premier passage, et c'est précisément ce qu'on
   * veut montrer — apprendre qu'on a reçu un message sans avoir ouvert de dossier.
   */
  await page.goto(`${BASE}/tableau-bord`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await etape(page, 'L’intervenante est ailleurs — sur sa file d’alertes',
      "L'intervenante retourne à son travail, sur sa file d'alertes. Elle n'a plus le dossier de madame Tremblay sous les yeux.");

  const sessionUsagere = await ouvrirUneSessionApi('usagere');
  const reponse = `Oui, 71,4 kilos ce matin. (${new Date().toLocaleTimeString('fr-CA')})`;
  const envoi = await fetch(`${BASE}/api/communication/usagers/${USAGERE}/messages`, {
    method: 'POST',
    headers: entetesDEcriture(sessionUsagere),
    body: JSON.stringify({ contenu: reponse }),
  });
  expect(envoi.status, 'l’usagère doit pouvoir répondre à son équipe').toBe(201);

  /*
   * Le délai tolère deux périodes de relevé : la première a pu partir une fraction de seconde avant
   * que la réponse ne soit écrite.
   */
  const avis = page.locator('.message').filter({ hasText: /Nouveau message/ });
  await expect(avis).toBeVisible({ timeout: 150_000 });

  /*
   * Commentaire bref, puis le clic — et non l'inverse.
   *
   * L'avis s'efface de lui-même au bout de six secondes, parce qu'un avis qui s'accumule finit par
   * recouvrir les commandes de la page. Le commenter longuement avant de le toucher revenait à
   * viser un élément déjà parti : le film échouait sur une règle qu'il était censé démontrer. Le
   * récit complet se fait donc sur l'écran d'arrivée, où rien ne presse.
   */
  await etape(page, 'Un avis lui apprend qu’on lui a écrit', 'Un avis s’affiche.');

  await avis.getByRole('link', { name: /Aller le lire/ }).click();
  await expect(page).toHaveURL(/\/messagerie/);
  await etape(page, 'L’avis conduit à la messagerie, qui est un lieu à part',
      "Madame Tremblay a répondu, et l'avis l'a dit sur l'écran où l'infirmière se trouvait, quel qu'il soit : elle n'a pas eu à ouvrir un dossier pour l'apprendre. Une réponse qui attend qu'on pense à aller la chercher attend longtemps. L'avis ne se contente pas d'annoncer, il conduit — un clic, et voici la messagerie. C'est un lieu à part, et non un bloc au bas d'un dossier : on y va pour voir ce qui attend, sans savoir d'avance de quelle personne il s'agit. Les fils sont classés par ce qui est arrivé en dernier, et ceux qui portent du non-lu se voient d'abord.");

  await page.locator('.fil').first().click();
  // Dans le fil, non dans la liste : l'aperçu de gauche reprend le même texte, et une recherche
  // sur toute la page ne saurait pas dire lequel des deux elle a trouvé.
  await expect(page.locator('ts-echanges').getByText(reponse)).toBeVisible({ timeout: 15_000 });
  await etape(page, 'Le fil s’ouvre sur le message annoncé — et l’appel part d’ici aussi',
      "Le fil s'ouvre sur le message annoncé. La conversation est partagée, non deux boîtes aux lettres séparées. Et l'appel vidéo se compose depuis ce même écran : écrire et appeler sont deux façons de joindre la même personne, elles n'ont pas à vivre à deux endroits.");

  // ------------------------------------------------------------------- Appel vidéo
  const contexteUsagere = await browser.newContext();
  const pageUsagere = await contexteUsagere.newPage();
  await seConnecter(pageUsagere, 'usagere');
  await pageUsagere.goto(`${BASE}/mon-espace/${USAGERE}`);
  await expect(pageUsagere.getByRole('heading', { level: 1 })).toBeVisible();

  await page.getByRole('button', { name: /Appeler|Appel vidéo/ }).first().click();
  await expect(page.getByRole('region', { name: 'Appel en cours' })).toBeVisible({ timeout: 30_000 });
  await etape(page, 'L’équipe appelle — l’écran de l’usagère sonne',
      "L'équipe ouvre un appel vidéo. L'écran de l'usagère sonne, et l'appel s'annonce en disant qui appelle.");

  await pageUsagere.getByRole('button', { name: 'Répondre', exact: true }).click({ timeout: 30_000 });
  await expect(pageUsagere.getByRole('region', { name: 'Appel en cours' })).toBeVisible({
    timeout: 30_000,
  });

  // La seule preuve qui compte : chacune reçoit la piste de l'autre.
  await expect
    .poll(() => pageUsagere.locator('.appel__scene video').count(), { timeout: 40_000 })
    .toBeGreaterThan(0);
  await expect
    .poll(() => page.locator('.appel__scene video').count(), { timeout: 40_000 })
    .toBeGreaterThan(0);
  await etape(page, 'Le média circule réellement entre les deux',
      "L'appel est établi, et le média circule réellement entre les deux navigateurs. Ce n'est pas une simulation : le serveur média est celui de la plateforme.");

  await expect(page.getByText(/n'est pas enregistré/)).toBeVisible();
  await etape(page, 'Aucun appel n’est enregistré — jamais, et ce n’est pas un réglage',
      "Aucun appel n'est enregistré. Ce n'est pas un réglage qu'on pourrait activer : il n'existe aucune colonne d'enregistrement dans la base, et l'absence se voit dans le schéma.");

  await page.getByRole('button', { name: 'Raccrocher' }).first().click();
  await contexteUsagere.close();
  await etape(page, 'L’appel se termine',
      "L'appel se termine, et sa durée est consignée pour la mesure de la charge.");

  // Le dossier en garde la trace : nature, durée, participants — jamais le contenu.
  const session = await ouvrirUneSessionApi('intervenante');
  const historique = await fetch(`${BASE}/api/appels/usagers/${USAGERE}?page=0&taille=5`, {
    headers: entetesDEcriture(session),
  });
  const page1 = (await historique.json()) as { total: number };
  expect(page1.total, 'l’appel laisse une trace au dossier').toBeGreaterThan(0);
});
