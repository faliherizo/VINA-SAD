import { BASE, etape, expect, montrerLEspace, ouvrirLeSegment, seConnecter, test } from './film';

/**
 * Segment 1 — qui peut faire quoi.
 *
 * <p>Huit profils, huit applications différentes. Le film le montre en dépliant les menus de
 * chacun, et l'essai le <strong>vérifie</strong> : la liste attendue est comparée à ce que la barre
 * affiche. Un écran qui apparaîtrait pour un profil qui ne doit pas l'avoir ferait échouer le film
 * plutôt que de passer inaperçu.
 */

test.describe.configure({ mode: 'serial' });

test('les espaces de chaque profil', async ({ page }) => {
  test.setTimeout(240_000);
  ouvrirLeSegment('01-profils');

  await page.goto(`${BASE}/`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await etape(page, 'Le produit, avant toute connexion',
      "Voici la page publique de VINA TÉLÉSOIN, celle qu'un visiteur voit avant toute connexion. Elle présente le produit sans rien exiger.");

  await montrerLEspace(page, 'intervenante', ['Suivi', 'Équipement']);
  await etape(page, "Intervenante — sa journée : alertes, cohorte, dossiers, tâches",
      "L'infirmière du télésuivi ouvre sa journée. Sa navigation lui donne les alertes à traiter, la cohorte qu'elle suit, les dossiers et sa file de tâches. Ce que vous voyez ici est vérifié : un écran qui apparaîtrait sans qu'elle y ait droit ferait échouer ce film.");

  await montrerLEspace(page, 'pilote', ['Suivi', 'Configuration', 'Équipement', 'Analyse']);
  await etape(page, 'Pilote clinique — protocoles, questionnaires, rapports',
      "Le pilote clinique, lui, règle les protocoles, les questionnaires et les seuils. Il lit les dossiers pour ajuster, il ne soigne pas : la distinction est portée par le serveur, pas seulement par l'écran.");

  await montrerLEspace(page, 'inscription', ['Suivi', 'Équipement']);
  await etape(page, "Agent d'inscription — le registre des usagers",
      "L'agent d'inscription tient le registre des personnes suivies. Il inscrit, il rapproche les identités, et il n'accède à aucune donnée clinique.");

  await montrerLEspace(page, 'magasinier', ['Suivi', 'Équipement']);
  await etape(page, 'Magasinier — le parc et les objets connectés, jamais un dossier',
      "Le magasinier gère le parc d'appareils et leur appairage. Aucun dossier d'usager ne lui est ouvert, et l'adresse directe lui serait refusée par le serveur.");

  /*
   * L'usagère a une barre de navigation, et ce qu'on vérifie est ce qu'elle n'y trouve pas.
   *
   * Ce scénario exigeait auparavant l'absence totale de barre. C'était la bonne règle tant que le
   * plan de navigation ne contenait rien pour les personnes du domicile ; elle est devenue un
   * piège dès qu'il en a contenu — et elle en était déjà un avant, puisqu'une usagère arrivée sur
   * son espace n'avait pas même le lien « Accueil » pour en repartir.
   *
   * L'assertion utile n'a jamais été « aucune barre » : c'est « rien de clinique dedans ». Une
   * entrée vers la cohorte, les alertes ou le registre serait le défaut réel, et l'ancienne
   * formulation ne l'aurait pas mieux détecté.
   */
  await seConnecter(page, 'usagere');
  await expect(page).toHaveURL(/\/mon-espace\//);
  const navigationDeLUsagere = page.getByRole('navigation', { name: 'Navigation principale' });
  const entrees = (await navigationDeLUsagere.allInnerTexts()).join(' ').toLowerCase();
  for (const interdit of ['cohorte', 'alerte', 'registre', 'protocole', 'parc', 'extraction']) {
    expect(entrees, `l'espace de l'usagère ne doit offrir aucune entrée « ${interdit} »`)
        .not.toContain(interdit);
  }
  await etape(page, "L'usagère — son espace, et rien d'autre",
      "La personne suivie entre dans son propre espace. Elle y transmet ses mesures et répond à ses questionnaires. Sa navigation ne porte aucune entrée clinique : ni alerte, ni seuil, ni cohorte, ni registre.");

  await seConnecter(page, 'proche');
  await page.goto(`${BASE}/mes-acces`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await etape(page, "Le proche aidant — les personnes qui l'y ont autorisé",
      "Le proche aidant ne voit que les personnes qui l'ont explicitement autorisé. C'est le consentement qui ouvre l'accès, jamais le rôle seul.");

  await seConnecter(page, 'administration');
  await page.goto(`${BASE}/accueil`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await etape(page, "L'administration des accès — aucune donnée de santé",
      "L'administration des comptes ouvre l'accès à la plateforme, et n'accède elle-même à aucune donnée de santé. Créer un compte n'est pas un acte clinique.");
});
