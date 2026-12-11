import { Page, expect, test } from '@playwright/test';

import DONNEES from './donnees/section-03.json' with { type: 'json' };
import { namACleFausse, personneFictive } from './librairie/nam-ovh';
import { EXECUTION, casOvh, ouvrir, seConnecter, suffixe } from './librairie/ovh';

/**
 * Campagne OVH, section 3 (campagne-ovh.md) : dossier de l'usager. Les fiches créées sont fictives et suffixées;
 * ce qui est ajouté à la fiche de démonstration en est retiré avant la fin du cas.
 */

const texte = (valeur: unknown): string => String(valeur);
const USAGER = DONNEES.usagerDeDemonstration;
const PDF = Buffer.from('%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj 2 0 obj<</Type/Pages/Count 0/Kids[]>>endobj\ntrailer<</Root 1 0 R>>\n%%EOF\n');
const JPEG = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10, 0x4a, 0x46, 0x49, 0x46, 0x00, 0x01, 0xff, 0xd9]);

async function ouvrirLaFiche(page: Page, section = 'fiche'): Promise<void> {
  await page.goto(`/usagers/${USAGER.identifiant}/${section}`, { waitUntil: 'domcontentloaded' });
  await expect(page.getByRole('heading', { level: 1, name: USAGER.nom })).toBeVisible();
}

const ficheSad = (page: Page) => page.getByRole('region', { name: 'Fiche SAD' });

async function enregistrerLaFiche(page: Page): Promise<void> {
  await ficheSad(page).getByRole('button', { name: 'Enregistrer la fiche' }).click();
  await expect(ficheSad(page).getByRole('button', { name: 'Modifier la fiche' })).toBeVisible();
}

/**
 * Retire de la fiche de démonstration les rangées (adresses, personnes-ressources) dont le champ commence par le
 * texte du cas : celle de l'exécution, et celles qu'une exécution interrompue aurait laissées.
 */
async function retirerLesRangees(page: Page, groupeNom: string, champ: string, debut: string, bouton: RegExp): Promise<void> {
  // La fiche se relit après chaque essai : un enregistrement qui n'aurait rien retiré se voit, et se reprend.
  await expect(async () => {
    await retirerUneFois(page, groupeNom, champ, debut, bouton);
    await expect(ficheSad(page)).not.toContainText(debut, { timeout: 3_000 });
  }).toPass({ timeout: 90_000 });
}

async function retirerUneFois(page: Page, groupeNom: string, champ: string, debut: string, bouton: RegExp): Promise<void> {
  await ouvrirLaFiche(page);
  // La fiche SAD se charge après le titre : on attend son contenu avant de décider qu'il n'y a rien à retirer.
  await expect(ficheSad(page).getByRole('heading', { name: groupeNom, exact: true })).toBeVisible();
  await page.waitForLoadState('networkidle');
  if (!(await ficheSad(page).getByText(debut).first().isVisible())) return;
  await ficheSad(page).getByRole('button', { name: 'Modifier la fiche' }).click();
  const groupe = page.getByRole('group', { name: groupeNom, exact: true });
  await expect(groupe.getByLabel(champ, { exact: true }).first()).toBeVisible();
  // Par l'étiquette : le nom d'une personne-ressource est un champ à suggestions (combobox), pas une zone de texte.
  for (let essai = 0; essai < 10; essai++) {
    // Toutes les valeurs d'un coup : une rangée se retire par son rang, sans attendre champ par champ.
    const valeurs = await groupe.getByLabel(champ, { exact: true })
      .evaluateAll((champs) => champs.map((element) => (element as HTMLInputElement).value));
    const rang = valeurs.findIndex((valeur) => valeur.startsWith(debut));
    if (rang < 0) break;
    await groupe.getByRole('button', { name: bouton }).nth(rang).click();
  }
  await enregistrerLaFiche(page);
}

async function nouvelleFiche(page: Page, nom: string, prenom: string, nam: string, naissance: string): Promise<void> {
  await page.getByRole('button', { name: 'Nouvelle fiche' }).click();
  await page.getByLabel("Numéro d'assurance maladie", { exact: true }).fill(nam);
  await page.getByLabel('Nom de famille').fill(nom);
  await page.getByLabel('Prénom').fill(prenom);
  await page.getByLabel('Date de naissance').fill(naissance);
}

test.describe('Section 3 — dossier de l’usager (OVH)', () => {
  casOvh(DONNEES, 'OVH-3.1-1', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'inscription');
    await dire('ouvrir');
    await ouvrir(page, '/registre-usagers', 'Usagers');
    const personne = personneFictive(EXECUTION, 1);
    const prenom = suffixe(texte(donnees['prenom']));
    await dire('saisir');
    await nouvelleFiche(page, texte(donnees['nom']), prenom, namACleFausse(personne.nam), personne.dateDeNaissance);
    await dire('refus');
    await expect(page.getByText(texte(donnees['refus']))).toBeVisible();
    await expect(page.getByRole('button', { name: 'Créer la fiche' })).toBeDisabled();
    await dire('corriger');
    await page.getByLabel("Numéro d'assurance maladie", { exact: true }).fill(personne.nam);
    await expect(page.getByRole('button', { name: 'Créer la fiche' })).toBeEnabled();
    const creation = page.waitForResponse((r) => r.request().method() === 'POST' && /\/api\/registre-usagers$/.test(new URL(r.url()).pathname));
    await dire('creer');
    await page.getByRole('button', { name: 'Créer la fiche' }).click();
    expect((await creation).status(), 'la fiche est créée').toBe(201);
    await expect(page.getByText(new RegExp(`${texte(donnees['nom'])}, ${prenom}`)).first()).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-3.1-2', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'inscription');
    await dire('ouvrir');
    await ouvrir(page, '/registre-usagers', 'Usagers');
    const personne = personneFictive(EXECUTION, 2);
    const prenom = suffixe(texte(donnees['prenom']));
    const creer = async (): Promise<string> => {
      await nouvelleFiche(page, texte(donnees['nom']), prenom, personne.nam, personne.dateDeNaissance);
      const reponse = page.waitForResponse((r) => r.request().method() === 'POST' && /\/api\/registre-usagers$/.test(new URL(r.url()).pathname));
      await page.getByRole('button', { name: 'Créer la fiche' }).click();
      const recue = await reponse;
      expect(recue.status()).toBe(201);
      return ((await recue.json()) as { identifiant: string }).identifiant;
    };
    await dire('creer');
    const premiere = await creer();
    // Le NAM est la clé du registre : la seconde saisie reprend la fiche existante, elle n'en crée pas une autre.
    await dire('encore');
    expect(await creer(), 'un seul dossier par NAM').toBe(premiere);
    await dire('fiche');
    await page.goto(`/usagers/${premiere}/fiche`, { waitUntil: 'domcontentloaded' });
    await expect(page.getByRole('heading', { level: 1, name: `${texte(donnees['nom'])}, ${prenom}` })).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-3.1-3', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'pilote');
    await dire('ouvrir');
    await ouvrir(page, texte(donnees['chemin']), texte(donnees['titreEcran']));
    const aDecider = page.getByRole('region').filter({ has: page.getByRole('button', { name: 'Fusionner' }) });
    await dire('etat');
    if ((await aDecider.count()) > 0) {
      await expect(aDecider.first().getByRole('button', { name: 'Fusionner' }), 'aucune fusion sans motif').toBeDisabled();
    } else {
      await expect(page.getByText('Aucun doublon à décider.')).toBeVisible();
    }
    await dire('decides');
    await page.getByLabel('Afficher aussi les doublons déjà décidés').check();
    await expect(page.getByLabel('Afficher aussi les doublons déjà décidés')).toBeChecked();
  });

  casOvh(DONNEES, 'OVH-3.2-1', async ({ page, dire }) => {
    await seConnecter(page, 'intervenante');
    await dire('ouvrir');
    await ouvrirLaFiche(page);
    const identite = page.getByRole('region', { name: 'Identité et coordonnées' });
    await dire('masque');
    await identite.scrollIntoViewIfNeeded();
    await expect(identite).toContainText(`se terminant par ${USAGER.namMasque}`);
    await expect(identite).not.toContainText(USAGER.namFormate);
    await dire('afficher');
    await identite.getByRole('button', { name: 'Afficher le NAM' }).click();
    await expect(identite).toContainText(USAGER.namFormate);
    await expect(identite).toContainText('consigné au journal des accès');
  });

  casOvh(DONNEES, 'OVH-3.2-2', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'intervenante');
    await dire('ouvrir');
    await ouvrirLaFiche(page);
    const nom = suffixe(texte(donnees['nom']));
    try {
      await dire('modifier');
      await ficheSad(page).getByRole('button', { name: 'Modifier la fiche' }).click();
      const groupe = page.getByRole('group', { name: 'Personnes-ressources' });
      await groupe.getByRole('button', { name: 'Ajouter une personne-ressource' }).click();
      await dire('saisir');
      await groupe.getByLabel('Nom', { exact: true }).last().fill(nom);
      await groupe.getByLabel("Lien avec l'usager").last().selectOption({ index: 1 });
      await groupe.getByLabel('Rôle', { exact: true }).last().selectOption({ index: 1 });
      await groupe.getByLabel(/^Téléphone/).last().fill(texte(donnees['telephone']));
      await dire('enregistrer');
      await enregistrerLaFiche(page);
      await expect(ficheSad(page)).toContainText(nom);
    } finally {
      await dire('retirer');
      await retirerLesRangees(page, 'Personnes-ressources', 'Nom', texte(donnees['nom']), /^Retirer la personne/);
    }
    await expect(ficheSad(page)).not.toContainText(nom);
  });

  casOvh(DONNEES, 'OVH-3.2-3', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'intervenante');
    await dire('ouvrir');
    await ouvrirLaFiche(page);
    const rue = suffixe(texte(donnees['rue']));
    try {
      await dire('modifier');
      await ficheSad(page).getByRole('button', { name: 'Modifier la fiche' }).click();
      const groupe = page.getByRole('group', { name: 'Adresses' });
      await groupe.getByRole('button', { name: 'Ajouter une adresse' }).click();
      await dire('saisir');
      await groupe.getByLabel("Nature de l'adresse").last().selectOption({ label: texte(donnees['nature']) });
      await groupe.getByLabel('Numéro civique et rue').last().fill(rue);
      await groupe.getByLabel('Municipalité').last().fill(texte(donnees['municipalite']));
      await groupe.getByLabel('Province').last().fill(texte(donnees['province']));
      await groupe.getByLabel('Code postal').last().fill(texte(donnees['codePostal']));
      await dire('enregistrer');
      await enregistrerLaFiche(page);
      await expect(ficheSad(page)).toContainText(rue);
      await dire('historique');
      await page.getByRole('link', { name: 'Historique de la fiche' }).click();
      await expect(page.getByRole('heading', { level: 1, name: 'Historique de la fiche' })).toBeVisible();
      await expect(page.getByRole('cell', { name: new RegExp(rue) }).first()).toBeVisible();
      await page.getByRole('cell', { name: new RegExp(rue) }).first().scrollIntoViewIfNeeded();
    } finally {
      await dire('retirer');
      await retirerLesRangees(page, 'Adresses', 'Numéro civique et rue', texte(donnees['rue']), /^Retirer l.adresse/);
    }
    await expect(ficheSad(page)).not.toContainText(rue);
  });

  casOvh(DONNEES, 'OVH-3.2-4', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'intervenante');
    await dire('sante');
    await ouvrirLaFiche(page, 'sante');
    const [problemes, allergies, medication] = donnees['volets'] as readonly string[];
    await dire('problemes');
    await page.getByRole('region', { name: problemes }).scrollIntoViewIfNeeded();
    await expect(page.getByRole('region', { name: problemes })).toBeVisible();
    await dire('allergies');
    await page.getByRole('region', { name: allergies }).scrollIntoViewIfNeeded();
    await expect(page.getByRole('region', { name: allergies })).toBeVisible();
    await dire('medication');
    await page.getByRole('region', { name: medication }).scrollIntoViewIfNeeded();
    await expect(page.getByRole('region', { name: medication })).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-3.3-1', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'pilote');
    await dire('ouvrir');
    await ouvrir(page, '/registre-usagers', 'Usagers');
    await page.getByRole('button', { name: 'Recherche détaillée' }).click();
    const recherche = page.getByRole('search', { name: "Recherche détaillée d'un usager" }).or(page.locator('form').filter({ has: page.getByRole('button', { name: 'Effacer les critères' }) }));
    const chercher = async (champ: string, valeur: string): Promise<void> => {
      await recherche.getByRole('button', { name: 'Effacer les critères' }).click();
      await recherche.getByLabel(champ, { exact: true }).fill(valeur);
      await recherche.getByRole('button', { name: 'Rechercher', exact: true }).click();
    };
    const trouves = page.getByRole('list', { name: 'Usagers trouvés' });
    const [nom, prenom] = USAGER.nom.split(',').map((partie) => partie.trim());
    await dire('nom');
    await chercher('Nom', nom!);
    await expect(trouves.getByRole('link', { name: USAGER.nom }).first()).toBeVisible();
    await dire('prenom');
    await chercher('Prénom', prenom!);
    await expect(trouves.getByRole('link', { name: USAGER.nom }).first()).toBeVisible();
    await dire('nam');
    await chercher("Numéro d'assurance maladie", USAGER.namFormate);
    await expect(trouves.getByRole('link', { name: USAGER.nom }).first()).toBeVisible();
    await dire('naissance');
    await chercher('Date de naissance', USAGER.dateDeNaissance);
    await expect(trouves.getByRole('link', { name: USAGER.nom }).first()).toBeVisible();
    await dire('introuvable');
    await chercher('Nom', texte(donnees['introuvable']));
    await expect(page.getByText(/Aucun usager ne répond/)).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-3.4-1', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'intervenante');
    await dire('ouvrir');
    await ouvrirLaFiche(page);
    await ficheSad(page).getByRole('button', { name: 'Modifier la fiche' }).click();
    const champ = ficheSad(page).getByLabel('Préférences');
    const origine = await champ.inputValue();
    const preference = suffixe(texte(donnees['preference']));
    try {
      await dire('preference');
      await champ.fill(preference);
      await enregistrerLaFiche(page);
      await dire('historique');
      await page.getByRole('link', { name: 'Historique de la fiche' }).click();
      await expect(page.getByRole('heading', { level: 1, name: 'Historique de la fiche' })).toBeVisible();
      const recente = page.locator('section').filter({ has: page.getByRole('heading', { name: /^Version \d+/ }) }).first();
      await expect(recente).toContainText('inf.tremblay');
      await expect(recente).toContainText(preference);
      await dire('avant');
      await expect(page.getByRole('columnheader', { name: 'Avant' }).first()).toBeVisible();
      await page.getByRole('columnheader', { name: 'Avant' }).first().scrollIntoViewIfNeeded();
    } finally {
      await dire('retablir');
      await ouvrirLaFiche(page);
      await ficheSad(page).getByRole('button', { name: 'Modifier la fiche' }).click();
      await ficheSad(page).getByLabel('Préférences').fill(origine);
      await enregistrerLaFiche(page);
    }
  });

  casOvh(DONNEES, 'OVH-3.5-1', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'intervenante');
    await dire('ouvrir');
    await ouvrirLaFiche(page);
    const consigne = suffixe(texte(donnees['consigne']));
    const region = page.getByRole('region', { name: 'Consignes de sécurité' });
    try {
      await dire('ajouter');
      await region.getByRole('button', { name: 'Ajouter une consigne' }).click();
      await region.getByLabel('Catégorie').selectOption({ index: 1 });
      await dire('saisir');
      await region.getByLabel('Consigne', { exact: true }).fill(consigne);
      await region.getByRole('button', { name: 'Enregistrer la consigne' }).click();
      await dire('tete');
      const enTete = page.getByRole('region', { name: 'Identité et consignes' });
      await enTete.scrollIntoViewIfNeeded();
      await expect(enTete).toContainText(consigne);
    } finally {
      await dire('retirer');
      // Retire la consigne du cas, et celles qu'une exécution interrompue aurait laissées sur la fiche.
      const restantes = region.getByRole('button', { name: new RegExp(`^Retirer la consigne « ${texte(donnees['consigne'])}`) });
      for (let essai = 0; essai < 10 && (await restantes.count()) > 0; essai++) {
        await restantes.first().click();
        await region.getByLabel('Motif du retrait').fill(texte(donnees['motifRetrait']));
        await region.getByRole('button', { name: 'Confirmer le retrait' }).click();
        await expect(restantes).toHaveCount(Math.max(0, (await restantes.count()) - 1));
      }
    }
    await expect(page.getByRole('region', { name: 'Identité et consignes' })).not.toContainText(consigne);
  });

  casOvh(DONNEES, 'OVH-3.6-1', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'intervenante');
    await dire('ouvrir');
    await ouvrirLaFiche(page, 'chronologie');
    const filtres = page.getByRole('search', { name: 'Filtres de la chronologie' });
    const etat = page.getByRole('status').filter({ hasText: /élément\(s\) affiché\(s\)/ });
    await dire('texte');
    await filtres.getByLabel('Texte cherché').fill(texte(donnees['texte']));
    await filtres.getByRole('button', { name: 'Appliquer les filtres' }).click();
    await expect(etat).toBeVisible();
    const elements = page.getByRole('list', { name: 'Éléments de la chronologie' });
    const premier = elements.getByRole('article').first();
    await expect(premier).toBeVisible();
    await dire('details');
    await premier.getByRole('button', { name: /^Détails/ }).click();
    await expect(premier.getByRole('button', { name: /^Détails/ })).toHaveAttribute('aria-expanded', 'true');
    // Un filtre étroit peut ne rien retenir : l'écran le dit alors, et c'est aussi une réponse lisible.
    const reponse = etat.or(page.getByText('Aucun élément ne répond aux filtres.'));
    const aujourdHui = new Date().toISOString().slice(0, 10);
    await dire('periode');
    await filtres.getByLabel('Du (jour compris)').fill(aujourdHui);
    await filtres.getByLabel('Au (jour compris)').fill(aujourdHui);
    await filtres.getByRole('button', { name: 'Appliquer les filtres' }).click();
    await expect(reponse.first()).toBeVisible();
    await dire('effacer');
    await filtres.getByRole('button', { name: 'Effacer les filtres' }).click();
    await expect(filtres.getByLabel('Texte cherché')).toHaveValue('');
    await expect(etat).toBeVisible();
    await dire('service');
    await filtres.getByRole('combobox', { name: 'Service', exact: true }).selectOption({ label: texte(donnees['service']) });
    await filtres.getByRole('button', { name: 'Appliquer les filtres' }).click();
    await expect(reponse.first()).toBeVisible();
    await dire('auteur');
    await filtres.getByRole('button', { name: 'Plus de filtres' }).click();
    await filtres.getByLabel('Auteur (identifiant du compte)').fill(texte(donnees['auteur']));
    await filtres.getByRole('button', { name: 'Appliquer les filtres' }).click();
    await expect(reponse.first()).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-3.7-1', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'intervenante');
    await dire('ouvrir');
    await ouvrirLaFiche(page, 'documents');
    const section = page.getByRole('region', { name: 'Pièces jointes' });
    const titre = suffixe(texte(donnees['titrePiece']));
    await dire('decrire');
    await section.getByLabel('Type de pièce').selectOption({ label: 'Document clinique' });
    await section.getByLabel('Titre de la pièce').fill(titre);
    await dire('interdit');
    await section.getByLabel('Fichier à joindre').setInputFiles({ name: 'photo.jpg', mimeType: 'image/jpeg', buffer: JPEG });
    await section.getByRole('button', { name: 'Joindre au dossier' }).click();
    await expect(page.getByText("n'accepte pas ce format de fichier").first()).toBeVisible();
    // Le message d'erreur reste jusqu'à ce qu'on le ferme, et couvre le bouton « Joindre » (constat remonté) :
    // la personne le ferme avant de recommencer.
    await dire('fermer');
    await page.getByRole('region', { name: 'Messages' }).getByRole('button', { name: 'Fermer le message' }).first().click();
    await dire('pdf');
    await section.getByLabel('Fichier à joindre').setInputFiles({ name: 'ordonnance.pdf', mimeType: 'application/pdf', buffer: PDF });
    await section.getByRole('button', { name: 'Joindre au dossier' }).click();
    const liste = section.getByRole('list', { name: 'Pièces jointes au dossier' });
    const piece = liste.getByRole('listitem').filter({ hasText: titre });
    await expect(piece).toBeVisible({ timeout: 60_000 });
    await dire('telecharger');
    const telechargement = page.waitForEvent('download');
    await piece.getByRole('button', { name: /^Télécharger/ }).click();
    expect((await telechargement).suggestedFilename()).toMatch(/\.pdf$/);
  });

  casOvh(DONNEES, 'OVH-3.8-1', async ({ page, dire }) => {
    await seConnecter(page, 'pilote');
    await dire('ouvrir');
    await ouvrirLaFiche(page, 'documents');
    const bouton = page.getByRole('button', { name: 'Exporter le dossier' });
    const exporter = async (): Promise<string> => {
      const telechargement = page.waitForEvent('download', { timeout: 120_000 });
      await bouton.click();
      return (await telechargement).suggestedFilename();
    };
    await dire('archive');
    expect(await exporter()).toMatch(new RegExp(`^dossier-${USAGER.identifiant}-.*\\.zip$`));
    await expect(page.getByRole('status').filter({ hasText: 'Dossier exporté' })).toContainText(/[0-9a-f]{16,}/);
    await dire('format');
    await page.getByLabel("Format de l'export").selectOption('FHIR_R4');
    await dire('fhir');
    expect(await exporter()).toMatch(/\.fhir\.json$/);
    await expect(page.getByRole('status').filter({ hasText: 'Dossier exporté' })).toBeVisible();
  });
});
