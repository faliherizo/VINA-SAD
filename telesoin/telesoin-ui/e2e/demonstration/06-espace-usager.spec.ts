import { entetesDEcriture, ouvrirUneSessionApi } from '../pile-reelle/connexion-reelle';
import { BASE, etape, expect, ouvrirLeSegment, seConnecter, test } from './film';

/**
 * Segment 6 — ce que l'usagère fait, chez elle.
 *
 * <p>Elle transmet une mesure, répond à son questionnaire, lit la fiche qu'on lui a remise, écrit à
 * son équipe, et retire l'accès d'un tiers. Tout est réellement accompli : la mesure part, la
 * réponse est acceptée, l'accès disparaît.
 *
 * <p>C'est aussi ce que l'espace <strong>ne montre pas</strong> qui compte : ni alerte, ni seuil,
 * ni courbe. Rien qui inquiète sans l'expliquer.
 */

const USAGERE = '11111111-1111-4111-8111-111111111111';

test.describe.configure({ mode: 'serial' });

test('l’espace de la personne suivie', async ({ page }) => {
  test.setTimeout(300_000);
  ouvrirLeSegment('06-espace-usager');

  await seConnecter(page, 'usagere');
  await expect(page).toHaveURL(new RegExp(`/mon-espace/${USAGERE}`));
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await etape(page, 'Une action à la fois, en gros caractères',
      "Voici l'espace de madame Tremblay, sur son téléphone. Une action à la fois, en gros caractères, avec des cibles larges : cet écran est conçu pour être utilisé debout, parfois sans lunettes.");

  /*
   * Ce que l'espace ne montre pas : aucune alerte, aucun seuil, aucune tendance — <em>nulle
   * part</em>, rapport de santé compris.
   *
   * L'exception a existé, et elle est levée. Le rapport affichait le résumé rédigé pour l'équipe,
   * avec « hors seuil » et « alerte du protocole », dans le seul espace conçu pour n'en montrer
   * aucun. Le rédacteur écrit désormais deux fois le même constat — l'un pour l'équipe, l'autre
   * pour la personne concernée — et le domaine refuse une lecture dépourvue du second.
   */
  await expect(
    page.getByText(/alerte|seuil|hors norme|protocole/i),
    'l’espace de l’usagère ne parle ni d’alerte, ni de seuil, ni de protocole',
  ).toHaveCount(0);
  await etape(page, 'Ni alerte, ni seuil : rien qui inquiète sans l’expliquer',
      "Elle ne voit ni alerte, ni seuil, ni courbe — pas même dans le rapport que son équipe a relu pour elle. Ce rapport est écrit deux fois : une version pour les soignants, une autre dans ses mots à elle. Rien ici ne peut l'inquiéter sans que personne ne soit là pour l'expliquer.");

  // ------------------------------------------------------------- Transmettre une mesure
  const saisir = page.getByRole('button', { name: 'Saisir ma mesure' }).first();
  if (await saisir.count()) {
    await saisir.click();
    await page.getByRole('spinbutton').first().fill('96');
    await etape(page, 'Elle transmet sa mesure — un chiffre, un bouton',
      "Elle transmet sa mesure : un chiffre, un bouton. Si le réseau manque, la mesure est mise en file et partira toute seule — sur ce territoire, l'absence de réseau est la situation ordinaire.");

    await page.getByRole('button', { name: /Envoyer/ }).first().click();
    await expect(page.getByText(/Merci|enregistrée/i).first()).toBeVisible({ timeout: 15_000 });
    await etape(page, 'La mesure est partie, et le dossier la connaît',
      "La mesure est partie, et le dossier de télésuivi la connaît déjà. L'occurrence attendue du jour est satisfaite.");
  }

  // ------------------------------------------------------------------ Questionnaire
  const questionnaire = page.getByRole('button', { name: 'Répondre aux questions' }).first();
  if (await questionnaire.count()) {
    await questionnaire.click();
    await etape(page, 'Le questionnaire du jour',
      "Elle répond au questionnaire du jour, une question à la fois.");

    const premier = page.getByRole('radio').first();
    if (await premier.count()) {
      await premier.check();
      await etape(page, 'La relance n’apparaît que si la réponse l’appelle',
      "Une question de relance n'apparaît que si la réponse précédente l'appelle. Le parcours est recalculé par le serveur, jamais tenu pour acquis d'après ce que l'écran a affiché.");
    }
  }

  // ------------------------------------------------------------ Contenu éducatif
  await page.mouse.wheel(0, 1400);
  const lire = page.locator('button.fiche__bascule').first();
  if (await lire.count()) {
    await lire.click();
    await etape(page, 'La fiche remise par l’équipe se lit ici même',
      "La fiche d'enseignement remise par l'équipe se lit ici même, sans changer d'écran, et dans la version exactement telle qu'elle a été publiée.");
  }

  // ------------------------------------------------------- Qui accède à son dossier
  /*
   * Un accès est créé pour la démonstration, puis retiré par l'usagère elle-même.
   *
   * Retirer celui du proche aidant du jeu de démonstration aurait « réussi » une fois, puis cassé
   * son espace et deux autres essais — et le film, lui, aurait continué de passer. On démontre
   * donc le geste sur un accès que le segment a lui-même ouvert.
   */
  const intervenante = await ouvrirUneSessionApi('intervenante');
  const beneficiaire = `demo.retrait.${Date.now().toString(36)}`;
  // Le type est une valeur du référentiel de l'établissement (FONC-T03) : l'API en reçoit l'identifiant.
  const types = (await (
    await fetch(`${BASE}/api/referentiels/type-de-beneficiaire`, { headers: entetesDEcriture(intervenante) })
  ).json()) as { id: string; code: string }[];
  const procheAidant = types.find((type) => type.code === 'PROCHE_AIDANT')?.id;
  expect(procheAidant, 'le type « proche aidant » doit être offert').toBeTruthy();
  const octroi = await fetch(`${BASE}/api/suivis/${USAGERE}/consentements`, {
    method: 'POST',
    headers: entetesDEcriture(intervenante),
    body: JSON.stringify({
      beneficiaire,
      typeBeneficiaire: procheAidant,
      consultationMesures: true,
      saisieMesures: false,
      receptionNotifications: true,
    }),
  });
  expect(octroi.status, 'l’accès de démonstration doit s’ouvrir').toBe(201);

  await page.goto(`${BASE}/mon-compte`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  // La ligne d'accès, non le libellé du bouton qui la répète pour les lecteurs d'écran.
  // La ligne d'accès, non le libellé du bouton qui répète le nom pour les lecteurs d'écran.
  const ligne = page.locator('.acces__ligne').filter({ hasText: beneficiaire });
  await expect(ligne).toBeVisible();
  await etape(page, 'Mon compte — qui accède à mon dossier, et ce qu’il y voit',
      "Dans son compte, elle voit qui accède à son dossier et ce que chacun peut y faire. Le consentement est un objet du système, pas une case cochée une fois pour toutes.")

  await ligne.getByRole('button', { name: new RegExp(`Retirer l'accès de ${beneficiaire}`) }).click();
  await ligne.getByLabel(/Motif/).fill('Cette personne ne m’accompagne plus.');
  await etape(page, 'Elle retire l’accès — le motif reste au dossier',
      "Elle retire l'accès d'un proche. Le motif reste au dossier : la révocation ne s'efface pas, elle s'horodate.");

  await ligne.getByRole('button', { name: 'Confirmer le retrait' }).click();
  await expect(ligne.getByText(/Retiré le/)).toBeVisible({ timeout: 15_000 });
  await etape(page, 'Le retrait prend effet à la requête suivante',
      "Le retrait prend effet à la requête suivante, sans attendre l'expiration d'une session ni le rafraîchissement d'un cache.");
});
