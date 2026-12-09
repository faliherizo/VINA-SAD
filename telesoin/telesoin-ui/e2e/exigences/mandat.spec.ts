import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import contrats from './donnees/contrats.json' with { type: 'json' };
import cyclesDeVie from './donnees/cycles-de-vie.json' with { type: 'json' };
import formulaires from './donnees/formulaires.json' with { type: 'json' };
import modeles from './donnees/modeles.json' with { type: 'json' };
import modules from './donnees/modules.json' with { type: 'json' };
import referentiels from './donnees/referentiels.json' with { type: 'json' };
import parametres from './donnees/parametres.json' with { type: 'json' };
import roles from './donnees/roles.json' with { type: 'json' };
import { declarerLesTests } from './verifier-exigences';

/**
 * Exigences MANDAT (DYN-01 à DYN-09) — plateforme dynamique.
 *
 * <p>Les interactions d'activation et de désactivation des modules (DYN-02) sont éprouvées en
 * détail dans `scenarios/tenants-et-roles.spec.ts` et `scenarios/catalogue-modules.spec.ts`.
 */
test.describe('Exigences MANDAT', () => {
  declarerLesTests('DYN-');

  test('DYN-02 — le catalogue montre permissions, référentiels et réglages de chaque module', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation/modules');

    const ia = modules.catalogue.find((module) => module.cle === 'ia-assistance')!;
    await expect(page.getByText(`Réglages : ${ia.reglages.map((r) => r.cle).join(' · ')}`)).toBeVisible();
    await expect(page.getByText('Référentiels : niveau-d-alerte · motif-de-fermeture-d-alerte')).toBeVisible();

    await page.locator('summary', { hasText: '3 permissions' }).click();
    await expect(page.getByText('plateforme.modules.gerer')).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-02 — catalogue, permissions dépliées');
  });

  test('DYN-02 — un réglage hors schéma est refusé avec sa raison; un réglage valide est retenu', async ({ page }) => {
    const scenario = modules.scenario;
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation');

    await page.getByRole('button', { name: `Modules — ${scenario.etablissement}` }).click();
    await page.getByRole('button', { name: `Régler — ${scenario.module}` }).click();
    const dialogue = page.getByRole('dialog', { name: 'Régler un module' });
    const champ = dialogue.getByLabel(scenario.reglage);
    await expect(champ).toHaveValue('70');
    await expect(dialogue.getByText('Nombre entier de 50 à 99.')).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-02 — dialogue des réglages');

    // Hors bornes : le navigateur retient l'envoi, sans aller-retour. Le refus du serveur pour la
    // même règle est éprouvé sur PostgreSQL (ConfigurationDesModulesSurPostgresTest).
    let envois = 0;
    page.on('request', (requete) => {
      if (requete.method() === 'PUT' && requete.url().includes('/configuration')) envois++;
    });
    await champ.fill(scenario.valeurRefusee);
    await dialogue.getByRole('button', { name: 'Enregistrer' }).click();
    expect(await champ.evaluate((element: HTMLInputElement) => element.checkValidity())).toBe(false);
    await expect(dialogue).toBeVisible();
    expect(envois).toBe(0);

    await champ.fill(scenario.valeurAcceptee);
    await dialogue.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(page.getByText('Réglages enregistrés').first()).toBeVisible();
    await expect(dialogue).toBeHidden();

    await page.getByRole('button', { name: `Régler — ${scenario.module}` }).click();
    await expect(page.getByRole('dialog', { name: 'Régler un module' }).getByLabel(scenario.reglage))
      .toHaveValue(scenario.valeurAcceptee);
  });

  test('DYN-03 — l’administration ajoute et réordonne une valeur sans livraison; un code en double est refusé', async ({ page }) => {
    const { ajout, type } = referentiels.scenario;
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/referentiels');

    await expect(page.getByRole('button', { name: new RegExp(type) })).toHaveAttribute('aria-current', 'true');
    await page.getByRole('button', { name: 'Ajouter une valeur' }).click();
    const dialogue = page.getByRole('dialog', { name: 'Ajouter une valeur' });
    await dialogue.getByLabel('Libellé français (obligatoire)').fill(ajout.libelleFrancais);
    await dialogue.getByLabel('Libellé anglais (facultatif)').fill(ajout.libelleAnglais);
    await dialogue.getByLabel('Code', { exact: true }).fill(ajout.code.toLowerCase());
    await expect(dialogue.getByLabel('Code', { exact: true })).toHaveValue(ajout.code);
    await verifierLAccessibilite(page, 'DYN-03 — ajout d’une valeur');
    await dialogue.getByRole('button', { name: 'Enregistrer' }).click();

    const ligne = page.getByRole('row', { name: new RegExp(ajout.libelleFrancais) });
    await expect(ligne).toBeVisible();
    await expect(page.getByRole('button', { name: new RegExp(`${type}.*4 actives sur 4`) })).toBeVisible();

    await ligne.getByRole('button', { name: /^Monter/ }).click();
    await expect(page.getByRole('row').nth(3)).toContainText(ajout.libelleFrancais);

    await page.getByRole('button', { name: 'Ajouter une valeur' }).click();
    await dialogue.getByLabel('Libellé français (obligatoire)').fill('Doublon');
    await dialogue.getByLabel('Code', { exact: true }).fill(ajout.code);
    await dialogue.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(page.getByText(/existe déjà/).first()).toBeVisible();
  });

  test('DYN-03 — l’administration exporte en CSV et réimporte : aperçu ligne par ligne, tout ou rien', async ({ page }) => {
    const { echange, scenario } = referentiels;
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/referentiels');
    await expect(page.getByRole('heading', { name: scenario.type })).toBeVisible();

    const telechargement = page.waitForEvent('download');
    await page.getByRole('button', { name: /^Exporter \(CSV\)/ }).click();
    expect((await telechargement).suggestedFilename()).toBe('referentiel-type-d-intervention.csv');

    const fichier = page.locator('input[type="file"]');
    await fichier.setInputFiles({ name: 'types.csv', mimeType: 'text/csv', buffer: Buffer.from(echange.fichierRefuse) });
    await expect(page.getByRole('alert').filter({ hasText: 'Rien n' })).toBeVisible();
    await expect(page.getByRole('cell', { name: echange.refus })).toBeVisible();
    await expect(page.getByRole('button', { name: "Appliquer l'import" })).toHaveCount(0);
    await verifierLAccessibilite(page, 'DYN-03 — aperçu d’import refusé');

    await fichier.setInputFiles({ name: 'types.csv', mimeType: 'text/csv', buffer: Buffer.from(echange.fichierValide) });
    await expect(page.getByText('1 créée(s), 0 modifiée(s), 1 inchangée(s), 0 refusée(s).')).toBeVisible();
    await page.getByRole('button', { name: "Appliquer l'import" }).click();
    await expect(page.getByText('— appliqué')).toBeVisible();
    await expect(page.getByRole('row').filter({ hasText: echange.nouvelle })).toBeVisible();
  });

  test('DYN-04 — l’administration compose un rôle de permissions et l’attribue; jamais à soi-même', async ({ page }) => {
    const { code, libelle, permission, compte, soiMeme } = roles.scenario;
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/roles');

    await expect(page.getByRole('button', { name: /Modifier — Intervenant/ })).toHaveCount(0);
    await page.getByRole('button', { name: 'Créer un rôle' }).click();
    const creation = page.getByRole('dialog', { name: 'Créer un rôle' });
    await creation.getByLabel('Libellé').fill(libelle);
    await creation.getByLabel('Code').fill(code.toLowerCase());
    await expect(creation.getByLabel('Code')).toHaveValue(code);
    await creation.getByRole('checkbox', { name: permission }).check();
    await verifierLAccessibilite(page, 'DYN-04 — composition d’un rôle');
    await creation.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(page.getByRole('heading', { name: new RegExp(libelle) })).toBeVisible();

    await page.getByRole('button', { name: `Attribuer — ${libelle}` }).click();
    const attribution = page.getByRole('dialog', { name: 'Attribuer un rôle' });
    await attribution.getByLabel('Identifiant du compte').fill(soiMeme);
    await attribution.getByRole('button', { name: 'Attribuer' }).click();
    await expect(page.getByText(/à soi-même/).first()).toBeVisible();

    await attribution.getByLabel('Identifiant du compte').fill(compte);
    await attribution.getByRole('button', { name: 'Attribuer' }).click();
    await expect(page.getByRole('button', { name: `Retirer ${libelle} à ${compte}` })).toBeVisible();
  });

  test('DYN-05 — l’administration fixe un paramètre, maintenant ou à une date future; l’historique le garde', async ({ page }) => {
    const { parametre, valeurRetenue, valeurFuture, dateFuture } = parametres.scenario;
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/parametres');

    const valeur = page.getByRole('spinbutton', { name: new RegExp(`^${parametre}`) });
    await expect(page.getByText('De 12 à 64. Par défaut : 12.')).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-05 — paramètres');

    await valeur.fill(valeurRetenue);
    await page.getByRole('button', { name: `Fixer ${parametre}` }).click();
    await expect(page.getByText('Paramètre fixé').first()).toBeVisible();
    await expect(page.getByRole('spinbutton', { name: `${parametre} — en vigueur : ${valeurRetenue}` })).toBeVisible();

    await valeur.fill(valeurFuture);
    await page.getByLabel('À partir du').first().fill(dateFuture);
    await page.getByRole('button', { name: `Fixer ${parametre}` }).click();
    await expect(page.getByText(new RegExp(`À venir.*${parametre} = ${valeurFuture}`))).toBeVisible();
    await expect(page.getByText('Historique (2)')).toBeVisible();
  });

  test('DYN-01 — contrat avec région au Canada et plafond; alerte au seuil; cycle de vie jusqu’à la clôture', async ({ page }) => {
    const s = contrats.scenario;
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation');

    await page.getByRole('button', { name: `Contrat — ${s.etablissement}` }).click();
    const panneau = page.locator('#panneau-contrat');
    await panneau.getByLabel('Lot').fill(s.lot);
    await panneau.getByLabel('Début').fill(s.debut);
    await panneau.getByLabel('Fin de la durée initiale').fill(s.fin);
    await panneau.getByLabel('Plafond de licences (vide : aucun)').fill(s.plafond);
    await expect(panneau.getByLabel("Région d'hébergement")).toHaveValue(contrats.regionsAutorisees[0]!);
    await panneau.getByRole('button', { name: 'Enregistrer le contrat' }).click();
    await expect(panneau.getByText(s.alerte)).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-01 — contrat et licences');

    const ligne = page.getByRole('row', { name: new RegExp(s.etablissement) });
    await ligne.getByRole('button', { name: /^Engager la clôture/ }).click();
    const confirmation = page.getByRole('dialog', { name: 'Engager la clôture' });
    await expect(confirmation.getByText(/30 jours/)).toBeVisible();
    await confirmation.getByRole('button', { name: 'Engager la clôture' }).click();
    await expect(ligne.getByText('En clôture')).toBeVisible();
    // FONC-S05 : la clôture définitive attend la remise du paquet de fin de contrat (fin-de-contrat.spec.ts).
    await page.getByRole('button', { name: `Fin de contrat — ${s.etablissement}` }).click();
    const finDeContrat = page.locator('#panneau-fin-de-contrat');
    await finDeContrat.getByRole('button', { name: 'Produire le paquet de réversibilité (ZIP)' }).click();
    await finDeContrat.getByLabel('Moyen de remise').fill('Dépôt sécurisé (ESSAI)');
    await finDeContrat.getByRole('button', { name: 'Consigner la remise' }).click();
    await expect(finDeContrat.getByText('Remis dans le délai')).toBeVisible();
    await ligne.getByRole('button', { name: /^Clôturer/ }).click();
    await page.getByRole('dialog', { name: 'Clôturer' }).getByRole('button', { name: 'Clôturer' }).click();
    await expect(ligne.getByText('Clôturé')).toBeVisible();
    await expect(ligne.getByRole('button', { name: /^Réactiver|^Suspendre/ })).toHaveCount(0);
  });

  test('DYN-06 — capturer un modèle, l’appliquer, puis le réappliquer sans rien changer', async ({ page }) => {
    const s = modeles.scenario;
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation/modeles-de-parametrage');

    await page.getByLabel('Code', { exact: true }).fill(s.code);
    await page.getByLabel('Libellé').fill(s.libelle);
    await page.getByRole('button', { name: 'Capturer' }).click();
    await expect(page.getByRole('heading', { name: new RegExp(s.libelle) })).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-06 — modèles');

    await page.getByRole('button', { name: `Appliquer ${s.libelle}` }).click();
    await expect(page.getByRole('status').filter({ hasText: s.premierResume })).toBeVisible();
    await expect(page.getByRole('cell', { name: /n'existe pas ou n'est pas attribuable/ })).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-06 — rapport d’application');

    await page.getByRole('button', { name: `Appliquer ${s.libelle}` }).click();
    await expect(page.getByRole('status').filter({ hasText: s.secondResume })).toBeVisible();
  });
  test('DYN-07 — le pilotage destine un formulaire à l’intervenant et en tire une question d’un référentiel', async ({ page }) => {
    const { brouillon, champ } = formulaires;
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/questionnaires');
    await page.getByRole('button', { name: new RegExp(brouillon.titre) }).click();

    await page.getByText("Destination et champs tirés d'un référentiel").click();
    await page.getByRole('radio', { name: "L'intervenant, au dossier de l'usager" }).check();
    await page.getByRole('button', { name: 'Enregistrer la destination' }).click();
    await expect(page.getByText(/formulaire de l'intervenant à la prochaine publication/).first()).toBeVisible();
    await expect(page.getByRole('radio', { name: /L'intervenant/ })).toBeChecked();

    const ajouter = page.getByRole('button', { name: 'Ajouter la question' });
    await expect(ajouter).toBeDisabled();
    await page.getByLabel('Référentiel', { exact: true }).selectOption({ label: formulaires.referentiels[0].libelle });
    await page.getByLabel('Code de la question').fill(champ.codeQuestion.toLowerCase());
    await expect(page.getByLabel('Code de la question')).toHaveValue(champ.codeQuestion);
    await page.getByLabel('Libellé de la question').fill(champ.libelle);
    await verifierLAccessibilite(page, 'DYN-07 — destination et champ tiré d’un référentiel');
    await ajouter.click();
    await expect(page.getByText(/options sont copiées du référentiel/).first()).toBeVisible();
    // La section des gabarits de notes (lot D4) suit l'éditeur sur la même page : son libellé est écarté.
    await expect(page.getByRole('textbox', { name: /^Libellé(?! du gabarit)/ }).last()).toHaveValue(champ.libelle);
  });

  test('DYN-07 — l’intervenant remplit un formulaire publié au dossier; le parcours s’adapte et la fiche se relit', async ({ page }) => {
    const [grille] = formulaires.offerts;
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${formulaires.usager}/notes-et-formulaires`);

    const section = page.getByRole('region', { name: 'Formulaires cliniques' });
    await expect(section.getByText('Aucune fiche remplie pour cette personne.')).toBeVisible();
    await section.getByLabel('Formulaire à remplir').selectOption(grille.code);
    // Lot A3 : la saisie s'ouvre en brouillon, enregistré au fil de la frappe, puis se finalise.
    await section.getByRole('button', { name: 'Ouvrir la saisie' }).click();
    await expect(section.getByRole('group', { name: /Blessure constatée/ })).toHaveCount(0);
    await section.getByRole('radio', { name: 'Oui' }).check();
    await expect(section.getByRole('group', { name: /Blessure constatée/ })).toBeVisible();
    await section.getByRole('button', { name: 'Finaliser la fiche' }).click();
    await expect(section.getByRole('alert')).toContainText('Blessure constatée');
    await verifierLAccessibilite(page, 'DYN-07 — formulaire clinique, réponse manquante');

    await section.getByRole('radio', { name: 'Légère' }).check();
    await section.getByRole('button', { name: 'Finaliser la fiche' }).click();
    await expect(section.getByRole('status').first()).toContainText(grille.titre);
    const fiche = section.getByRole('listitem').filter({ hasText: grille.titre });
    await expect(fiche).toContainText(`version ${grille.numeroVersion}`);
    await expect(fiche).toContainText('Légère');
    await verifierLAccessibilite(page, 'DYN-07 — fiche relue');
  });
  test('DYN-08 — l’administration ajoute un état et sa transition; un état sans sortie est refusé avec sa raison', async ({ page }) => {
    const { etat, transition, refus } = cyclesDeVie.scenario;
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/cycles-de-vie');

    await expect(page.getByRole('heading', { name: 'Version 1 en vigueur' })).toBeVisible();
    await page.getByRole('button', { name: 'Ajouter un état' }).click();
    await page.getByLabel('Code de l’état 5').fill(etat.code.toLowerCase());
    await expect(page.getByLabel('Code de l’état 5')).toHaveValue(etat.code);
    await page.getByLabel('Libellé de l’état 5').fill(etat.libelle);
    await page.getByLabel('Nature de l’état 5').selectOption(etat.nature);
    await page.getByRole('button', { name: 'Publier la version 2' }).click();
    await expect(page.getByRole('alert').filter({ hasText: 'Publication refusée' })).toContainText(refus);
    await verifierLAccessibilite(page, 'DYN-08 — publication refusée');

    await page.getByRole('button', { name: 'Ajouter une transition' }).click();
    await page.getByLabel('Code de la transition 6').fill(transition.code);
    await page.getByLabel('Action de la transition 6').fill(transition.libelle);
    await page.getByLabel('État de départ de la transition 6').selectOption(etat.code);
    await page.getByLabel('État d’arrivée de la transition 6').selectOption('FAITE');
    await page.getByLabel('Permission de la transition 6').fill(transition.permission);
    await page.getByRole('button', { name: 'Publier la version 2' }).click();
    await expect(page.getByRole('heading', { name: 'Version 2 en vigueur' })).toBeVisible();
    await expect(page.getByText(`${transition.libelle} : ${etat.libelle} → Faite`)).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-08 — version publiée');
  });

  test('DYN-08 — la file des tâches propose les actions du cycle configuré; une action à motif le demande', async ({ page }) => {
    const { tache } = cyclesDeVie;
    await seConnecter(page, 'intervenant');
    await simulerLApi(page, { taches: { elements: [tache], numeroPage: 0, taillePage: 25, total: 1 } });
    const envois: string[] = [];
    page.on('request', (requete) => {
      if (requete.method() === 'POST' && requete.url().includes('/transitions/')) {
        envois.push(`${new URL(requete.url()).pathname} ${requete.postData() ?? ''}`);
      }
    });
    await page.goto('/taches');

    const ligne = page.getByRole('row').filter({ hasText: tache.libelle });
    await expect(ligne).toContainText(tache.libelleEtat);
    // Le motif se saisit sous la ligne, dans le flux (ADR-0146) : plus de fenêtre du navigateur.
    await ligne.getByRole('button', { name: /^Écarter…/ }).click();
    const saisie = page.locator('tr.saisie-du-motif');
    const motif = saisie.getByLabel('Motif (obligatoire)');
    await expect(motif).toBeFocused();
    await saisie.getByRole('button', { name: 'Écarter', exact: true }).click();
    await expect(saisie.getByText('Ce champ est obligatoire : écrivez-y une réponse avant de confirmer.')).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-08 — motif de transition manquant');
    await motif.fill('Doublon d’une autre demande');
    await saisie.getByRole('button', { name: 'Écarter', exact: true }).click();
    await expect(saisie).toHaveCount(0);
    await ligne.getByRole('button', { name: /^Soumettre au médecin/ }).click();
    await expect.poll(() => envois).toEqual([
      `/api/taches/${tache.identifiant}/transitions/ECARTER {"motif":"Doublon d’une autre demande"}`,
      `/api/taches/${tache.identifiant}/transitions/SOUMETTRE {}`,
    ]);
    await verifierLAccessibilite(page, 'DYN-08 — actions du cycle dans la file');
  });
});
