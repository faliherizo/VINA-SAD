import { Locator, Page, expect } from '@playwright/test';

import { statutDUnEffacement } from '../../../ovh/librairie/api-ovh';
import { trouverDePageEnPage } from '../aides/pagination-filmee';
import { enCoulisses } from '../moteur/coulisses';
import { Scene, motif } from '../moteur/scene';
import type { Geste, MisesEnScene } from '../moteur/tournage';
import { USAGER, dansJours, depuisLeDossier, instantDe, lire, ouvrirLOnglet } from './communs';
import { assurerLeQuestionnaire } from './preparation';

/** Diapositives 23 à 28 : les notes d'intervention, leurs brouillons et corrections, et le formulaire clinique. */

const ONGLET = 'Notes et formulaires';
const SUR_LES_NOTES = depuisLeDossier('notes-et-formulaires');

// ————— Les notes —————

const notes = (page: Page): Locator => page.getByRole('region', { name: 'Interventions réalisées' });
const saisieDeLaNote = (page: Page): Locator => notes(page).getByRole('textbox', { name: 'Ce qui a été fait' });
const laNote = (page: Page, contenu: string): Locator => notes(page).getByRole('listitem').filter({ hasText: contenu }).first();
const brouillons = (page: Page): Locator => notes(page).getByRole('region', { name: 'Mes brouillons' });
/** L'état du brouillon, et non le décompte de la pagination, lui aussi un paragraphe annoncé. */
const etatDuBrouillon = (page: Page): Locator => notes(page).locator('p.etat[role="status"]:not(nav.pagination p)');

/** Les types de note permis arrivent après le titre : sans eux, l'écran dit encore « aucun type permis ». */
async function attendreLesTypesDeNote(page: Page): Promise<void> {
  await expect(notes(page).getByRole('combobox', { name: 'Nature', exact: true }).locator('option')).not.toHaveCount(0);
}

/** Le film revient au bloc des notes quand la diapositive précédente a laissé la page au formulaire. */
async function venirAuxNotes(scene: Scene): Promise<void> {
  if (!scene.page.url().endsWith('/notes-et-formulaires')) await ouvrirLOnglet(scene, ONGLET);
  await attendreLesTypesDeNote(scene.page);
}

/**
 * Quitter la durée enregistre le brouillon. Ce qui se tape pendant cet enregistrement serait perdu (défaut signalé,
 * redaction-de-note.ts, `ecrire`) : on laisse l'état passer à « enregistré » avant de rédiger.
 */
async function venirAuTexte(scene: Scene): Promise<void> {
  await scene.cliquer(saisieDeLaNote(scene.page));
  await expect(etatDuBrouillon(scene.page)).not.toContainText('non enregistrées');
}

async function inscrireLaNote(scene: Scene, contenu: string): Promise<void> {
  await venirAuTexte(scene);
  await scene.taper(saisieDeLaNote(scene.page), contenu);
  await scene.cliquer(notes(scene.page).getByRole('button', { name: 'Inscrire la note' }));
  await expect(laNote(scene.page, contenu)).toBeVisible();
  await scene.montrer(laNote(scene.page, contenu));
}

/** Hors champ : les brouillons d'un tournage interrompu, qui se liraient avec celui de la diapositive. */
async function retirerLesBrouillonsLaisses(scene: Scene): Promise<void> {
  const adresse = `/api/interventions/usagers/${USAGER.identifiant}/brouillons`;
  const laisses = await lire<readonly { identifiant: string; resume?: string | null; apercu?: string | null }[]>(scene.page, adresse);
  for (const laisse of laisses.filter((un) => (un.resume ?? un.apercu ?? '').startsWith(scene.donnee('texte')))) {
    expect(await statutDUnEffacement(scene.page, `${adresse}/${laisse.identifiant}`)).toBeLessThan(300);
  }
}

/** La tournée consigne l'heure réelle de la visite; l'écran de bureau, lui, date la note de sa saisie. */
async function consignerLaVisiteDHier(scene: Scene): Promise<void> {
  await enCoulisses('intervenante', async ({ lire: lireEnCoulisses, ecrire }) => {
    const types = await lireEnCoulisses<readonly { identifiant: string; libelle: string }[]>('/api/interventions/types-permis');
    await ecrire(`/api/interventions/usagers/${USAGER.identifiant}`, {
      type: types.find((un) => un.libelle === scene.donnee('nature'))?.identifiant, resume: scene.suffixe(scene.donnee('texteDeLaNote')),
      dureeMinutes: 20, realiseeA: instantDe(dansJours(-1), '09:30'),
    });
  });
}

// ————— Le formulaire clinique —————

let formulaire = { code: '', titre: '', numeroVersion: 0 };

const formulaires = (page: Page): Locator => page.getByRole('region', { name: 'Formulaires cliniques' });
const champ = (page: Page, libelle: string): Locator =>
  formulaires(page).getByRole('textbox', { name: new RegExp(`^${motif(libelle)}`) });
const erreurs = (page: Page): Locator => formulaires(page).getByRole('alert');

async function finaliser(scene: Scene): Promise<void> {
  await scene.cliquer(formulaires(scene.page).getByRole('button', { name: 'Finaliser la fiche' }));
}

async function ouvrirLaSaisie(scene: Scene): Promise<void> {
  const section = formulaires(scene.page);
  await scene.choisir(section.getByLabel('Formulaire à remplir'), `${formulaire.titre} (version ${formulaire.numeroVersion})`);
  await scene.cliquer(section.getByRole('button', { name: 'Ouvrir la saisie' }));
  await expect(section.getByRole('heading', { name: new RegExp(motif(formulaire.titre)) })).toBeVisible();
}

/** Chaque tournage part d'une saisie neuve : celles qu'on a laissées ouvertes s'abandonnent. */
const preparerLaSaisie: Geste = async (scene) => {
  formulaire = await assurerLeQuestionnaire(scene);
  const saisies = await lire<readonly { identifiant: string }[]>(scene.page, `/api/formulaires/usagers/${USAGER.identifiant}/saisies`);
  for (const { identifiant } of saisies) {
    expect(await statutDUnEffacement(scene.page, `/api/formulaires/usagers/${USAGER.identifiant}/saisies/${identifiant}`)).toBeLessThan(300);
  }
};

export const NOTES: MisesEnScene = {
  'DEMO-INT-23': {
    depart: depuisLeDossier('documents'),
    gestes: {
      types: async (scene) => {
        await venirAuxNotes(scene);
        await scene.montrer(notes(scene.page).getByText(/Seuls les types de note que votre champ d.exercice/));
        await scene.montrer(notes(scene.page).getByRole('combobox', { name: 'Nature', exact: true }));
      },
      nature: async (scene) => {
        await scene.choisir(notes(scene.page).getByRole('combobox', { name: 'Nature', exact: true }), scene.donnee('nature'));
        await scene.choisir(notes(scene.page).getByRole('combobox', { name: 'Service', exact: true }), scene.donnee('service'));
        await scene.taper(notes(scene.page).getByLabel('Durée (min)'), scene.donnee('duree'));
      },
      texte: async (scene) => {
        const contenu = scene.suffixe(scene.donnee('texte'));
        await inscrireLaNote(scene, contenu);
        for (const attendu of [`${scene.donnee('duree')} min`, scene.donnee('service')]) {
          await expect(laNote(scene.page, contenu)).toContainText(attendu);
        }
      },
    },
  },
  'DEMO-INT-24': {
    depart: SUR_LES_NOTES,
    avant: retirerLesBrouillonsLaisses,
    gestes: {
      saisir: async (scene) => {
        await venirAuxNotes(scene);
        await venirAuTexte(scene);
        await scene.taper(saisieDeLaNote(scene.page), scene.suffixe(scene.donnee('texte')));
        await expect(etatDuBrouillon(scene.page)).toContainText('Brouillon enregistré à');
        await scene.montrer(etatDuBrouillon(scene.page));
      },
      recharger: async (scene) => {
        await scene.page.reload({ waitUntil: 'networkidle' });
        await attendreLesTypesDeNote(scene.page);
        await scene.montrer(brouillons(scene.page));
      },
      reprendre: async (scene) => {
        const contenu = scene.suffixe(scene.donnee('texte'));
        await scene.cliquer(brouillons(scene.page).getByRole('button', { name: `Reprendre le brouillon « ${contenu} »` }));
        await expect(saisieDeLaNote(scene.page)).toHaveValue(contenu);
        await scene.montrer(etatDuBrouillon(scene.page).getByText('Brouillon repris.'));
        await scene.montrer(saisieDeLaNote(scene.page));
      },
      supprimer: async (scene) => {
        await scene.cliquer(notes(scene.page).getByRole('button', { name: 'Supprimer le brouillon' }));
        await scene.montrer(etatDuBrouillon(scene.page).getByText('Brouillon supprimé.'));
        await expect(notes(scene.page).getByText(scene.suffixe(scene.donnee('texte')))).toHaveCount(0);
      },
    },
  },
  'DEMO-INT-25': {
    avant: consignerLaVisiteDHier,
    depart: depuisLeDossier('documents'),
    gestes: {
      tardive: async (scene) => {
        // La note vient d'entrer au dossier par la tournée : l'onglet se rouvre pour la lire.
        if (scene.page.url().endsWith('/notes-et-formulaires')) await ouvrirLOnglet(scene, 'Chronologie');
        await venirAuxNotes(scene);
        const note = laNote(scene.page, scene.suffixe(scene.donnee('texteDeLaNote')));
        await expect(notes(scene.page).getByRole('listitem').first()).toBeVisible();
        await trouverDePageEnPage(scene, notes(scene.page), note);
        await scene.montrer(note);
        await scene.montrer(note.getByText('Note tardive').first());
      },
      addenda: async (scene) => {
        const note = laNote(scene.page, scene.suffixe(scene.donnee('texteDeLaNote')));
        await scene.cliquer(note.getByRole('button', { name: /Ajouter un addenda/ }));
        const dialogue = scene.page.getByRole('dialog', { name: 'Ajouter un addenda' });
        const ajouter = dialogue.getByRole('button', { name: /^Ajouter l.addenda$/ });
        await expect(ajouter).toBeDisabled();
        await scene.montrer(ajouter, 700);
        const addenda = scene.suffixe(scene.donnee('addenda'));
        await scene.taper(dialogue.getByRole('textbox', { name: /^Texte de l.addenda/ }), addenda);
        await scene.cliquer(ajouter);
        await expect(dialogue).toBeHidden();
        await scene.montrer(note.getByRole('list', { name: 'Addenda de la note' }).getByText(addenda));
        await expect(note).toContainText(scene.suffixe(scene.donnee('texteDeLaNote')));
      },
    },
  },
  'DEMO-INT-26': {
    depart: SUR_LES_NOTES,
    gestes: {
      inscrire: async (scene) => {
        await venirAuxNotes(scene);
        await inscrireLaNote(scene, scene.suffixe(scene.donnee('texteDeLaNote')));
      },
      rectifier: async (scene) => {
        await scene.cliquer(laNote(scene.page, scene.suffixe(scene.donnee('texteDeLaNote'))).getByRole('button', { name: /Rectifier/ }));
        const dialogue = scene.page.getByRole('dialog', { name: 'Rectifier la note' });
        await scene.taper(dialogue.getByRole('textbox', { name: 'Texte rectifié' }), scene.suffixe(scene.donnee('texteRectifie')));
        await scene.taper(dialogue.getByRole('textbox', { name: /Motif de la rectification/ }), scene.donnee('motif'));
        await scene.cliquer(dialogue.getByRole('button', { name: 'Rectifier' }));
        await expect(dialogue).toBeHidden();
      },
      resultat: async (scene) => {
        const rectification = laNote(scene.page, scene.suffixe(scene.donnee('texteRectifie')));
        for (const attendu of [scene.donnee('motif'), scene.donnee('auteur')]) await expect(rectification).toContainText(attendu);
        await scene.montrer(rectification);
        await scene.montrer(rectification.getByText(new RegExp(motif(scene.donnee('motif')))).first());
        await scene.montrer(laNote(scene.page, scene.suffixe(scene.donnee('texteDeLaNote'))));
      },
    },
  },
  'DEMO-INT-27': {
    avant: preparerLaSaisie,
    depart: depuisLeDossier('documents'),
    gestes: {
      ouvrir: async (scene) => {
        if (scene.page.url().endsWith('/notes-et-formulaires')) await ouvrirLOnglet(scene, 'Aperçu');
        await ouvrirLOnglet(scene, ONGLET);
        await ouvrirLaSaisie(scene);
        await expect(champ(scene.page, scene.donnee('question'))).toHaveValue(new RegExp(scene.donnee('nomPrerempli')));
        await scene.montrer(champ(scene.page, scene.donnee('question')));
      },
      provenance: (scene) => scene.montrer(formulaires(scene.page).getByText(new RegExp(motif(scene.donnee('provenance')))).first(), 2000),
    },
  },
  'DEMO-INT-28': {
    avant: async (scene) => {
      formulaire = await assurerLeQuestionnaire(scene);
    },
    depart: async (scene) => {
      await preparerLaSaisie(scene);
      await SUR_LES_NOTES(scene);
      await ouvrirLaSaisie(scene);
    },
    gestes: {
      diastolique: async (scene) => {
        await scene.taper(champ(scene.page, 'Pression diastolique'), scene.donnee('diastolique'));
        await finaliser(scene);
        await scene.montrer(erreurs(scene.page));
      },
      incoherente: async (scene) => {
        await scene.taper(champ(scene.page, 'Pression systolique'), scene.donnee('systoliqueIncoherente'));
        await finaliser(scene);
        await scene.montrer(erreurs(scene.page).filter({ hasText: scene.donnee('refus') }));
      },
      corriger: async (scene) => {
        await scene.taper(champ(scene.page, 'Pression systolique'), scene.donnee('systolique'));
        await finaliser(scene);
        const remplie = formulaires(scene.page).getByRole('listitem').filter({ hasText: formulaire.titre }).filter({ hasText: scene.donnee('systolique') }).first();
        await expect(formulaires(scene.page).getByRole('status').first()).toContainText(`Fiche « ${formulaire.titre} » enregistrée.`);
        await scene.montrer(formulaires(scene.page).getByRole('heading', { name: 'Fiches remplies' }));
        await scene.montrer(remplie);
      },
    },
  },
};
