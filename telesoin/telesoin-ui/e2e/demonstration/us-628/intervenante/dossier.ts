import { Locator, Page, expect } from '@playwright/test';

import { Coulisses, enCoulisses } from '../moteur/coulisses';
import { Scene, motif, nomExact } from '../moteur/scene';
import type { Geste, MisesEnScene } from '../moteur/tournage';
import { AUJOURDHUI, USAGER, depuisLeDossier, laisserPartirLesMessages, messageAnnonce, ouvrirLOnglet, partage } from './communs';

/** Diapositives 15 à 22 : la fiche de l'usagère, son historique, sa santé, ses consignes, sa chronologie, ses pièces. */

const REGISTRE = `/api/registre-usagers/${USAGER.identifiant}`;

const PDF = Buffer.from('%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj 2 0 obj<</Type/Pages/Count 0/Kids[]>>endobj\ntrailer<</Root 1 0 R>>\n%%EOF\n');
/** Une photo, quand le type « Document clinique » n'admet que le PDF : la règle de format, pas un fichier corrompu. */
const JPEG = Buffer.from([0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10, 0x4a, 0x46, 0x49, 0x46, 0x00, 0x01, 0xff, 0xd9]);

const ficheSad = (page: Page): Locator => page.getByRole('region', { name: 'Fiche SAD' });
const identite = (page: Page): Locator => page.getByRole('region', { name: 'Identité et coordonnées' });
const enTete = (page: Page): Locator => page.getByRole('region', { name: 'Identité et consignes' });
const consignes = (page: Page): Locator => page.getByRole('region', { name: 'Consignes de sécurité', exact: true });
const pieces = (page: Page): Locator => page.getByRole('region', { name: 'Pièces jointes' });

const SUR_LA_FICHE = depuisLeDossier('fiche');

// ————— La fiche SAD —————

async function modifierLaFiche(scene: Scene): Promise<void> {
  await scene.cliquer(ficheSad(scene.page).getByRole('button', { name: 'Modifier la fiche' }));
  await expect(ficheSad(scene.page).getByRole('button', { name: 'Enregistrer la fiche' })).toBeVisible();
}

async function enregistrerLaFiche(scene: Scene): Promise<void> {
  await scene.cliquer(ficheSad(scene.page).getByRole('button', { name: 'Enregistrer la fiche' }));
  await expect(ficheSad(scene.page).getByRole('button', { name: 'Modifier la fiche' })).toBeVisible();
}

/** Retire, en modification, la rangée (personne, adresse) dont le champ porte exactement la valeur de la diapositive. */
async function retirerLaRangee(scene: Scene, nomDuGroupe: string, champ: string, valeur: string, bouton: RegExp): Promise<void> {
  await modifierLaFiche(scene);
  const groupe = scene.page.getByRole('group', { name: nomDuGroupe, exact: true });
  await expect(groupe.getByLabel(champ, { exact: true }).first()).toBeVisible();
  const valeurs = await groupe.getByLabel(champ, { exact: true })
    .evaluateAll((champs) => champs.map((element) => (element as HTMLInputElement).value));
  const rang = valeurs.indexOf(valeur);
  expect(rang, `la rangée « ${valeur} » est à la fiche`).toBeGreaterThanOrEqual(0);
  await scene.cliquer(groupe.getByRole('button', { name: bouton }).nth(rang));
  await enregistrerLaFiche(scene);
  await expect(ficheSad(scene.page)).not.toContainText(valeur);
}

interface Choix { readonly id: string }
interface Fiche {
  readonly version: number;
  readonly numeroDeDossier?: string | null;
  readonly langue?: Choix | null;
  readonly preferences?: string | null;
  readonly adresses: readonly { readonly type: Choix; readonly adresseCivique: string }[];
  readonly personnesRessources: readonly { readonly nom: string; readonly lien: Choix; readonly role: Choix }[];
  readonly identifiantsSources: readonly { readonly systeme: Choix; readonly valeur: string }[];
}

/** Hors champ : ce qu'un tournage interrompu aurait laissé à la fiche s'en retire, pour que le départ soit toujours le même. */
const nettoyerLaFiche = (cle: 'nom' | 'rue' | 'preference'): Geste => async (scene) => {
  const debut = scene.donnee(cle);
  await enCoulisses('intervenante', async ({ lire, ecrire }: Coulisses) => {
    const fiche = await lire<Fiche>(`${REGISTRE}/fiche`);
    if (!JSON.stringify(fiche).includes(debut)) return;
    await ecrire(`${REGISTRE}/fiche`, {
      version: fiche.version, numeroDeDossier: fiche.numeroDeDossier ?? null, langue: fiche.langue?.id ?? null,
      preferences: fiche.preferences?.startsWith(debut) ? null : fiche.preferences ?? null,
      adresses: fiche.adresses.filter((une) => !une.adresseCivique.startsWith(debut)).map((une) => ({ ...une, type: une.type.id })),
      personnesRessources: fiche.personnesRessources.filter((une) => !une.nom.startsWith(debut))
        .map((une) => ({ ...une, lien: une.lien.id, role: une.role.id })),
      identifiantsSources: fiche.identifiantsSources.map((une) => ({ ...une, systeme: une.systeme.id })),
    }, 'put');
  });
};

// ————— L'historique de la fiche —————

async function ouvrirLHistorique(scene: Scene): Promise<void> {
  await scene.cliquer(scene.page.getByRole('link', { name: 'Historique de la fiche' }));
  await expect(scene.titre('Historique de la fiche')).toBeVisible();
}

/** La version la plus récente, en tête de l'historique. */
const versionRecente = (page: Page): Locator =>
  page.locator('section').filter({ has: page.getByRole('heading', { name: /^Version \d+/ }) }).first();

// ————— Les consignes —————

const consigneDuFilm = (page: Page, texte: string): Locator =>
  consignes(page).getByRole('button', { name: new RegExp(`^Retirer la consigne « ${motif(texte)}`) });

/** Hors champ : les consignes d'un tournage interrompu se retirent, sans quoi le bandeau les porterait encore. */
async function retirerLesConsignesLaissees(scene: Scene): Promise<void> {
  await enCoulisses('intervenante', async ({ lire, ecrire }) => {
    for (const { identifiant, texte } of await lire<readonly { identifiant: string; texte: string }[]>(`${REGISTRE}/consignes-de-securite?toutes=false`)) {
      if (!texte.startsWith(scene.donnee('consigne'))) continue;
      await ecrire(`${REGISTRE}/consignes-de-securite/${identifiant}/retrait`, { motif: scene.donnee('motifRetrait') });
    }
  });
}

// ————— La chronologie —————

const filtres = (page: Page): Locator => page.getByRole('search', { name: 'Filtres de la chronologie' });
const elements = (page: Page): Locator => page.getByRole('list', { name: 'Éléments de la chronologie' });
const decompte = (page: Page): Locator => page.getByRole('status').filter({ hasText: /élément\(s\) affiché\(s\)/ })
  .or(page.getByText('Aucun élément ne répond aux filtres.')).first();

async function appliquerLesFiltres(scene: Scene): Promise<void> {
  const relue = scene.page.waitForResponse((reponse) => reponse.url().includes('/chronologie') && reponse.request().method() === 'GET');
  await scene.cliquer(filtres(scene.page).getByRole('button', { name: 'Appliquer les filtres' }));
  await (await relue).finished();
  await scene.montrer(decompte(scene.page));
}

export const DOSSIER_DE_L_USAGERE: MisesEnScene = {
  'DEMO-INT-15': {
    depart: ({ page }) => page.goto('/demandes', { waitUntil: 'networkidle' }).then(() => undefined),
    gestes: {
      ouvrir: async (scene) => {
        const { page } = scene;
        await scene.aller('Usagers', 'Usagers', 'Usagers');
        await scene.taper(page.getByRole('searchbox', { name: /Rechercher par nom/ }), scene.donnee('recherche'));
        await scene.cliquer(page.getByRole('table', { name: 'Fiches du registre des usagers' }).getByRole('link', { name: USAGER.nom, exact: true }));
        await expect(scene.titre(USAGER.nom)).toBeVisible();
        await scene.montrer(ficheSad(page));
      },
      masque: async (scene) => {
        await expect(identite(scene.page)).not.toContainText(scene.donnee('namFormate'));
        await scene.montrer(identite(scene.page).getByRole('definition').filter({ hasText: `se terminant par ${partage('usager')['namMasque']}` }));
      },
      afficher: async (scene) => {
        await scene.cliquer(identite(scene.page).getByRole('button', { name: 'Afficher le NAM' }));
        await scene.montrer(identite(scene.page).getByText(scene.donnee('namFormate')).first());
        await scene.montrer(identite(scene.page).getByText(/consigné au journal des accès/).first());
      },
    },
  },
  'DEMO-INT-16': {
    depart: SUR_LA_FICHE,
    avant: nettoyerLaFiche('nom'),
    gestes: {
      modifier: async (scene) => {
        await modifierLaFiche(scene);
        await scene.cliquer(personnes(scene.page).getByRole('button', { name: 'Ajouter une personne-ressource' }));
      },
      saisir: async (scene) => {
        const groupe = personnes(scene.page);
        await scene.taper(groupe.getByLabel('Nom', { exact: true }).last(), scene.suffixe(scene.donnee('nom')));
        await scene.choisir(groupe.getByLabel("Lien avec l'usager").last(), scene.donnee('lien'));
        await scene.choisir(groupe.getByLabel('Rôle', { exact: true }).last(), scene.donnee('role'));
        await scene.taper(groupe.getByLabel(/^Téléphone/).last(), scene.donnee('telephone'));
      },
      enregistrer: async (scene) => {
        await enregistrerLaFiche(scene);
        await scene.montrer(ficheSad(scene.page).getByText(scene.suffixe(scene.donnee('nom'))).first());
      },
      retirer: async (scene) => {
        await retirerLaRangee(scene, 'Personnes-ressources', 'Nom', scene.suffixe(scene.donnee('nom')), /^Retirer la personne/);
        await scene.montrer(ficheSad(scene.page).getByRole('heading', { name: 'Personnes-ressources' }));
      },
    },
  },
  'DEMO-INT-17': {
    depart: SUR_LA_FICHE,
    avant: nettoyerLaFiche('rue'),
    gestes: {
      modifier: async (scene) => {
        await modifierLaFiche(scene);
        const groupe = scene.page.getByRole('group', { name: 'Adresses', exact: true });
        await scene.cliquer(groupe.getByRole('button', { name: 'Ajouter une adresse' }));
        await scene.choisir(groupe.getByLabel("Nature de l'adresse").last(), scene.donnee('nature'));
        await scene.taper(groupe.getByLabel('Numéro civique et rue').last(), scene.suffixe(scene.donnee('rue')));
        await scene.taper(groupe.getByLabel('Municipalité').last(), scene.donnee('municipalite'));
        await scene.taper(groupe.getByLabel('Province').last(), scene.donnee('province'));
        await scene.taper(groupe.getByLabel('Code postal').last(), scene.donnee('codePostal'));
      },
      enregistrer: async (scene) => {
        await enregistrerLaFiche(scene);
        await scene.montrer(ficheSad(scene.page).getByText(scene.suffixe(scene.donnee('rue'))).first());
      },
      historique: async (scene) => {
        await ouvrirLHistorique(scene);
        await scene.montrer(versionRecente(scene.page).getByRole('cell', { name: new RegExp(motif(scene.suffixe(scene.donnee('rue')))) }).first());
      },
      retirer: async (scene) => {
        await ouvrirLOnglet(scene, 'Fiche');
        await retirerLaRangee(scene, 'Adresses', 'Numéro civique et rue', scene.suffixe(scene.donnee('rue')), /^Retirer l.adresse/);
        await scene.montrer(ficheSad(scene.page).getByRole('heading', { name: 'Adresses' }));
      },
    },
  },
  'DEMO-INT-18': {
    depart: SUR_LA_FICHE,
    avant: nettoyerLaFiche('preference'),
    gestes: {
      preference: async (scene) => {
        await modifierLaFiche(scene);
        const champ = ficheSad(scene.page).getByLabel('Préférences');
        preferenceDOrigine = await champ.inputValue();
        await scene.taper(champ, scene.suffixe(scene.donnee('preference')));
        await enregistrerLaFiche(scene);
        await scene.montrer(ficheSad(scene.page).getByText(scene.suffixe(scene.donnee('preference'))).first());
      },
      historique: async (scene) => {
        await ouvrirLHistorique(scene);
        const recente = versionRecente(scene.page);
        await expect(recente).toContainText(scene.donnee('auteur'));
        await scene.montrer(recente.getByRole('heading', { name: /^Version \d+/ }));
        for (const colonne of ['Avant', 'Après']) await scene.montrer(recente.getByRole('columnheader', { name: colonne }), 700);
        await scene.montrer(recente.getByRole('cell', { name: new RegExp(motif(scene.suffixe(scene.donnee('preference')))) }).first());
      },
      retablir: async (scene) => {
        await ouvrirLOnglet(scene, 'Fiche');
        await modifierLaFiche(scene);
        await scene.taper(ficheSad(scene.page).getByLabel('Préférences'), preferenceDOrigine);
        await enregistrerLaFiche(scene);
        await expect(ficheSad(scene.page)).not.toContainText(scene.donnee('preference'));
        await scene.montrer(ficheSad(scene.page).getByText('Préférences', { exact: true }));
      },
    },
  },
  'DEMO-INT-19': {
    depart: SUR_LA_FICHE,
    gestes: {
      sante: (scene) => ouvrirLOnglet(scene, 'Santé'),
      volets: async (scene) => {
        for (const volet of ['Problèmes de santé', 'Allergies et intolérances', 'Profil médicamenteux']) {
          await scene.montrer(scene.page.getByRole('region', { name: volet }), 1500);
        }
      },
    },
  },
  'DEMO-INT-20': {
    depart: depuisLeDossier('sante'),
    avant: retirerLesConsignesLaissees,
    gestes: {
      ajouter: async (scene) => {
        await ouvrirLOnglet(scene, 'Fiche');
        const region = consignes(scene.page);
        await scene.cliquer(region.getByRole('button', { name: 'Ajouter une consigne' }));
        await scene.choisir(region.getByLabel('Catégorie'), scene.donnee('categorie'));
        await scene.taper(region.getByLabel('Consigne', { exact: true }), scene.suffixe(scene.donnee('consigne')));
        await scene.cliquer(region.getByRole('button', { name: 'Enregistrer la consigne' }));
        await expect(consigneDuFilm(scene.page, scene.suffixe(scene.donnee('consigne')))).toBeVisible();
      },
      tete: async (scene) => {
        const texte = scene.suffixe(scene.donnee('consigne'));
        await scene.montrer(enTete(scene.page).getByText(texte).first());
        await ouvrirLOnglet(scene, 'Chronologie');
        await scene.montrer(enTete(scene.page).getByText(texte).first());
      },
      retirer: async (scene) => {
        await ouvrirLOnglet(scene, 'Fiche');
        const texte = scene.suffixe(scene.donnee('consigne'));
        await scene.cliquer(consigneDuFilm(scene.page, texte));
        await scene.taper(consignes(scene.page).getByLabel('Motif du retrait'), scene.donnee('motifRetrait'));
        await scene.cliquer(consignes(scene.page).getByRole('button', { name: 'Confirmer le retrait' }));
        await expect(enTete(scene.page)).not.toContainText(texte);
        await scene.montrer(enTete(scene.page));
      },
    },
  },
  'DEMO-INT-21': {
    depart: SUR_LA_FICHE,
    gestes: {
      ouvrir: async (scene) => {
        await ouvrirLOnglet(scene, 'Chronologie');
        await scene.montrer(elements(scene.page).getByRole('article').first());
      },
      texte: async (scene) => {
        const avant = await decompte(scene.page).innerText();
        await scene.taper(filtres(scene.page).getByLabel('Texte cherché'), scene.donnee('texte'));
        await appliquerLesFiltres(scene);
        await expect(decompte(scene.page)).not.toHaveText(avant);
        const premier = elements(scene.page).getByRole('article').first();
        await scene.cliquer(premier.getByRole('button', { name: /^Détails/ }));
        await expect(premier.getByRole('button', { name: /^Détails/ })).toHaveAttribute('aria-expanded', 'true');
        await scene.montrer(premier);
      },
      periode: async (scene) => {
        await scene.fixer(filtres(scene.page).getByLabel('Du (jour compris)'), AUJOURDHUI);
        await scene.fixer(filtres(scene.page).getByLabel('Au (jour compris)'), AUJOURDHUI);
        await appliquerLesFiltres(scene);
      },
      service: async (scene) => {
        const champs = filtres(scene.page);
        await scene.cliquer(champs.getByRole('button', { name: 'Effacer les filtres' }));
        await expect(champs.getByLabel('Texte cherché')).toHaveValue('');
        await scene.choisir(champs.getByRole('combobox', { name: 'Service', exact: true }), scene.donnee('service'));
        await appliquerLesFiltres(scene);
        const plus = champs.getByRole('button', { name: 'Plus de filtres' });
        if (!(await champs.getByLabel('Auteur (identifiant du compte)').isVisible())) await scene.cliquer(plus);
        await scene.taper(champs.getByLabel('Auteur (identifiant du compte)'), scene.donnee('auteur'));
        await appliquerLesFiltres(scene);
      },
    },
  },
  'DEMO-INT-22': {
    depart: depuisLeDossier('chronologie'),
    gestes: {
      decrire: async (scene) => {
        await ouvrirLOnglet(scene, 'Documents');
        await scene.choisir(pieces(scene.page).getByLabel('Type de pièce'), scene.donnee('typeDePiece'));
        await scene.taper(pieces(scene.page).getByLabel('Titre de la pièce'), scene.suffixe(scene.donnee('titrePiece')));
      },
      interdit: async (scene) => {
        await joindre(scene, { name: 'photo.jpg', mimeType: 'image/jpeg', buffer: JPEG });
        await messageAnnonce(scene, new RegExp(motif(scene.donnee('refus'))));
        await scene.tenir();
      },
      pdf: async (scene) => {
        await laisserPartirLesMessages(scene);
        await joindre(scene, { name: 'ordonnance.pdf', mimeType: 'application/pdf', buffer: PDF });
        // L'antivirus lit la pièce avant qu'elle n'entre au dossier.
        await expect(piece(scene)).toBeVisible({ timeout: 60_000 });
        await scene.montrer(piece(scene));
      },
      telecharger: async (scene) => {
        const telechargement = scene.page.waitForEvent('download');
        await scene.cliquer(piece(scene).getByRole('button', { name: /^Télécharger/ }));
        expect((await telechargement).suggestedFilename()).toMatch(/\.pdf$/);
      },
    },
  },
};

let preferenceDOrigine = '';

const personnes = (page: Page): Locator => page.getByRole('group', { name: 'Personnes-ressources', exact: true });
const piece = (scene: Scene): Locator => pieces(scene.page).getByRole('list', { name: 'Pièces jointes au dossier' })
  .getByRole('listitem').filter({ hasText: scene.suffixe(scene.donnee('titrePiece')) });

/** Le choix du fichier ouvre la fenêtre du système, que la capture ne filme pas : le pointeur désigne le champ. */
async function joindre(scene: Scene, fichier: { name: string; mimeType: string; buffer: Buffer }): Promise<void> {
  const champ = pieces(scene.page).getByLabel('Fichier à joindre');
  await scene.montrer(champ, 600);
  await champ.setInputFiles(fichier);
  await scene.tenir(600);
  await scene.cliquer(pieces(scene.page).getByRole('button', { name: nomExact('Joindre au dossier') }));
}
