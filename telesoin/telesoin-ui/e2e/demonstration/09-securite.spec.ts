import { BASE, etape, expect, ouvrirLeSegment, seConnecter, test } from './film';

/**
 * Segment 9 — comment on entre, et comment on ne rentre pas.
 *
 * <p>Ce segment montre ce que le film ne montrait pas : la plateforme reposait sur un mot de passe
 * seul. Il montre le second facteur inscrit <em>pour de bon</em> — le secret est produit par le
 * serveur, le code est calculé ici comme le ferait le téléphone de la personne, et le serveur
 * l'accepte —, puis les questions de récupération, dont l'objet est justement de <strong>ne pas
 * être un facteur</strong>.
 *
 * <p>Rien n'est simulé. Si l'inscription cessait de fonctionner, ce segment échouerait et le film
 * ne s'assemblerait pas — c'est ce qui distingue une démonstration exécutée d'une visite guidée.
 */

test.describe.configure({ mode: 'serial' });

/**
 * Le code temporel, calculé comme le ferait l'application d'authentification.
 *
 * <p>Écrit ici plutôt qu'emprunté au serveur : ce que le film doit démontrer est justement qu'un
 * calcul indépendant, fait ailleurs, tombe sur la même valeur. Reprendre le code du serveur ne
 * prouverait que sa cohérence avec lui-même.
 */
async function codeTemporel(secret: string, decalageDePas = 0): Promise<string> {
  const { createHmac } = await import('node:crypto');

  const alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
  let bits = '';
  for (const caractere of secret.replace(/[\s=]/g, '').toUpperCase()) {
    bits += alphabet.indexOf(caractere).toString(2).padStart(5, '0');
  }
  const octets = Buffer.from(
    (bits.match(/.{8}/g) ?? []).map((huit) => parseInt(huit, 2)),
  );

  const pas = Math.floor(Date.now() / 1000 / 30) + decalageDePas;
  const compteur = Buffer.alloc(8);
  compteur.writeBigUInt64BE(BigInt(pas));

  const empreinte = createHmac('sha1', octets).update(compteur).digest();
  const depart = empreinte[empreinte.length - 1] & 0x0f;
  const tronque = empreinte.readUInt32BE(depart) & 0x7fffffff;
  return (tronque % 1_000_000).toString().padStart(6, '0');
}

test('second facteur et questions de récupération', async ({ page }) => {
  test.setTimeout(300_000);
  ouvrirLeSegment('09-securite');

  await seConnecter(page, 'pilote');
  await page.goto(`${BASE}/mon-compte`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await etape(page, 'Mon compte — ce que chacun règle pour lui-même',
      "Chacun règle sa propre sécurité, depuis son compte. Une administration ne peut pas inscrire un second facteur à la place de quelqu'un : elle ne pourrait que le retirer, et ce geste-là est journalisé.");

  // Un compte peut porter un facteur d'une exécution précédente : le retirer d'abord rend le
  // segment rejouable, et c'est aussi ce qu'une personne fait quand elle change de téléphone.
  const desarmer = page.getByRole('button', { name: /Retirer le second facteur/ });
  if (await desarmer.count()) {
    await desarmer.click();
    // Rechargé plutôt qu'attendu sur place : ce nettoyage n'est pas ce que le film démontre, et
    // un rechargement le rend insensible à une lenteur du serveur au démarrage.
    await expect(async () => {
      await page.reload();
      await expect(page.getByRole('button', { name: 'Activer le second facteur' })).toBeVisible({
        timeout: 5_000,
      });
    }).toPass({ timeout: 60_000 });
  }

  await page.getByRole('button', { name: 'Activer le second facteur' }).click();
  const cle = page.getByLabel('Clé à recopier');
  await expect(cle).toBeVisible({ timeout: 15_000 });
  await etape(page, 'Le serveur remet une clé — aucun code graphique',
      "Le serveur produit une clé et la remet une seule fois. Elle est affichée en clair, groupée par quatre, et non sous forme de code graphique : un code que nous ne saurions pas relire serait invérifiable.");

  const secret = ((await cle.textContent()) ?? '').replace(/\s/g, '');
  expect(secret.length, 'la clé remise par le serveur').toBeGreaterThan(15);

  await page.getByLabel('Code affiché par l’application').or(
    page.getByLabel("Code affiché par l'application"),
  ).fill(await codeTemporel(secret));
  await etape(page, 'La preuve d’abord : rien n’est actif tant que le code n’est pas juste',
      "Le code est calculé ici, exactement comme le ferait le téléphone de la personne. Tant qu'il n'a pas été fourni, rien ne change : sans cette preuve, une inscription ratée enfermerait quelqu'un hors de son propre compte.");

  await page.getByRole('button', { name: 'Confirmer' }).click();
  await expect(page.getByRole('button', { name: 'Je les ai notés' })).toBeVisible({
    timeout: 20_000,
  });
  await etape(page, 'Huit codes de secours, remis une seule fois',
      "Le facteur est actif. Huit codes de secours sont remis, une seule fois : ils sont conservés sous forme d'empreinte, comme un mot de passe, et chacun ne sert qu'une fois. C'est la sortie prévue le jour où le téléphone est perdu.");

  await page.getByRole('button', { name: 'Je les ai notés' }).click();

  await page.getByRole('heading', { name: 'Questions de récupération' }).scrollIntoViewIfNeeded();
  await etape(page, 'Les questions de récupération — ce qu’elles ne sont pas',
      "Les questions de récupération ne sont pas un second facteur, et ne doivent jamais le devenir. Une connaissance partagée se devine : un proche de longue date répondrait souvent juste. Elles servent à une seule chose, gager une demande que l'administration achève.");

  await etape(page, 'Rédigées par l’intéressé, jamais choisies dans une liste',
      "Les questions sont écrites par la personne elle-même. Une liste imposée conduit toujours au nom de jeune fille de la mère, dont la réponse figure dans un acte d'état civil. Les réponses, elles, sont conservées sous forme d'empreinte et ne sont jamais réaffichées.");

  /*
   * Le facteur est retiré avant la suite, et ce n'est pas seulement de l'hygiène de scénario.
   *
   * C'est le geste qu'on fait en changeant de téléphone, et il doit être à portée de la personne
   * elle-même. Le laisser en place ferait aussi échouer les segments suivants, qui se connectent
   * avec ce compte — un film dont chaque segment dépend des restes du précédent échoue dans un
   * ordre et passe dans un autre, ce qui est la pire façon d'échouer.
   */
  await page.getByRole('button', { name: /Retirer le second facteur/ }).click();
  await expect(page.getByRole('button', { name: 'Activer le second facteur' })).toBeVisible({
    timeout: 15_000,
  });
  await etape(page, 'On change de téléphone : on retire, on réinscrit',
      "On change de téléphone. Chacun retire son propre facteur et le réinscrit sur le nouvel appareil, sans passer par personne. La clé précédente cesse alors de valoir, et les codes de secours avec elle.");

  await seConnecter(page, 'administration');
  await page.goto(`${BASE}/administration`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await etape(page, 'Côté administration : vérifier, non déverrouiller',
      "Du côté de l'administration, on peut poser les questions de quelqu'un au téléphone et lire un verdict. On ne peut ni voir les réponses, ni rouvrir le compte d'un clic : rétablir un accès reste un geste humain, tracé, qui suit la vérification au lieu de la remplacer.");

  // Les deux gestes sont là, et l'essai le vérifie : un film qui montrerait un écran de refus
  // d'accès en le commentant comme une fonctionnalité serait pire qu'un film qui l'omet.
  await expect(page.getByRole('button', { name: /Vérifier l.identité/ }).first()).toBeVisible();
  await expect(page.getByRole('button', { name: /Désarmer le second facteur/ }).first())
      .toBeVisible();
  await etape(page, 'Le retrait d’un facteur est possible — et journalisé',
      "Une administration peut désarmer un second facteur : un téléphone se perd, et personne ne doit rester enfermé dehors. Ce geste ramène volontairement un compte au mot de passe seul ; il est donc inscrit au journal, avec son auteur.");
});
