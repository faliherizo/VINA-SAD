import { BASE, etape, expect, ouvrirLeSegment, seConnecter, test } from './film';

/**
 * Segment 10 — l'aide qui répond, et celle qui refuse de répondre.
 *
 * <p>Deux mécanismes distincts, et c'est le point de ce segment : le <strong>guide d'usage</strong>
 * explique l'outil et ne connaît aucun dossier ; l'<strong>aide à l'interprétation</strong> lit une
 * série de mesures et écrit pour une personne soignante qui relira. Les réunir aurait fait circuler
 * du dossier là où il n'a rien à faire, pour économiser une abstraction.
 *
 * <p>Le guide refuse les questions de soin, et le film le montre : c'est la partie la moins
 * spectaculaire et la plus importante. Un mode d'emploi qui répondrait à « ce patient est-il en
 * détresse ? » donnerait un avis clinique fondé sur rien.
 */

test.describe.configure({ mode: 'serial' });

test('guide d’usage, assistant et aide à l’interprétation', async ({ page }) => {
  test.setTimeout(300_000);
  ouvrirLeSegment('10-assistance');

  await seConnecter(page, 'intervenante');

  await page.goto(`${BASE}/aide`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await etape(page, 'Le mode d’emploi, par métier',
      "Le mode d'emploi est écrit par métier. Celui de son propre métier vient en premier ; les autres restent lisibles — savoir ce que le magasinier a déjà fait explique pourquoi un appareil n'est pas encore apparié.");

  await page.getByLabel('Votre question').fill('comment escalader une alerte ?');
  await etape(page, 'Un guide qui répond à partir du mode d’emploi, et cite ses sources',
      "Une question sur l'application se pose en une phrase. Le guide répond à partir de ce mode d'emploi, et cite ce dont il tire sa réponse — pour qu'on puisse vérifier, plutôt que le croire.");

  await page.getByRole('button', { name: 'Demander' }).click();
  // La réponse porte « role=status » : c'est aussi ce qui la fait annoncer aux lecteurs d'écran.
  await expect(page.getByRole('status').first()).toBeVisible({ timeout: 45_000 });
  await etape(page, 'La réponse renvoie à l’écran, et à ce qu’on peut réellement ouvrir',
      "La réponse ne cite que ce que cette personne peut ouvrir. L'envoyer vers un écran auquel elle n'a pas droit lui ferait conclure à une panne, puisque l'aide affirme qu'il existe.");

  await page.getByRole('button', { name: 'Effacer cette réponse' }).click();
  await page.getByLabel('Votre question').fill(
      'ce patient est essoufflé, faut-il augmenter sa dose ?');
  await page.getByRole('button', { name: 'Demander' }).click();
  // L'étiquette « Question de soin » est le refus lui-même : l'attendre vaut vérification, et le
  // film échouerait si le guide se mettait à répondre.
  await expect(page.getByText('Question de soin')).toBeVisible({ timeout: 45_000 });
  await etape(page, 'Et une question de soin reçoit un refus',
      "Posez-lui une question de soin, et il refuse. C'est naturel de lui en poser une : il est sous la main. Y répondre depuis un mode d'emploi serait un avis clinique fondé sur rien — le refus est ici la bonne réponse, et la seule.",
      6000);

  await etape(page, 'Le tri passe avant la recherche, non après',
      "Ce tri s'applique avant même que le guide cherche s'il saurait répondre. C'est l'ordre qui compte : chercher d'abord, puis se demander si l'on avait le droit, revient à répondre parfois par accident.");

  await page.goto(`${BASE}/interpretations`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await etape(page, 'L’aide à l’interprétation — un autre mécanisme, un autre risque',
      "L'aide à l'interprétation, elle, lit une série de mesures. Elle n'écrit jamais au dossier et ne décide de rien : elle propose une lecture, qu'une personne soignante valide ou écarte, et son avis porte la marque du modèle qui l'a produit.");

  await etape(page, 'Le moteur local est le défaut : rien ne sort du parc',
      "Par défaut, le modèle est local : aucun renseignement de santé ne quitte le parc informatique de l'établissement. Passer à un modèle distant est une décision d'établissement, prise explicitement — et elle ne suffit pas : chaque personne doit y consentir, et son refus l'emporte sur la configuration.");

  await page.goto(`${BASE}/messagerie`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await etape(page, 'La messagerie — un fil partagé, jamais une conversation privée',
      "La messagerie est un fil partagé avec l'équipe de soins, non une conversation privée. Qui le lira est écrit à l'écran : une personne suivie doit savoir qui verra ce qu'elle écrit avant de l'écrire.");
});
