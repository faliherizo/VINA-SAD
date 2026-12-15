import { Locator, Page, expect } from '@playwright/test';

import { filmerLeProfil } from './moteur/tournage';
import { Scene } from './moteur/scene';
import { JEUDI, LUNDI, SAMEDI, VENDREDI, aujourdhui, dansDesJours, iso, jourDuFilm, jourOuvrableProche } from './pilotage/dates';
import {
  EQUIPE_DU_FILM, INTERVENANTE, choisirLUsagere, choisirLaNature, colonne, envoyerLaPlanification, fixerLaDuree,
  fixerLeMoment, formulaire, gestesDuPanneau, montrerLaSemaineDe, ouvrirLaPlanification, ouvrirLaVisite, panneau,
  planifier, retirerLesVisites, visiteA,
} from './pilotage/planification';
import {
  abandonnerLesBrouillonsLaisses, brouillons, codeNormalise, creation, editeur, enregistrerLeBrouillon, exigerLeBrouillon,
  ouvrirLEditeur, publier, questionsDe, saisirLeBrouillon, titreDuQuestionnaire, validationDe,
} from './pilotage/questionnaire';
import {
  ADRESSES, EQUIPE_DES_ROUTES, INTROUVABLE, choisirLaJournee, etatDuPlan, exigerUnPlan, montrerLaVersion, ouvrirLePlan,
  planifierUneVisiteDesRoutes, preparerLaJournee, retirerLesVisitesDesRoutes, sequences, versionAffichee,
} from './pilotage/routes';
import { cocher, voirLeMessage } from './pilotage/gestes';
import { ciblerLePlanDeSoins, ciblageDuType } from './pilotage/types-de-plan';

/** Acte 4 — le pilote prépare : partenaire, outils cliniques, planification, routes (`profil-pilotage-clinique.md`). */

const RUBRIQUE_AGENDA = 'Agenda et tournées';

const alerte = (page: Page, texte: string | RegExp): Locator => page.getByRole('alert').filter({ hasText: texte }).first();
const nomDuPartenaire = (scene: Scene): string => scene.suffixe(scene.donnee('nom'));
const ficheDuPartenaire = (scene: Scene): Locator => scene.page.getByRole('group', { name: `Fiche de ${nomDuPartenaire(scene)}` });
const ligneDuPartenaire = (scene: Scene): Locator => scene.page.getByRole('list', { name: 'Partenaires du répertoire' })
  .getByRole('listitem').filter({ hasText: nomDuPartenaire(scene) }).first();

async function versLAgenda(scene: Scene): Promise<void> {
  if (!/\/agenda/.test(scene.page.url())) await scene.aller(RUBRIQUE_AGENDA, 'Agenda', 'Agenda');
}

filmerLeProfil('pilotage-clinique', 'Pilotage clinique', {
  'DEMO-PIL-01': {
    gestes: {
      connexion: (scene) => scene.seConnecter(),
      accueil: async (scene) => {
        await scene.montrer(scene.titre('Tableau de coordination'), 2000);
        await scene.montrer(scene.page.getByText('Interventions non assignées').first());
        await scene.montrer(scene.page.getByText('File des demandes').first());
      },
      navigation: (scene) => scene.parcourirLaNavigation(),
    },
  },
  'DEMO-PIL-02': {
    gestes: {
      ouvrir: (scene) => scene.aller('Partenaires', 'Répertoire des partenaires', 'Répertoire des partenaires'),
      inscrire: (scene) => scene.cliquer(scene.page.getByRole('button', { name: 'Inscrire un partenaire' })),
      sansType: async (scene) => {
        await scene.taper(scene.page.getByLabel('Nom', { exact: true }), nomDuPartenaire(scene));
        await scene.cliquer(scene.page.getByRole('button', { name: 'Enregistrer', exact: true }));
        await scene.montrer(alerte(scene.page, /est obligatoire/), 2000);
      },
      type: async (scene) => {
        await scene.choisir(scene.page.getByLabel('Type de partenaire'), scene.donnee('type'));
        await scene.taper(scene.page.getByLabel('Téléphone', { exact: true }), scene.donnee('telephone'));
      },
      territoires: async (scene) => {
        const cocherDans = (groupe: string, nom: string): Promise<void> =>
          cocher(scene, scene.page.getByRole('group', { name: groupe }).getByRole('checkbox', { name: nom, exact: true }));
        await cocherDans('Territoires desservis', scene.donnee('territoire'));
        for (const service of scene.diapositive.donnees['services'] as readonly string[]) await cocherDans('Services offerts', service);
      },
      responsable: async (scene) => {
        await scene.taper(scene.page.getByLabel('Nom du responsable'), scene.donnee('responsable'));
        await scene.taper(scene.page.getByLabel('Téléphone du responsable'), scene.donnee('telephoneResponsable'));
      },
      enregistrer: async (scene) => {
        await scene.cliquer(scene.page.getByRole('button', { name: 'Enregistrer', exact: true }));
        await voirLeMessage(scene, 'Partenaire inscrit au répertoire.');
      },
      fiche: async (scene) => {
        // L'inscription ouvre déjà la fiche : on ne la referme pas.
        const bascule = ligneDuPartenaire(scene).getByRole('button', { name: `Ouvrir la fiche de ${nomDuPartenaire(scene)}` });
        if ((await bascule.getAttribute('aria-expanded')) !== 'true') await scene.cliquer(bascule);
        await expect(ligneDuPartenaire(scene)).toContainText(scene.donnee('territoire'));
        await expect(ficheDuPartenaire(scene)).toContainText(scene.donnee('responsable'));
        await scene.montrer(ligneDuPartenaire(scene));
        await scene.montrer(ficheDuPartenaire(scene).getByText(/Actif/).first());
      },
      entente: async (scene) => {
        await scene.cliquer(ficheDuPartenaire(scene).getByRole('button', { name: 'Ajouter une entente' }));
        const entente = scene.page.getByRole('form', { name: 'Nouvelle entente' });
        await scene.taper(entente.getByLabel("Référence de l'entente"), scene.suffixe(scene.donnee('entente')));
        await scene.fixer(entente.getByLabel('Premier jour'), aujourdhui());
        await cocher(scene, entente.getByRole('checkbox', { name: 'Soins infirmiers', exact: true }));
        await scene.cliquer(entente.getByRole('button', { name: 'Enregistrer', exact: true }));
        await voirLeMessage(scene, 'Entente inscrite.');
        await scene.montrer(ficheDuPartenaire(scene).getByText(scene.suffixe(scene.donnee('entente'))).first());
      },
      modifier: async (scene) => {
        await scene.cliquer(ficheDuPartenaire(scene).getByRole('button', { name: 'Modifier ou suspendre' }));
        const fiche = scene.page.getByRole('form', { name: 'Fiche du partenaire' });
        await scene.taper(fiche.getByLabel('Capacité, en mandats (facultative)'), scene.donnee('capacite'));
        await scene.cliquer(fiche.getByRole('button', { name: 'Enregistrer', exact: true }));
        await scene.montrer(ligneDuPartenaire(scene).getByText(`sur une capacité de ${scene.donnee('capacite')}`).first(), 2000);
      },
    },
  },
  'DEMO-PIL-03': {
    avant: (scene) => abandonnerLesBrouillonsLaisses(scene),
    gestes: {
      ouvrir: (scene) => scene.aller('Administration', 'Questionnaires', 'Questionnaires'),
      creer: async (scene) => {
        await saisirLeBrouillon(scene);
        await scene.montrer(creation(scene.page).getByRole('textbox', { name: /^Code/ }));
        await scene.cliquer(creation(scene.page).getByRole('button', { name: 'Créer le brouillon' }));
        await expect(brouillons(scene.page).getByText(codeNormalise(scene), { exact: true })).toBeVisible();
        // L'éditeur remplace le formulaire de création : sans l'attendre, le doublon se saisirait dans un formulaire qui se ferme.
        await expect(creation(scene.page)).toBeHidden();
      },
      doublon: async (scene) => {
        await saisirLeBrouillon(scene);
        await scene.montrer(creation(scene.page).getByText(/Ce code est déjà pris par un brouillon existant/), 2000);
        await expect(creation(scene.page).getByRole('button', { name: 'Créer le brouillon' })).toBeDisabled();
      },
      annuler: async (scene) => {
        await scene.cliquer(creation(scene.page).getByRole('button', { name: 'Annuler' }));
        await expect(creation(scene.page)).toBeHidden();
      },
      questions: async (scene) => {
        const { page } = scene;
        await scene.cliquer(brouillons(page).getByRole('button', { name: new RegExp(`^${titreDuQuestionnaire(scene)}`) }));
        await expect(editeur(page).getByRole('heading', { level: 2, name: titreDuQuestionnaire(scene) })).toBeVisible();
        await destinerALIntervenante(scene);
        for (const question of questionsDe(scene)) await ajouterUneQuestion(scene, question);
        await enregistrerLeBrouillon(scene);
      },
      validation: async (scene) => {
        const champ = (nom: string): Locator => editeur(scene.page).locator(`[id$="-validation-${nom}-0"]`);
        const { code, expression, message, question } = validationDe(scene);
        await scene.cliquer(editeur(scene.page).locator('[id$="-ajouter-validation"]'));
        await scene.taper(champ('code'), code);
        await scene.taper(champ('expression'), expression);
        await scene.taper(champ('message'), message);
        await scene.choisir(champ('question'), { value: question });
        await scene.cliquer(editeur(scene.page).locator('[id$="-enregistrer-structure"]'));
        await voirLeMessage(scene, 'Sections et validations enregistrées.');
        await scene.montrer(champ('message'), 2000);
      },
    },
  },
  'DEMO-PIL-04': {
    avant: (scene) => exigerLeBrouillon(scene),
    depart: (scene) => ouvrirLEditeur(scene, titreDuQuestionnaire(scene)),
    gestes: {
      essayer: async (scene) => {
        await scene.cliquer(editeur(scene.page).getByRole('button', { name: 'Essayer le brouillon' }));
        await scene.montrer(editeur(scene.page).locator('.essai'));
      },
      saisir: async (scene) => {
        const essai = editeur(scene.page).locator('.essai');
        const [nom, systolique, diastolique] = questionsDe(scene);
        await scene.taper(essai.getByLabel(nom!.libelle), scene.donnee('nomDEssai'));
        await scene.taper(essai.getByLabel(systolique!.libelle), scene.donnee('systoliqueIncoherente'));
        await scene.taper(essai.getByLabel(diastolique!.libelle), scene.donnee('diastoliqueIncoherente'));
        await scene.cliquer(editeur(scene.page).locator('[id$="-verifier"]'));
        const verdict = editeur(scene.page).locator('[id$="-verdict"]');
        await expect(verdict).toContainText(validationDe(scene).message);
        await scene.montrer(verdict, 2000);
      },
      publier: (scene) => publier(scene, 1),
      corriger: async (scene) => {
        const systolique = editeur(scene.page).locator('ol.questions > li.question').nth(1);
        await scene.taper(systolique.getByRole('textbox', { name: /^Libellé/ }), scene.donnee('libelleCorrige'));
        await enregistrerLeBrouillon(scene);
        await publier(scene, 2);
      },
      retirer: async (scene) => {
        const cadre = editeur(scene.page);
        const motif = scene.suffixe(scene.donnee('motifRetrait'));
        await scene.choisir(cadre.getByLabel('Version à retirer'), 'Version 1');
        await scene.taper(cadre.locator('[id$="-retrait-motif"]'), motif);
        await scene.cliquer(cadre.getByRole('button', { name: 'Retirer la version' }));
        await expect(cadre.getByText('Version 1 retirée.').first()).toBeVisible();
        await scene.montrer(cadre.getByRole('listitem').filter({ hasText: motif }), 2000);
      },
    },
  },
  'DEMO-PIL-05': {
    gestes: {
      ouvrir: (scene) => scene.aller('Administration', 'Types et gabarits de plan', 'Types et gabarits de plan'),
      cibler: (scene) => ciblerLePlanDeSoins(scene, scene.donnee('contexteCible')),
      ciblage: async (scene) => {
        const ligne = ciblageDuType(scene);
        await expect(ligne).toContainText(scene.donnee('contexteCible'));
        await expect(ligne).not.toContainText('Proposé à tous.');
        await scene.montrer(ligne, 2000);
      },
    },
  },
  'DEMO-PIL-06': {
    gestes: {
      ouvrir: async (scene) => {
        const { page } = scene;
        await scene.aller(RUBRIQUE_AGENDA, "Disponibilités de l'équipe", "Disponibilités de l'équipe");
        await scene.choisir(page.getByRole('region', { name: "Semaine de l'équipe" }).getByRole('combobox', { name: 'Équipe' }), EQUIPE_DU_FILM);
        const jours = page.getByRole('list', { name: `Jours de la semaine de ${EQUIPE_DU_FILM}` });
        await expect(jours).toContainText(INTERVENANTE);
        for (const rang of [0, 2, 4]) await scene.montrer(jours.getByRole('heading', { level: 3 }).nth(rang), 700);
      },
      horaires: async (scene) => {
        await scene.aller(RUBRIQUE_AGENDA, 'Horaires', 'Gestion des horaires');
        await scene.choisir(scene.page.getByRole('combobox', { name: 'Intervenant' }), INTERVENANTE);
        await scene.montrer(scene.page.getByRole('list', { name: "Versions de l'horaire" }).getByText('Version 1 — En vigueur').first(), 2000);
      },
      exception: async (scene) => {
        await scene.cliquer(scene.page.getByRole('button', { name: 'Prévoir une exception' }));
        const exception = scene.page.getByRole('form', { name: 'Prévoir une exception' });
        await scene.fixer(exception.getByLabel('Jour', { exact: true }), iso(jourDuFilm(JEUDI, 1)));
        await cocher(scene, exception.getByRole('checkbox', { name: 'Jour non travaillé' }));
        await scene.taper(exception.getByLabel('Motif', { exact: true }), scene.suffixe(scene.donnee('motifException')));
        await scene.cliquer(exception.getByRole('button', { name: "Enregistrer l'exception" }));
        await scene.montrer(exceptionDuFilm(scene));
      },
      annuler: async (scene) => {
        const exception = exceptionDuFilm(scene);
        await scene.cliquer(exception.getByRole('button', { name: /^Annuler l.exception du / }));
        await scene.taper(exception.getByLabel("Motif de l'annulation"), scene.donnee('motifAnnulation'));
        await scene.cliquer(exception.getByRole('button', { name: "Confirmer l'annulation" }));
        await expect(exception).toContainText('Annulée');
        await scene.montrer(exception, 2000);
      },
    },
  },
  'DEMO-PIL-07': {
    avant: (scene) => retirerLesVisites(scene.page, scene.donnee('lieu'), jourDuFilm(JEUDI)),
    gestes: {
      planifier: async (scene) => {
        await versLAgenda(scene);
        await ouvrirLaPlanification(scene);
      },
      nature: (scene) => choisirLaNature(scene),
      usager: (scene) => choisirLUsagere(scene),
      moment: async (scene) => {
        await fixerLeMoment(scene, jourDuFilm(JEUDI));
        await cocher(scene, competenceRequise(scene));
      },
      tropLongue: async (scene) => {
        await fixerLaDuree(scene, scene.donnee('dureeTropLongue'));
        await scene.cliquer(formulaire(scene.page).getByRole('button', { name: 'Planifier', exact: true }));
        await scene.montrer(scene.page.getByText("La durée de l'intervention dépasse sa fenêtre horaire.").first(), 2000);
      },
      corriger: async (scene) => {
        await fixerLaDuree(scene, scene.donnee('duree'));
        await envoyerLaPlanification(scene);
      },
      agenda: async (scene) => {
        await montrerLaSemaineDe(scene, jourDuFilm(JEUDI));
        await ouvrirLaVisite(scene, jourDuFilm(JEUDI));
        await scene.montrer(panneau(scene.page).getByText('À assigner').first());
        await scene.montrer(panneau(scene.page).getByText(/Compétence/i).first());
      },
    },
    apres: (scene) => retirerLesVisites(scene.page, scene.donnee('lieu'), jourDuFilm(JEUDI)),
  },
  'DEMO-PIL-08': {
    avant: (scene) => retirerLaSerie(scene),
    gestes: {
      planifier: async (scene) => {
        await versLAgenda(scene);
        await ouvrirLaPlanification(scene);
        await choisirLaNature(scene);
        await choisirLUsagere(scene);
        await fixerLeMoment(scene, jourDuFilm(LUNDI));
        await fixerLaDuree(scene, scene.donnee('duree'));
      },
      repetition: async (scene) => {
        const champs = formulaire(scene.page);
        await scene.choisir(champs.getByLabel('Se répète'), 'Chaque semaine');
        await scene.taper(champs.getByLabel("Nombre d'occurrences"), scene.donnee('occurrences'));
        await cocher(scene, champs.getByRole('checkbox', { name: 'Lundi' }));
        await envoyerLaPlanification(scene);
      },
      suivante: async (scene) => {
        for (const semaine of [0, 1]) {
          const lundi = jourDuFilm(LUNDI, semaine);
          await montrerLaSemaineDe(scene, lundi);
          await scene.montrer(visiteA(scene.page, lundi, scene.donnee('de')), 2000);
        }
      },
    },
    apres: (scene) => retirerLaSerie(scene),
  },
  'DEMO-PIL-09': {
    avant: (scene) => retirerLesVisites(scene.page, scene.donnee('lieu'), jourDuFilm(SAMEDI)),
    gestes: {
      planifier: async (scene) => {
        await versLAgenda(scene);
        await planifier(scene, jourDuFilm(SAMEDI));
      },
      assigner: async (scene) => {
        const { page } = scene;
        await montrerLaSemaineDe(scene, jourDuFilm(SAMEDI));
        await ouvrirLaVisite(scene, jourDuFilm(SAMEDI));
        await scene.cliquer(gestesDuPanneau(page).getByRole('button', { name: 'Assigner' }));
        await cocher(scene, assignation(page).getByRole('checkbox', { name: INTERVENANTE }));
        await scene.cliquer(assignation(page).getByRole('button', { name: 'Assigner', exact: true }));
        await expect(assignation(page).getByRole('alert')).toContainText('Hors de sa disponibilité');
        await scene.montrer(assignation(page).getByRole('alert'), 2000);
      },
      motif: async (scene) => {
        const { page } = scene;
        await scene.taper(assignation(page).getByLabel("Motif d'acceptation"), scene.donnee('motif'));
        await scene.cliquer(assignation(page).getByRole('button', { name: 'Accepter et assigner' }));
        await expect(panneau(page)).toContainText(INTERVENANTE);
        await scene.montrer(panneau(page).getByText(`motif : ${scene.donnee('motif')}`).first(), 2000);
      },
    },
    apres: (scene) => retirerLesVisites(scene.page, scene.donnee('lieu'), jourDuFilm(SAMEDI)),
  },
  'DEMO-PIL-10': {
    avant: (scene) => retirerLesVisites(scene.page, scene.donnee('lieu'), jourDuFilm(VENDREDI)),
    gestes: {
      planifier: async (scene) => {
        await versLAgenda(scene);
        await planifier(scene, jourDuFilm(VENDREDI));
        await montrerLaSemaineDe(scene, jourDuFilm(VENDREDI));
        await ouvrirLaVisite(scene, jourDuFilm(VENDREDI));
      },
      passe: async (scene) => {
        await scene.cliquer(gestesDuPanneau(scene.page).getByRole('button', { name: 'Déplacer' }));
        await deplacerAu(scene, `${iso(dansDesJours(-3))}T10:00`);
        await scene.montrer(scene.page.getByText('On ne déplace pas une occurrence dans le passé.').first(), 2000);
      },
      deplacer: async (scene) => {
        const vendredi = jourDuFilm(VENDREDI);
        await deplacerAu(scene, `${iso(vendredi)}T${scene.donnee('nouvelleHeure')}`);
        const deplacee = visiteA(scene.page, vendredi, scene.donnee('nouvelleHeure')).first();
        await expect(deplacee).toContainText('Déplacée');
        // L'agenda se relit : sans l'attendre, le panneau changerait de place sous le pointeur.
        await scene.page.waitForLoadState('networkidle');
        await scene.montrer(deplacee, 2000);
      },
      annuler: async (scene) => {
        const { page } = scene;
        await scene.cliquer(gestesDuPanneau(page).getByRole('button', { name: 'Annuler' }));
        const annulation = panneau(page).getByRole('form', { name: "Annuler l'occurrence" });
        await scene.taper(annulation.getByLabel("Motif de l'annulation"), scene.donnee('motif'));
        await scene.cliquer(annulation.getByRole('button', { name: "Annuler l'occurrence" }));
        await scene.montrer(colonne(page, jourDuFilm(VENDREDI)).getByText(`Annulée : ${scene.donnee('motif')}`).last(), 2000);
      },
    },
    apres: (scene) => retirerLesVisites(scene.page, scene.donnee('lieu'), jourDuFilm(VENDREDI)),
  },
  'DEMO-PIL-11': {
    avant: ({ page }) => preparerLaJournee(page),
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller(RUBRIQUE_AGENDA, "Routes de l'équipe", "Routes de l'équipe");
        await choisirLaJournee(scene);
      },
      optimiser: async (scene) => {
        await scene.cliquer(scene.page.getByRole('button', { name: /^(Optimiser les routes|Relancer l.optimisation)$/ }));
        await montrerLaVersion(scene, /Version \d+ — (?:Optimisation|Relance)/);
      },
      placees: async (scene) => {
        for (const adresse of ADRESSES) {
          const visite = sequences(scene.page).getByRole('row').filter({ hasText: adresse.split(',').slice(0, 2).join(',') });
          await expect(visite).toHaveCount(1);
          await scene.montrer(visite, 900);
        }
      },
      nonAffectee: async (scene) => {
        const nonAffectee = scene.page.getByRole('list', { name: 'Interventions non affectées' }).getByRole('listitem')
          .filter({ hasText: INTROUVABLE });
        await expect(nonAffectee).toContainText("n'a pas pu être localisée");
        await scene.montrer(nonAffectee, 2000);
      },
    },
  },
  'DEMO-PIL-12': {
    avant: ({ page }) => exigerUnPlan(page),
    depart: (scene) => ouvrirLePlan(scene),
    gestes: {
      carte: async (scene) => {
        const { page } = scene;
        await expect(page.locator('figure[data-etat]')).toHaveAttribute('data-etat', 'prete', { timeout: 60_000 });
        const carte = page.getByRole('region', { name: /^Carte des routes/ });
        await scene.cliquer(carte);
        for (const touche of ['ArrowRight', 'ArrowRight', 'ArrowDown', '+', '+']) {
          await page.keyboard.press(touche);
          await scene.tenir(700);
        }
      },
      distances: async (scene) => {
        const tableau = sequences(scene.page).first();
        await scene.montrer(tableau.getByRole('columnheader', { name: 'Distance' }));
        await scene.montrer(tableau.getByRole('cell', { name: /^\d+(?:[.,]\d+)? km$/ }).first(), 1800);
      },
      retour: async (scene) => {
        const retours = sequences(scene.page).getByRole('cell', { name: 'Retour au point de départ' });
        await expect(retours).toHaveCount(await sequences(scene.page).count());
        await scene.montrer(retours.first(), 2000);
      },
    },
  },
  'DEMO-PIL-13': {
    avant: ({ page }) => exigerUnPlan(page),
    depart: (scene) => ouvrirLePlan(scene),
    gestes: {
      descendre: async (scene) => {
        const version = await versionAffichee(scene.page);
        await scene.cliquer(scene.page.getByRole('button', { name: /^Descendre la visite 1 de / }).first());
        await montrerLaVersion(scene, `Version ${version + 1} — Modification à la main`);
      },
      verrouiller: async (scene) => {
        const { page } = scene;
        await scene.choisir(page.getByLabel(/^Verrouiller la visite 1 chez/).first(), INTERVENANTE);
        await scene.montrer(page.getByText(new RegExp(`Verrouillée chez ${INTERVENANTE}`)).first());
        await scene.taper(page.getByLabel('Motif de réaffectation (facultatif)'), scene.donnee('motif'));
      },
      relancer: async (scene) => {
        const version = await versionAffichee(scene.page);
        await scene.cliquer(scene.page.getByRole('button', { name: /^Relancer l.optimisation$/ }));
        await montrerLaVersion(scene, `Version ${version + 1} — `);
        await scene.montrer(scene.page.getByRole('table', { name: new RegExp(`^Séquence de la route de ${INTERVENANTE}`) })
          .getByText(/verrouillée chez/i).first());
      },
    },
  },
  'DEMO-PIL-14': {
    avant: async (scene) => {
      await retirerLaVisiteNonAssignee(scene);
      await planifierUneVisiteDesRoutes(scene.page, scene.suffixe(scene.donnee('lieu')), iso(jourOuvrableProche()));
    },
    depart: (scene) => choisirLEquipeHorsChamp(scene),
    gestes: {
      relever: async (scene) => {
        await scene.cliquer(scene.page.getByRole('button', { name: 'Relever les anomalies' }));
        await scene.montrer(scene.page.getByRole('status').filter({ hasText: /anomalie\(s\)/ }), 1800);
      },
      anomalie: async (scene) => {
        const anomalie = scene.page.getByRole('list', { name: 'Anomalies de planification' }).getByRole('listitem')
          .filter({ hasText: scene.suffixe(scene.donnee('lieu')) });
        await scene.montrer(anomalie, 2500);
      },
    },
    apres: (scene) => retirerLaVisiteNonAssignee(scene),
  },
  'DEMO-PIL-15': {
    avant: ({ page }) => exigerUnPlan(page),
    depart: (scene) => ouvrirLePlan(scene),
    gestes: {
      inactif: async (scene) => {
        await expect(appliquer(scene.page)).toBeDisabled();
        await scene.montrer(appliquer(scene.page), 1800);
      },
      motif: async (scene) => {
        const { page } = scene;
        await scene.choisir(page.getByLabel('Motif de la réaffectation'), scene.donnee('motif'));
        await scene.taper(page.getByLabel('Précision (facultative)'), scene.donnee('precision'));
        await scene.taper(page.getByLabel("Motif d'acceptation des avertissements"), scene.donnee('acceptation'));
        await scene.montrer(appliquer(page));
        await expect(appliquer(page)).toBeEnabled();
      },
      appliquer: async (scene) => {
        await scene.cliquer(appliquer(scene.page));
        const applique = scene.page.getByRole('status').filter({ hasText: /Version \d+ appliquée/ }).first();
        await expect(applique).toBeVisible({ timeout: 60_000 });
        await scene.montrer(applique, 2000);
        await expect(etatDuPlan(scene.page)).toBeVisible();
      },
    },
  },
}, { de: 'DEMO-PIL-01', a: 'DEMO-PIL-15' });

const appliquer = (page: Page): Locator => page.getByRole('button', { name: 'Appliquer aux assignations' });
const assignation = (page: Page): Locator => panneau(page).getByRole('form', { name: 'Assigner des intervenants' });

const retirerLaSerie = (scene: Scene): Promise<void> => retirerLesVisites(scene.page, scene.donnee('lieu'),
  jourDuFilm(LUNDI), jourDuFilm(LUNDI, 1), jourDuFilm(LUNDI, 2));

const retirerLaVisiteNonAssignee = (scene: Scene): Promise<void> =>
  retirerLesVisitesDesRoutes(scene.page, iso(jourOuvrableProche()), scene.donnee('lieu'));

/** L'anomalie se relève pour l'équipe choisie, sans qu'un plan soit lu. */
async function choisirLEquipeHorsChamp({ page }: Scene): Promise<void> {
  await page.goto('/routes', { waitUntil: 'networkidle' });
  await page.getByLabel('Équipe', { exact: true }).selectOption({ label: EQUIPE_DES_ROUTES });
}

const exceptionDuFilm = (scene: Scene): Locator => scene.page.getByRole('list', { name: 'Exceptions', exact: true })
  .getByRole('listitem').filter({ hasText: scene.suffixe(scene.donnee('motifException')) }).first();

/** La première compétence que le référentiel de l'établissement définit. */
const competenceRequise = (scene: Scene): Locator => formulaire(scene.page)
  .getByRole('group', { name: 'Compétences requises' }).getByRole('checkbox').first();

async function deplacerAu(scene: Scene, instant: string): Promise<void> {
  const deplacement = panneau(scene.page).getByRole('form', { name: "Déplacer l'occurrence" });
  await scene.fixer(deplacement.getByLabel('Nouveau début'), instant);
  await scene.cliquer(deplacement.getByRole('button', { name: 'Déplacer', exact: true }));
}

async function destinerALIntervenante(scene: Scene): Promise<void> {
  const cadre = editeur(scene.page);
  const choix = cadre.getByRole('radio', { name: scene.donnee('destination') });
  const tiroir = cadre.locator('details').filter({ has: scene.page.locator('summary', { hasText: 'Destination' }) });
  if (!(await tiroir.evaluate((un) => (un as HTMLDetailsElement).open))) await scene.cliquer(tiroir.locator('summary').first());
  await scene.cliquer(choix);
  await scene.cliquer(cadre.getByRole('button', { name: 'Enregistrer la destination' }));
  await scene.page.waitForLoadState('networkidle');
}

async function ajouterUneQuestion(scene: Scene, question: ReturnType<typeof questionsDe>[number]): Promise<void> {
  const rangees = editeur(scene.page).locator('ol.questions > li.question');
  const avant = await rangees.count();
  await scene.cliquer(editeur(scene.page).getByRole('button', { name: 'Ajouter une question' }));
  await expect(rangees).toHaveCount(avant + 1);
  const rangee = rangees.nth(avant);
  await scene.taper(rangee.getByRole('textbox', { name: 'Code', exact: true }), question.code);
  await scene.taper(rangee.getByRole('textbox', { name: /^Libellé/ }), question.libelle);
  await scene.choisir(rangee.getByRole('combobox', { name: 'Type', exact: true }), question.type);
  if (question.preremplir) {
    await scene.choisir(rangee.getByRole('combobox', { name: 'Préremplir depuis le dossier' }), question.preremplir);
  }
}
