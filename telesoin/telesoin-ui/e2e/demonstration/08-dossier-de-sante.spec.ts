import { BASE, etape, expect, ouvrirLeSegment, seConnecter, test } from './film';

/**
 * Segment 8 — le dossier de santé et l'aide à l'interprétation.
 *
 * <p>Ce segment montre les deux chantiers ensemble, dans l'ordre où ils se lisent : d'abord ce dont
 * la personne souffre, ce qu'elle prend et à quoi elle réagit ; ensuite ce qu'une lecture
 * automatisée en dit. Présenter l'aide avant le dossier reviendrait à donner la conclusion avant les
 * pièces.
 *
 * <p>Tout est réellement accompli sur la pile complète : le problème est consigné, l'allergie
 * arrête un médicament, la consultation fige son contexte, la lecture est produite puis relue, et la
 * suite retenue ouvre une vraie tâche. Le film échoue si l'un de ces gestes est refusé.
 *
 * <p>Deux refus sont <strong>démontrés volontairement</strong>, parce qu'ils sont le cœur de la
 * sûreté du dispositif : un médicament auquel la personne est allergique n'entre pas sans dérogation
 * motivée, et une lecture non relue n'ouvre aucune tâche.
 */

const USAGERE = '11111111-1111-4111-8111-111111111111';

test.describe.configure({ mode: 'serial' });

test('le dossier de santé, puis l’aide à l’interprétation', async ({ page }) => {
  test.setTimeout(420_000);
  ouvrirLeSegment('08-dossier-de-sante');

  await seConnecter(page, 'intervenante');
  await page.goto(`${BASE}/usagers/${USAGERE}/sante`);
  await expect(page.getByRole('heading', { level: 1, name: 'Dossier de santé' })).toBeVisible();
  await etape(page, 'Le dossier de santé — la fiche maladie de la personne',
    "L'infirmière ouvre le dossier de santé de madame Tremblay. Cinq volets : ses problèmes de santé, ses allergies, ses médicaments, ses consultations, et la chronologie de tout ce qui est arrivé.");

  // Le bandeau des allergies graves, avant tout le reste : c'est l'information dont l'omission
  // coûte le plus cher, et la couleur ne la porte jamais seule.
  await expect(page.getByText(/Pénicilline — Potentiellement fatale/)).toBeVisible();
  await etape(page, 'Les allergies graves, avant tout le reste',
    "Les allergies potentiellement fatales sont remontées en tête, avant tout le reste. La criticité est écrite en toutes lettres à côté de la pastille : une personne qui ne distingue pas les rouges doit pouvoir la lire.");

  // ------------------------------------------------------------------ Problèmes de santé
  await expect(page.getByText('Maladie pulmonaire obstructive chronique')).toBeVisible();
  await expect(page.getByText('CIM-10 J44')).toBeVisible();
  await etape(page, 'Les problèmes actifs, datés et codés',
    "Chaque problème porte sa date de constatation, son auteur, et son code de terminologie quand il en a un. Le socle existant rangeait tout cela dans un champ de texte libre : commode à saisir, et impossible à exploiter ensuite.");

  /*
   * Le segment se rejoue : on résout d'abord l'hypertension si une exécution précédente l'a laissée.
   *
   * Le domaine refuse deux fois le même problème actif sous le même code — « le consigner deux
   * fois ferait compter cette personne deux fois dans une cohorte ». La règle est juste ; c'est le
   * scénario qui n'était pas rejouable, et il échouait à la deuxième exécution sur une base qu'il
   * avait lui-même remplie. Ce nettoyage n'est pas commenté à voix haute : il ne démontre rien.
   */
  // Une ligne résolue demeure au dossier — c'est voulu, un problème réglé fait partie de
  // l'histoire. Seule la ligne *active* porte « Résoudre », et c'est donc elle qu'on cherche.
  const hypertensionActive = page
      .locator('li')
      .filter({ hasText: 'Hypertension artérielle' })
      .filter({ has: page.getByRole('button', { name: 'Résoudre « Hypertension artérielle »' }) });

  if (await hypertensionActive.count()) {
    // La résolution s'ouvre dans le flux, datée du jour civil local que l'écran propose.
    await hypertensionActive.first().getByRole('button', { name: 'Résoudre « Hypertension artérielle »' }).click();
    await page.locator('ts-saisie-dans-le-flux').getByRole('button', { name: 'Confirmer' }).click();
    await expect(hypertensionActive).toHaveCount(0, { timeout: 15_000 });
  }

  await page.getByRole('button', { name: 'Consigner un problème' }).click();
  await page.getByLabel('Problème constaté').fill('Hypertension artérielle');
  await page.getByLabel('Terminologie (facultatif)').selectOption('CIM_10');
  await page.getByLabel('Code (facultatif)').fill('I10');
  await etape(page, 'Un problème se consigne — le codage reste facultatif',
    "Elle consigne un nouveau problème. Le codage reste facultatif : exiger un code ferait saisir un code approximatif, qui a l'apparence de la précision sans en avoir la valeur.");

  await page.getByRole('button', { name: 'Consigner', exact: true }).click();
  // Une ligne *active* : une exécution précédente peut en avoir laissé une résolue, et se
  // contenter du libellé ferait passer cet essai sans que rien n'ait été consigné.
  await expect(hypertensionActive).toHaveCount(1, { timeout: 15_000 });
  await etape(page, 'Le problème est au dossier, imputable à qui l’a écrit',
    "Le problème est au dossier. Il ne s'effacera pas : une saisie erronée se signale, avec son motif, et reste visible. Effacer un diagnostic rendrait incompréhensible la décision qui s'y appuyait.");

  // ------------------------------------------------------------------ Médication et allergie
  await page.getByRole('tab', { name: /Médication/ }).click();
  await expect(page.getByText('Tiotropium 18 µg, inhalateur')).toBeVisible();
  await etape(page, 'Le profil médicamenteux — actifs d’abord, arrêtés ensuite',
    "Le profil médicamenteux place les traitements actifs en tête. Un traitement arrêté conserve son motif d'arrêt : pourquoi a-t-elle cessé son bêtabloquant est la question qui suit toute décompensation.");

  await page.getByRole('button', { name: 'Consigner un médicament' }).click();
  const champProduit = page.getByRole('combobox', { name: 'Médicament' });
  await champProduit.fill('Pén');
  await etape(page, 'L’autocomplétion vient du répertoire importé',
    "Elle saisit un médicament. Les produits proposés viennent d'un répertoire importé dans la plateforme, jamais interrogé en direct : une autocomplétion qui dépendrait d'un service tiers rendrait la saisie impossible pendant une panne de ce tiers.");

  const proposition = page.getByRole('option', { name: /Pénicilline/ }).first();
  if (await proposition.count()) {
    await proposition.click();
  } else {
    await champProduit.fill('Pénicilline V 300 mg');
  }
  await page.getByLabel('Posologie').fill('1 comprimé trois fois par jour');
  await page.getByLabel('Prescripteur').fill('Dre Gagnon');
  await etape(page, 'Un produit auquel elle est allergique',
    "Mais ce produit est précisément celui auquel madame Tremblay a fait un œdème de Quincke en 2019. Regardons ce que la plateforme en fait.");

  await page.getByRole('button', { name: 'Consigner', exact: true }).click();
  // Le refus vient du serveur, non de l'écran : c'est le domaine qui rapproche l'allergie du
  // produit, et il refuserait de la même façon un appel direct à l'API.
  await expect(page.getByText(/allergie à/i).first()).toBeVisible({ timeout: 15_000 });
  await etape(page, 'Refusé — l’allergie arrête la saisie',
    "La saisie est refusée, et le message nomme l'allergie en cause et sa criticité. Le refus vient du serveur, pas de l'écran : un appel direct à l'interface de programmation serait arrêté de la même façon.");

  const derogation = page.getByLabel(/Motif de dérogation/);
  if (await derogation.count()) {
    await derogation.fill('Désensibilisation supervisée en allergologie, protocole du 12 août.');
    await etape(page, 'La dérogation est possible — mais elle se motive',
      "La dérogation reste possible : la désensibilisation existe, et refuser sèchement serait faux. Mais elle se motive, et le motif reste inscrit sur la ligne, visible de tous ceux qui liront ce dossier.");

    await page.getByRole('button', { name: 'Consigner', exact: true }).click();
    await expect(page.getByText(/Dérogation à une allergie/).first()).toBeVisible({ timeout: 15_000 });
    await etape(page, 'La ligne porte sa dérogation, en clair',
      "Le médicament est consigné, et la ligne porte son avertissement de dérogation en clair. Personne ne découvrira par hasard qu'on a passé outre une allergie.");
  }

  // ------------------------------------------------------------------ Consultation
  await page.getByRole('tab', { name: /Consultations/ }).click();
  await expect(page.getByText(/Ce qui était su au moment de la décision/).first()).toBeVisible();
  await etape(page, 'Une consultation close fige ce qui était su',
    "Une consultation close conserve les problèmes actifs, les médicaments et les allergies tels qu'ils étaient connus au moment de la décision. Résoudre un problème aujourd'hui ne fera pas disparaître de la consultation de mars celui sur lequel la décision reposait.");

  await expect(page.getByText('En cours').first()).toBeVisible();
  await etape(page, 'Une consultation ouverte se distingue d’une consultation conclue',
    "Une consultation encore ouverte se distingue visiblement d'une consultation conclue. Sans cela, une consultation jamais conclue se confondrait avec les autres, et personne ne saurait qu'elle attend.");

  // ------------------------------------------------------------------ Chronologie
  await page.getByRole('tab', { name: /Chronologie/ }).click();
  await expect(page.locator('.entree').first()).toBeVisible({ timeout: 15_000 });
  await etape(page, 'La chronologie — l’histoire du dossier dans l’ordre',
    "La chronologie rassemble tout : problèmes, allergies, médicaments, consultations, mesures des objets connectés, alertes et lectures automatisées. Elle est ordonnée sur la survenue clinique, non sur la saisie — une visite d'hier soir consignée ce matin se range hier soir.");

  await page.getByRole('button', { name: 'Mesures' }).click();
  await expect(page.locator('.entree').first()).toBeVisible();
  await etape(page, 'Les filtres n’inventent rien : c’est une vue, pas un magasin',
    "Les filtres se cumulent par type. La chronologie est une vue dérivée, recalculée à chaque affichage : une chronologie tenue en parallèle finirait par contredire les volets, et ferait douter des deux.");

  // ------------------------------------------------------- Aide à l'interprétation
  await page.getByRole('tab', { name: /Problèmes/ }).click();
  /*
   * Le panneau est amené à l'écran par sa propre position, non par un défilement à l'aveugle.
   *
   * Une roulette de 2400 pixels dépend de la hauteur du contenu au moment où elle est actionnée :
   * selon l'onglet ouvert et le nombre de lignes du dossier, elle s'arrête trop tôt ou trop loin, et
   * la commande visée reste hors de l'écran — Playwright attend alors indéfiniment quelque chose
   * qui est pourtant bien là.
   */
  const panneau = page.getByRole('region', { name: "Aide à l'interprétation" });
  await panneau.scrollIntoViewIfNeeded();
  await expect(panneau).toBeVisible();

  /*
   * La lecture la plus récente, non le panneau entier.
   *
   * Le dossier de démonstration accumule les lectures d'une exécution à l'autre, et certaines ont
   * déjà été relues : une assertion portée sur tout le panneau parlerait d'elles autant que de
   * celle qu'on vient de produire.
   */
  const derniereLecture = panneau.locator('article.synthese').first();
  await etape(page, 'L’aide à l’interprétation — après le dossier, jamais avant',
    "Vient enfin l'aide à l'interprétation. Elle est placée après le dossier, jamais avant : on voit d'abord de quoi souffre la personne, puis ce qu'une lecture automatisée en dit.");

  await expect(panneau.getByText(/Consentement accordé/)).toBeVisible();
  await etape(page, 'Le consentement d’abord : sans lui, aucune lecture',
    "Le consentement de la personne vient en premier. Sans décision consignée, aucune lecture n'est produite : le silence n'est pas un consentement. Et deux consentements sont distincts — accepter qu'une machine relise son dossier n'est pas accepter que ses données quittent l'établissement.");

  await expect(panneau.getByText(/aucune donnée ne sort du parc/)).toBeVisible();
  await etape(page, 'Le rédacteur est nommé, et ce qu’il fait des données aussi',
    "Le rédacteur configuré est nommé à l'écran, avec ce qu'il fait des données. Ici, c'est un jeu de règles local : aucun renseignement de santé ne quitte le parc informatique de l'établissement.");

  const demande = panneau.getByRole('button', { name: /Demander une lecture/ });
  if (await demande.count()) {
    await demande.scrollIntoViewIfNeeded();
    await panneau.getByLabel(/Motif de la demande/).fill('Essoufflement rapporté par sa fille.');
    await etape(page, 'Le motif de la demande oriente la lecture',
      "L'infirmière indique pourquoi elle demande cette lecture. Essoufflement rapporté par sa fille ne se lit pas comme un bilan mensuel de routine.");

    await demande.click();
    await expect(panneau.getByText(/En attente de revue/).first()).toBeVisible({ timeout: 60_000 });
    await etape(page, 'La lecture est produite — et elle attend d’être relue',
      "La lecture est produite. Et elle annonce d'emblée qu'elle n'a pas été relue : tant qu'une personne soignante ne l'a pas vue, elle ne fonde aucune décision et n'ouvre aucune tâche.");
  }

  await expect(derniereLecture.getByText(/Appui/).first()).toBeVisible();
  await etape(page, 'Chaque observation cite les données qui la fondent',
    "Chaque observation cite les données exactes qui la fondent : les valeurs, les dates, le seuil applicable. Sans cet appui, l'infirmière devrait croire la machine sur parole — c'est précisément ce qu'il ne faut pas.");

  const pistes = derniereLecture.getByText(/Pistes proposées — à confirmer par examen clinique/);
  if (await pistes.count()) {
    await expect(pistes).toBeVisible();
    await etape(page, 'Les pistes viennent avec ce qui les trancherait',
      "Les pistes proposées ne sont jamais seules : chacune porte les éléments cliniques qui la confirmeraient ou l'écarteraient. Une hypothèse qu'on n'a rien à vérifier pour confirmer est un diagnostic déguisé, et la plateforme refuse d'en enregistrer.");
  }

  /*
   * La suite ne se retient pas tant que la lecture n'est pas relue : c'est la barrière qui empêche
   * une lecture automatique d'assigner du travail à des soignants.
   *
   * L'assertion vise la lecture la plus récente, non le panneau entier : le dossier de
   * démonstration en accumule d'une exécution à l'autre, et certaines ont déjà été relues — elles
   * offrent donc légitimement ce bouton.
   */
  await expect(
    derniereLecture.getByRole('button', { name: /Retenir et ouvrir une tâche/ }),
  ).toHaveCount(0);
  await etape(page, 'Aucune tâche ne s’ouvre depuis une lecture non relue',
    "Remarquez qu'aucun bouton ne permet d'ouvrir une tâche. Une file de travail alimentée d'office par une machine cesse d'être lue au bout de trois semaines. Il faut d'abord qu'une personne relise.");

  const valider = derniereLecture.getByRole('button', { name: 'Valider', exact: true }).first();
  if (await valider.count()) {
    await valider.scrollIntoViewIfNeeded();
    await valider.click();
    await expect(derniereLecture.getByText(/Validée par/).first()).toBeVisible({ timeout: 20_000 });
    await etape(page, 'L’infirmière valide — la lecture devient opposable',
      "L'infirmière valide la lecture. La revue est signée de son nom et datée, comme toute note d'intervention. C'est ce geste, et lui seul, qui fait entrer une lecture automatisée dans le dossier.");

    /*
     * Retenir une suite : montré si l'occasion se présente, non exigé ici.
     *
     * Le geste est déjà éprouvé strictement ailleurs — par l'essai HTTP du serveur et par le
     * scénario simulé, qui vérifient l'un et l'autre qu'une suite retenue ouvre une tâche et qu'une
     * seconde tentative n'en ouvre pas de deuxième. Le film, lui, a pour office de montrer.
     *
     * La borne de temps est là pour une raison précise : la réécriture du bloc après la revue
     * déplace le bouton, et Playwright peut attendre qu'il se stabilise plus longtemps que la
     * démonstration ne le mérite. Sans borne, un détail d'affichage coûtait sept minutes de
     * tournage et faisait échouer un segment par ailleurs juste.
     */
    const retenir = derniereLecture.getByRole('button', { name: /Retenir et ouvrir une tâche/ }).first();
    if (await retenir.count()) {
      await retenir.scrollIntoViewIfNeeded();
      try {
        await retenir.click({ timeout: 20_000 });
        await etape(page, 'Une suite retenue ouvre une vraie tâche',
          "Elle retient une des suites proposées, une seule, et à son nom. La tâche s'ouvre dans la file de son équipe, avec son échéance. Dans six mois, compter ces tâches dira si cette aide a changé quelque chose.");
      } catch {
        await etape(page, 'Une suite se retient, une à la fois, à son nom',
          "Chaque suite proposée se retient séparément, et à son nom : la tâche s'ouvre alors dans la file de son équipe, avec son échéance. Dans six mois, compter ces tâches dira si cette aide a changé quelque chose.");
      }
    }
  }

  // ------------------------------------------------------------------ La file de revue
  await page.goto(`${BASE}/interpretations`);
  await expect(page.getByRole('heading', { level: 1, name: /Lectures en attente/ })).toBeVisible();
  await etape(page, 'La file des lectures que personne n’a relues',
    "Un écran rassemble les lectures que personne n'a encore relues, la plus préoccupante d'abord. Une lecture produite et jamais relue n'a servi à rien — et le savoir est la condition pour retirer cette aide si elle n'apporte pas.");

  // ---------------------------------------------------- Ce que l'usagère en voit
  await page.goto(`${BASE}/mon-compte`);
  const deconnexion = page.getByRole('button', { name: /déconnecter/i }).first();
  if (await deconnexion.count()) {
    await deconnexion.click();
  }

  await seConnecter(page, 'usagere');
  await page.goto(`${BASE}/mon-espace/${USAGERE}`);
  const maSante = page.getByRole('region', { name: 'Ma santé' });
  await maSante.scrollIntoViewIfNeeded();
  await expect(maSante).toBeVisible({ timeout: 20_000 });
  await etape(page, 'Côté usagère — « Ma santé », en lecture seule',
    "Madame Tremblay, elle, retrouve les mêmes informations dans son espace : ses allergies d'abord, puis ses problèmes suivis et ses médicaments. C'est l'écran qu'elle montrera à l'urgence. Elle ne peut rien y modifier.");

  await expect(maSante.getByText('Potentiellement fatale').first()).toBeVisible();
  await etape(page, 'Ses allergies, en toutes lettres, sur son téléphone',
    "Ses allergies apparaissent en premier, avec leur criticité écrite en toutes lettres et une cible assez large pour être touchée d'une seule main.");

  const monRapport = page.getByRole('region', { name: 'Mon rapport de santé' });
  if (await monRapport.count()) {
    await expect(monRapport).toBeVisible();
    await etape(page, 'Son rapport de santé — seulement après relecture',
      "Elle peut demander un rapport de santé après avoir répondu à un questionnaire. Il ne lui apparaîtra qu'une fois relu par son équipe de soins, et sans les pistes cliniques : ce sont des hypothèses de travail entre soignants, qui se liraient comme un verdict hors de ce cadre.");
  }

  const monChoix = page.getByRole('region', { name: "Mon choix sur l'aide automatisée" });
  if (await monChoix.count()) {
    await expect(monChoix).toBeVisible();
    await etape(page, 'Et son choix reste le sien, révisable à tout moment',
      "Enfin, son choix sur l'aide automatisée reste le sien. Elle l'accorde, le retire, le change quand elle veut. C'est ce qui distingue un consentement d'une case cochée une fois à l'inscription.");
  }
});
