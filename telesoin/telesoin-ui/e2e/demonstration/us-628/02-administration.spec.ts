import { Locator, expect } from '@playwright/test';

import { ecrireParLApi, statutDUnEffacement } from '../../ovh/librairie/api-ovh';
import { EXECUTION } from '../../ovh/librairie/ovh';
import { trouverDePageEnPage } from './aides/pagination-filmee';
import { enCoulisses } from './moteur/coulisses';
import { Scene, motif, nomExact } from './moteur/scene';
import { filmerLeProfil } from './moteur/tournage';

/** Acte 2 — l'établissement se configure, sans développement (`profil-administration.md`). */

const JOUR_MS = 24 * 60 * 60 * 1000;

/** Un jour au calendrier de l'établissement, compté depuis aujourd'hui. */
const jour = (decalage: number): string => new Intl.DateTimeFormat('en-CA', { timeZone: 'America/Montreal' })
  .format(new Date(Date.now() + decalage * JOUR_MS));

const listeDeDonnees = (scene: Scene, cle: string): readonly string[] => scene.diapositive.donnees[cle] as readonly string[];

const bouton = (racine: Scene['page'] | Locator, nom: string): Locator => racine.getByRole('button', { name: nomExact(nom) });

async function lire<T>(scene: Scene, chemin: string): Promise<T> {
  const reponse = await scene.page.request.get(chemin);
  expect(reponse.status(), `GET ${chemin}`).toBe(200);
  return (await reponse.json()) as T;
}

// --- Référentiels (diapositives 2, 3 et 8)

interface ValeurLue {
  readonly id: string; readonly code: string; readonly libelleFrancais: string; readonly libelleAnglais?: string | null;
  readonly active: boolean;
}

const laListe = (scene: Scene, type: string): Locator => scene.page.getByRole('region', { name: nomExact(type) });

async function choisirLaListe(scene: Scene, type: string): Promise<Locator> {
  await scene.cliquer(scene.page.getByRole('button', { name: new RegExp(`^${motif(type)}`) }));
  const region = laListe(scene, type);
  await expect(region.getByRole('table')).toBeVisible();
  return region;
}

async function ouvrirLaListe(scene: Scene, type: string): Promise<Locator> {
  await scene.aller('Administration', 'Référentiels', 'Référentiels');
  return choisirLaListe(scene, type);
}

/** Hors champ : la diapositive se tourne sans la précédente, sa liste déjà choisie. */
async function partirDeLaListe(scene: Scene): Promise<void> {
  await scene.page.goto('/referentiels', { waitUntil: 'networkidle' });
  await scene.page.getByRole('button', { name: new RegExp(`^${motif(scene.donnee('type'))}`) }).click();
  await expect(laListe(scene, scene.donnee('type')).getByRole('table')).toBeVisible();
}

const ligneDe = (region: Locator, libelle: string): Locator =>
  region.getByRole('row').filter({ has: region.page().getByRole('rowheader', { name: new RegExp(motif(libelle)) }) });

const codeSuffixe = (scene: Scene): string => `${scene.donnee('code')}_${EXECUTION}`;

/** Une prise interrompue laisse des valeurs actives : elles se désactivent avant d'en ajouter une autre. */
async function desactiverLesRestes(scene: Scene, type: string): Promise<void> {
  const valeurs = await lire<readonly ValeurLue[]>(scene, `/api/referentiels/${type}`);
  for (const reste of valeurs.filter((valeur) => valeur.code.startsWith(`${scene.donnee('code')}_`))) {
    await ecrireParLApi(scene.page, `/api/administration/referentiels/${type}/valeurs/${reste.id}/desactivation`, {});
  }
}

async function enregistrerLeLibelle(scene: Scene, libelle: string): Promise<void> {
  const dialogue = scene.page.getByRole('dialog', { name: 'Modifier une valeur' });
  await scene.taper(dialogue.getByLabel('Libellé français (obligatoire)'), libelle);
  await scene.cliquer(bouton(dialogue, 'Enregistrer'));
}

/** Le libellé est accepté : le serveur le confirme, puis la fenêtre se referme. */
async function changerLeLibelle(scene: Scene, libelle: string): Promise<void> {
  const reponse = scene.page.waitForResponse((une) => une.request().method() === 'PUT' && une.url().includes('/referentiels/'));
  await enregistrerLeLibelle(scene, libelle);
  expect((await reponse).status(), `le libellé « ${libelle} » s’enregistre`).toBe(200);
  await expect(scene.page.getByRole('dialog')).toBeHidden();
}

/** Le libellé d'origine de la première valeur, lu avant d'y toucher : c'est lui que la diapositive remet. */
let libelleDOrigine = '';

async function remplirLaValeur(scene: Scene, dialogue: Locator): Promise<void> {
  await scene.taper(dialogue.getByLabel('Libellé français (obligatoire)'), scene.suffixe(scene.donnee('libelleFrancais')));
  await scene.taper(dialogue.getByLabel('Libellé anglais (facultatif)'), scene.suffixe(scene.donnee('libelleAnglais')));
  await scene.taper(dialogue.getByLabel('Code', { exact: true }), codeSuffixe(scene));
  await scene.cliquer(bouton(dialogue, 'Enregistrer'));
}

const dialogueDAjout = (scene: Scene): Locator => scene.page.getByRole('dialog', { name: 'Ajouter une valeur' });

// --- Libellés de l'interface et paramètres (diapositives 4 à 7)

const rubrique = (scene: Scene, nom: string): Locator =>
  scene.page.getByRole('navigation', { name: 'Navigation principale' }).getByRole('link', { name: nomExact(nom) });

const surLeLibelle = (scene: Scene, geste: string, langue = ' (Français)'): Locator =>
  bouton(scene.page, `${geste} — ${scene.donnee('cle')}${langue}`);

const champDuParametre = (scene: Scene): Locator =>
  scene.page.getByRole('spinbutton', { name: new RegExp(`^${motif(scene.donnee('parametre'))} — en vigueur`) });

const regleParLieu = (scene: Scene): Locator => scene.page.getByRole('region', { name: nomExact(scene.donnee('parametre')) });

/** Un lieu de l'arbre : son titre et sa ligne « Vaut … (provenance) ». */
const lieu = (scene: Scene, nom: string): Locator =>
  regleParLieu(scene).locator('.ligne__principal')
    .filter({ has: scene.page.locator('.ligne__titre', { hasText: new RegExp(`— ${motif(nom)}`) }) });

const modifierLUnite = (scene: Scene): Locator =>
  bouton(regleParLieu(scene), `Modifier la valeur pour ${scene.donnee('unite')}`);

/**
 * Sans cela, les trois niveaux vaudraient tous le défaut du module : le Territoire Nord reçoit hors champ sa propre valeur,
 * dont l'unité hérite, puis la rend à la fin. Nulle : il revient à la valeur héritée.
 */
async function reglerLeTerritoire(scene: Scene, valeur: string | null): Promise<void> {
  await enCoulisses('administration', async (coulisses) => {
    const modules = await coulisses.lire<readonly {
      readonly module: string; readonly champs: readonly { readonly cle: string }[];
      readonly territoires: readonly { readonly code: string; readonly libelle: string }[];
    }[]>('/api/organisation/parametres-locaux');
    const regle = modules.find((module) => module.champs.some((champ) => champ.cle === scene.donnee('cle')))!;
    const { code } = regle.territoires.find((territoire) => territoire.libelle === scene.donnee('territoire'))!;
    await coulisses.ecrire(`/api/organisation/parametres-locaux/${regle.module}/${scene.donnee('cle')}`,
      { niveau: 'TERRITOIRE', code, valeur, effectifDu: null }, 'put');
  });
}

const donnerSaValeurAuTerritoire = (scene: Scene): Promise<void> => reglerLeTerritoire(scene, scene.donnee('valeurDuTerritoire'));
const rendreLeTerritoireALHeritage = (scene: Scene): Promise<void> => reglerLeTerritoire(scene, null);

// --- Cycles de vie (diapositive 9)

interface VersionDuCycle {
  readonly version: number;
  readonly contenu: { readonly etatInitial: string; readonly etats: readonly { readonly code: string; readonly libelle: string }[] };
}

const CYCLE_DES_DEMANDES = '/api/administration/cycles-de-vie/demande';

async function cycleEnVigueur(scene: Scene): Promise<VersionDuCycle> {
  const { versions } = await lire<{ versions: readonly VersionDuCycle[] }>(scene, CYCLE_DES_DEMANDES);
  return versions.reduce((derniere, une) => (une.version > derniere.version ? une : derniere));
}

/** Une prise interrompue laisserait l'état renommé à tout l'établissement : le libellé d'origine est republié. */
async function retablirLeCycle(scene: Scene): Promise<void> {
  const { contenu } = await cycleEnVigueur(scene);
  const [code, libelle] = [scene.donnee('codeDeLEtat'), scene.donnee('etat')];
  if (contenu.etats.some((etat) => etat.code === code && etat.libelle === libelle)) return;
  await ecrireParLApi(scene.page, `${CYCLE_DES_DEMANDES}/versions`,
    { ...contenu, etats: contenu.etats.map((etat) => (etat.code === code ? { ...etat, libelle } : etat)) });
}

async function publierLeCycle(scene: Scene, de: string, vers: string): Promise<void> {
  const champs = scene.page.getByRole('textbox', { name: /^Libellé de l’état \d+$/ });
  const valeurs = await champs.evaluateAll((elements) => elements.map((element) => (element as HTMLInputElement).value));
  expect(valeurs, `l’état « ${de} » est au cycle`).toContain(de);
  await scene.taper(champs.nth(valeurs.indexOf(de)), vers);
  const publier = scene.page.getByRole('button', { name: /^Publier la version \d+$/ });
  const version = /\d+/.exec((await publier.textContent()) ?? '')?.[0];
  await scene.cliquer(publier);
  const titre = scene.page.getByRole('heading', { name: `Version ${version} en vigueur` });
  await expect(titre).toBeVisible();
  await scene.montrer(titre);
}

// --- Dictionnaire des interventions (diapositive 10)

interface FicheLue {
  readonly type: string; readonly valeur: string; readonly libelle: string;
  readonly correspondances: readonly {
    readonly nomenclature: { readonly id?: string; readonly identifiant?: string; readonly libelle: string };
    readonly identifiant: string; readonly code: string; readonly valideAu?: string | null; readonly retiree?: boolean;
  }[];
}

/** L'entrée et la nomenclature de la diapositive, choisies avant de tourner. */
let entree = { libelle: '', nomenclature: '' };

/**
 * Une correspondance partie d'hier et fermée aujourd'hui occupe sa nomenclature jusqu'à demain : une seconde prise du
 * même jour prend l'autre nomenclature, puis l'entrée suivante.
 */
async function choisirLEntree(scene: Scene): Promise<void> {
  const nomenclatures = (await lire<readonly ValeurLue[]>(scene, '/api/referentiels/nomenclature-externe')).map((une) => une.libelleFrancais);
  const fiches = (await lire<readonly FicheLue[]>(scene, '/api/dictionnaire-des-interventions'))
    .filter((fiche) => fiche.type === 'type-d-intervention');
  const preferee = scene.donnee('entree');
  const ordonnees = [...fiches].sort((a, b) => Number(b.libelle === preferee) - Number(a.libelle === preferee));
  for (const fiche of ordonnees) {
    const occupees = new Set(fiche.correspondances
      .filter((une) => !une.retiree && (!une.valideAu || une.valideAu > jour(-1))).map((une) => une.nomenclature.libelle));
    const nomenclature = nomenclatures.find((une) => !occupees.has(une));
    if (nomenclature) {
      entree = { libelle: fiche.libelle, nomenclature };
      return;
    }
  }
  throw new Error('Aucune entrée du dictionnaire n’accueille de correspondance partie d’hier.');
}

const codeDeLaCorrespondance = (scene: Scene): string => `${scene.donnee('code')}-${EXECUTION}`;

const correspondance = (scene: Scene): Locator =>
  scene.page.getByRole('list', { name: nomExact(`Correspondances de ${entree.libelle}`) }).getByRole('listitem')
    .filter({ hasText: codeDeLaCorrespondance(scene) });

const fermerLaCorrespondance = (scene: Scene): Locator =>
  bouton(scene.page, `Fermer la correspondance ${codeDeLaCorrespondance(scene)} de ${entree.libelle}`);

// --- Règles par type de prestataire (diapositive 11)

const reglesDuType = (scene: Scene): Locator => scene.page.getByRole('region', { name: nomExact(`Règles de ${scene.donnee('type')}`) });

/** Une case déjà cochée par une prise précédente se montre, sans la décocher. */
async function cocher(scene: Scene, groupe: Locator, nom: string): Promise<void> {
  const option = groupe.getByRole('checkbox', { name: nomExact(nom) });
  if (await option.isChecked()) await scene.montrer(option, 500);
  else await scene.cliquer(option);
  await expect(option).toBeChecked();
}

const groupeDesPieces = (scene: Scene): Locator =>
  reglesDuType(scene).getByRole('group', { name: nomExact("Catégories de pièces que l'équipe peut lui ouvrir") });

// --- Règles de signature (diapositive 12)

const regleDuPlan = (scene: Scene): Locator => scene.page
  .getByRole('list', { name: nomExact(`Règles de la matrice — ${scene.donnee('typeDeDocument')}`) })
  .getByRole('listitem').filter({ has: scene.page.getByRole('heading', { name: nomExact(scene.donnee('typeDePlan')) }) });

filmerLeProfil('administration', "Administration de l'établissement", {
  'DEMO-ADM-01': {
    gestes: {
      connexion: (scene) => scene.seConnecter(),
      accueil: (scene) => scene.montrer(scene.page.getByRole('navigation', { name: 'Vos espaces' }), 2500),
      navigation: async (scene) => {
        await scene.parcourirLaNavigation();
        await scene.cliquer(rubrique(scene, 'Administration'));
        await scene.montrer(scene.titre('Administration'));
      },
    },
  },
  'DEMO-ADM-02': {
    avant: async (scene) => {
      const valeurs = await lire<readonly ValeurLue[]>(scene, '/api/referentiels/type-d-absence');
      libelleDOrigine = valeurs[0]!.libelleFrancais;
      expect(libelleDOrigine, 'la liste part de ses libellés d’origine').not.toContain(scene.donnee('suffixe'));
    },
    gestes: {
      referentiels: async (scene) => {
        const region = await ouvrirLaListe(scene, scene.donnee('type'));
        await scene.montrer(region.getByRole('row').nth(1));
      },
      modifier: async (scene) => {
        await scene.cliquer(laListe(scene, scene.donnee('type')).getByRole('button', { name: /^Modifier — / }));
        await scene.montrer(scene.page.getByRole('dialog').getByLabel('Libellé français (obligatoire)'));
      },
      vide: async (scene) => {
        await enregistrerLeLibelle(scene, '');
        const dialogue = scene.page.getByRole('dialog', { name: 'Modifier une valeur' });
        const champ = dialogue.getByLabel('Libellé français (obligatoire)');
        expect(await champ.evaluate((element) => (element as HTMLInputElement).validity.valueMissing), 'le libellé vide est refusé').toBe(true);
        await expect(champ).toBeFocused();
        await scene.montrer(champ);
      },
      renommer: async (scene) => {
        const renomme = `${libelleDOrigine} ${scene.donnee('suffixe')}`;
        await changerLeLibelle(scene, renomme);
        await scene.montrer(ligneDe(laListe(scene, scene.donnee('type')), renomme), 2000);
      },
      retablir: async (scene) => {
        const region = laListe(scene, scene.donnee('type'));
        await scene.cliquer(bouton(region, `Modifier — ${libelleDOrigine} ${scene.donnee('suffixe')}`));
        await changerLeLibelle(scene, libelleDOrigine);
        await expect(region.getByRole('table')).not.toContainText(scene.donnee('suffixe'));
        await scene.montrer(ligneDe(region, libelleDOrigine), 2000);
      },
    },
  },
  'DEMO-ADM-03': {
    avant: (scene) => desactiverLesRestes(scene, 'type-d-absence'),
    depart: partirDeLaListe,
    gestes: {
      ajouter: async (scene) => {
        await scene.cliquer(bouton(laListe(scene, scene.donnee('type')), 'Ajouter une valeur'));
        await remplirLaValeur(scene, dialogueDAjout(scene));
        await expect(dialogueDAjout(scene)).toBeHidden();
      },
      liste: async (scene) => {
        const region = laListe(scene, scene.donnee('type'));
        const ligne = ligneDe(region, scene.suffixe(scene.donnee('libelleFrancais')));
        await trouverDePageEnPage(scene, region, ligne);
        await expect(ligne).toContainText('Active');
        await scene.montrer(ligne, 2000);
      },
      doublon: async (scene) => {
        await scene.cliquer(bouton(laListe(scene, scene.donnee('type')), 'Ajouter une valeur'));
        await remplirLaValeur(scene, dialogueDAjout(scene));
        const refus = scene.page.getByText(new RegExp(scene.donnee('refus')));
        await expect(refus.first()).toBeVisible();
        await scene.montrer(refus, 2500);
        await expect(dialogueDAjout(scene)).toBeVisible();
      },
      annuler: async (scene) => {
        await scene.cliquer(bouton(dialogueDAjout(scene), 'Annuler'));
        await expect(dialogueDAjout(scene)).toBeHidden();
        // L'avis était assombri derrière la fenêtre. Il s'efface de lui-même après quelques secondes : le geste
        // précédent l'a vérifié, celui-ci ne le remontre que s'il est encore là.
        const avis = scene.page.getByText(new RegExp(scene.donnee('refus'))).first();
        if (await avis.isVisible()) await scene.montrer(avis, 1500);
      },
      desactiver: async (scene) => {
        const region = laListe(scene, scene.donnee('type'));
        const libelle = scene.suffixe(scene.donnee('libelleFrancais'));
        await trouverDePageEnPage(scene, region, ligneDe(region, libelle));
        await scene.cliquer(bouton(region, `Désactiver — ${libelle}`));
        const reactiver = bouton(region, `Réactiver — ${libelle}`);
        await trouverDePageEnPage(scene, region, reactiver);
        await expect(ligneDe(region, libelle)).toContainText('Désactivée');
        await scene.montrer(reactiver, 2000);
      },
    },
  },
  'DEMO-ADM-04': {
    avant: async (scene) => {
      // Une prise interrompue laisserait « Gestion » au menu de tout l'établissement.
      await statutDUnEffacement(scene.page, `/api/administration/libelles/${scene.donnee('cle')}/fr`);
    },
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller('Administration', "Libellés de l'interface", "Libellés de l'interface");
        await scene.montrer(scene.page.getByRole('status').filter({ hasText: /libellés/ }));
      },
      chercher: async (scene) => {
        await scene.taper(scene.page.getByLabel('Rechercher un libellé'), scene.donnee('cle'));
        await scene.cliquer(bouton(scene.page, 'Rechercher'));
        await scene.montrer(surLeLibelle(scene, 'Modifier'));
      },
      modifier: async (scene) => {
        await scene.cliquer(surLeLibelle(scene, 'Modifier'));
        await scene.taper(scene.page.getByLabel('Nouveau libellé (Français)'), scene.donnee('libelle'));
      },
      enregistrer: async (scene) => {
        await scene.cliquer(bouton(scene.page, 'Enregistrer'));
        await expect(rubrique(scene, scene.donnee('libelle'))).toBeVisible();
        await scene.montrer(rubrique(scene, scene.donnee('libelle')), 2500);
      },
      historique: async (scene) => {
        await scene.cliquer(surLeLibelle(scene, 'Historique', ''));
        const ligne = scene.page.getByRole('listitem').filter({ hasText: `Français : « ${scene.donnee('libelle')} »` });
        await scene.montrer(ligne, 2000);
      },
      revenir: async (scene) => {
        await scene.cliquer(surLeLibelle(scene, 'Revenir au libellé livré'));
        await expect(rubrique(scene, scene.donnee('livre'))).toBeVisible();
        await scene.montrer(rubrique(scene, scene.donnee('livre')), 2000);
      },
    },
  },
  'DEMO-ADM-05': {
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller('Administration', 'Paramètres', /^Paramètres$/);
        await scene.montrer(scene.page.getByRole('heading', { level: 2 }));
      },
      saisir: async (scene) => {
        await scene.taper(champDuParametre(scene), scene.donnee('valeurInvalide'));
        await scene.montrer(scene.page.getByText(/^De 60 à/));
      },
      fixer: async (scene) => {
        const envois: string[] = [];
        scene.page.on('request', (requete) => { if (requete.method() !== 'GET' && requete.url().includes('/parametres')) envois.push(requete.url()); });
        await scene.cliquer(bouton(scene.page, `Fixer ${scene.donnee('parametre')}`));
        const champ = champDuParametre(scene);
        expect(await champ.evaluate((element) => (element as HTMLInputElement).validity.rangeUnderflow), 'la valeur est sous le minimum').toBe(true);
        await scene.montrer(champ, 2000);
        expect(envois, 'aucune valeur hors bornes ne part au serveur').toEqual([]);
      },
      recharger: async (scene) => {
        const enVigueur = (await champDuParametre(scene).ariaSnapshot()).match(/en vigueur : (\S+?)"/)?.[1] ?? '';
        await scene.page.reload({ waitUntil: 'networkidle' });
        const relu = scene.page.getByRole('spinbutton', { name: nomExact(`${scene.donnee('parametre')} — en vigueur : ${enVigueur}`) });
        await scene.montrer(relu, 2000);
      },
    },
  },
  'DEMO-ADM-06': {
    avant: donnerSaValeurAuTerritoire,
    apres: rendreLeTerritoireALHeritage,
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller('Administration', 'Paramètres par territoire', 'Paramètres par territoire');
        await scene.montrer(scene.titre());
      },
      regle: (scene) => scene.montrer(regleParLieu(scene).getByRole('heading', { level: 2 }), 2000),
      etablissement: (scene) => scene.montrer(regleParLieu(scene).getByText('Établissement'), 1800),
      territoire: (scene) => scene.montrer(lieu(scene, scene.donnee('territoire')), 1800),
      unite: (scene) => scene.montrer(lieu(scene, scene.donnee('unite')), 1800),
      provenance: async (scene) => {
        await expect(regleParLieu(scene)).toContainText('défaut du module');
        for (const nom of [scene.donnee('territoire'), scene.donnee('unite')]) {
          await expect(lieu(scene, nom)).toContainText('fixée pour le territoire');
          await scene.montrer(lieu(scene, nom).locator('.ligne__meta'), 1800);
        }
      },
    },
  },
  'DEMO-ADM-07': {
    avant: donnerSaValeurAuTerritoire,
    apres: rendreLeTerritoireALHeritage,
    depart: async (scene) => {
      await scene.page.goto('/parametres-locaux', { waitUntil: 'networkidle' });
      await scene.pointer(regleParLieu(scene).getByRole('heading', { level: 2 }));
    },
    gestes: {
      modifier: async (scene) => {
        await scene.montrer(regleParLieu(scene).getByRole('heading', { level: 2 }), 600);
        await scene.cliquer(modifierLUnite(scene));
      },
      saisir: (scene) => scene.taper(regleParLieu(scene).getByLabel(new RegExp(`Valeur pour ${motif(scene.donnee('unite'))}`)), scene.donnee('valeur')),
      enregistrer: async (scene) => {
        await scene.cliquer(bouton(regleParLieu(scene), 'Enregistrer la valeur'));
        await expect(lieu(scene, scene.donnee('unite'))).toContainText('fixée pour l’unité');
        await scene.montrer(lieu(scene, scene.donnee('unite')), 2000);
      },
      revenir: async (scene) => {
        await scene.cliquer(modifierLUnite(scene));
        await scene.cliquer(bouton(regleParLieu(scene), 'Revenir à la valeur héritée'));
        await expect(lieu(scene, scene.donnee('unite'))).toContainText('fixée pour le territoire');
        await scene.montrer(lieu(scene, scene.donnee('unite')), 2000);
      },
      historique: async (scene) => {
        const historique = regleParLieu(scene).locator('details').filter({ hasText: `Historique de ${scene.donnee('unite')}` });
        await scene.cliquer(historique.locator('summary'));
        await expect(historique).toContainText('retour à la valeur héritée');
        await scene.montrer(historique.getByRole('listitem').first(), 2000);
      },
    },
  },
  'DEMO-ADM-08': {
    avant: (scene) => desactiverLesRestes(scene, 'profession'),
    gestes: {
      ouvrir: async (scene) => {
        const region = await ouvrirLaListe(scene, scene.donnee('type'));
        await scene.montrer(region.getByRole('row').nth(1));
      },
      ajouter: async (scene) => {
        await scene.cliquer(bouton(laListe(scene, scene.donnee('type')), 'Ajouter une valeur'));
        await scene.taper(dialogueDAjout(scene).getByLabel('Libellé français (obligatoire)'), scene.suffixe(scene.donnee('profession')));
        await scene.taper(dialogueDAjout(scene).getByLabel('Code', { exact: true }), codeSuffixe(scene));
      },
      enregistrer: async (scene) => {
        await scene.cliquer(bouton(dialogueDAjout(scene), 'Enregistrer'));
        await expect(dialogueDAjout(scene)).toBeHidden();
        const region = laListe(scene, scene.donnee('type'));
        const ligne = ligneDe(region, scene.suffixe(scene.donnee('profession')));
        await trouverDePageEnPage(scene, region, ligne);
        await expect(ligne).toContainText('Active');
        await scene.montrer(ligne, 2000);
      },
      desactiver: async (scene) => {
        const region = laListe(scene, scene.donnee('type'));
        const ligne = ligneDe(region, scene.suffixe(scene.donnee('profession')));
        await scene.cliquer(ligne.getByRole('button', { name: /^Désactiver/ }));
        await trouverDePageEnPage(scene, region, ligne.filter({ hasText: 'Désactivée' }));
        await scene.montrer(ligne, 2000);
      },
      parametres: async (scene) => {
        await scene.aller('Administration', 'Paramètres', /^Paramètres$/);
        await scene.montrer(scene.page.getByRole('heading', { level: 2, name: nomExact(scene.donnee('module')) }));
        await scene.montrer(scene.page.getByText(new RegExp(motif(scene.donnee('parametre')))), 2500);
        await expect(scene.page.locator('main')).not.toContainText(/archivageDureeMois|NON_DECLARE|De\s+à\s*\./);
      },
    },
  },
  'DEMO-ADM-09': {
    avant: retablirLeCycle,
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller('Administration', 'Cycles de vie', 'Cycles de vie');
        await scene.montrer(scene.page.getByRole('heading', { name: /^Version \d+ en vigueur$/ }), 2000);
      },
      renommer: (scene) => publierLeCycle(scene, scene.donnee('etat'), scene.donnee('libelle')),
      historique: (scene) => scene.montrer(scene.page.getByText(/^Versions antérieures :/), 2500),
      retablir: (scene) => publierLeCycle(scene, scene.donnee('libelle'), scene.donnee('etat')),
    },
    apres: async (scene) => {
      const { contenu } = await cycleEnVigueur(scene);
      expect(contenu.etats.map((etat) => etat.libelle), 'le libellé d’origine est en vigueur').toContain(scene.donnee('etat'));
    },
  },
  'DEMO-ADM-10': {
    avant: choisirLEntree,
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller('Administration', 'Dictionnaire des interventions', 'Dictionnaire des interventions et des services');
        await scene.montrer(scene.page.getByRole('heading', { level: 2 }));
      },
      definir: async (scene) => {
        await scene.cliquer(bouton(scene.page, `Définir ${entree.libelle}`));
        await scene.taper(scene.page.getByLabel('Définition', { exact: true }), scene.donnee('definition'));
      },
      enregistrer: async (scene) => {
        const enregistrer = bouton(scene.page, 'Enregistrer la définition');
        await scene.cliquer(enregistrer);
        // Une prise précédente a pu laisser la même définition : seul le formulaire refermé prouve l'enregistrement.
        await expect(enregistrer).toHaveCount(0);
        const fiche = scene.page.getByRole('listitem').filter({ has: bouton(scene.page, `Définir ${entree.libelle}`) });
        await expect(fiche.locator('dl')).toContainText(scene.donnee('definition'));
        await scene.montrer(fiche.locator('dl'), 2000);
      },
      correspondance: async (scene) => {
        await scene.cliquer(bouton(scene.page, `Ajouter une correspondance à ${entree.libelle}`));
        await scene.choisir(scene.page.getByLabel('Nomenclature', { exact: true }), entree.nomenclature);
        await scene.taper(scene.page.getByLabel('Code dans la nomenclature'), codeDeLaCorrespondance(scene));
        await scene.fixer(scene.page.getByLabel('Valide du'), jour(-1));
      },
      ajouter: async (scene) => {
        await scene.cliquer(bouton(scene.page, 'Ajouter la correspondance'));
        await expect(correspondance(scene)).toContainText('en vigueur');
        await scene.montrer(correspondance(scene), 2000);
      },
      fermer: async (scene) => {
        await scene.cliquer(fermerLaCorrespondance(scene));
        await expect(correspondance(scene)).toContainText('hors vigueur');
        await expect(fermerLaCorrespondance(scene)).toHaveCount(0);
        await scene.montrer(correspondance(scene), 2500);
      },
    },
  },
  'DEMO-ADM-11': {
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller('Administration', 'Règles par type de prestataire', 'Règles par type de prestataire');
        await scene.montrer(scene.page.getByText(/Un type que vous n’avez pas réglé n’ouvre rien/), 2000);
      },
      type: async (scene) => {
        const liste = scene.page.getByLabel('Type de prestataire');
        const options = await liste.locator('option').allTextContents();
        await scene.choisir(liste, { index: options.findIndex((option) => option.trim().startsWith(scene.donnee('type'))) });
        await scene.montrer(reglesDuType(scene).getByRole('heading', { level: 2 }));
      },
      fonctions: async (scene) => {
        for (const fonction of listeDeDonnees(scene, 'fonctions')) await cocher(scene, reglesDuType(scene), fonction);
      },
      renseignements: async (scene) => {
        for (const champ of listeDeDonnees(scene, 'renseignements')) await cocher(scene, reglesDuType(scene), champ);
      },
      pieces: async (scene) => {
        const bascule = groupeDesPieces(scene).getByRole('checkbox', { name: nomExact(scene.donnee('bascule')) });
        const avant = await bascule.isChecked();
        await scene.cliquer(bascule);
        await expect(bascule).toBeChecked({ checked: !avant });
      },
      conditions: async (scene) => {
        for (const condition of listeDeDonnees(scene, 'conditions')) await cocher(scene, reglesDuType(scene), condition);
        const aucunePlage = reglesDuType(scene).getByText(/Aucune plage : le portail n’est ouvert à aucune heure/);
        if (await aucunePlage.isVisible()) await scene.cliquer(bouton(reglesDuType(scene), 'Ajouter une plage'));
        await scene.montrer(reglesDuType(scene).getByRole('group', { name: /^Plages horaires d’accès/ }), 1800);
      },
      publier: async (scene) => {
        await scene.taper(reglesDuType(scene).getByLabel('Motif du changement'), scene.suffixe(scene.donnee('motif')));
        await scene.cliquer(reglesDuType(scene).getByRole('button', { name: /^Publier la version \d+$/ }));
        const confirmation = scene.page.getByText(/Règles publiées/);
        await expect(confirmation.first()).toBeVisible();
      },
      versions: async (scene) => {
        const voir = bouton(scene.page, `Voir les versions publiées de ${scene.donnee('type')}`);
        if (await voir.isVisible()) await scene.cliquer(voir);
        const version = scene.page.locator('.versions li').filter({ hasText: scene.suffixe(scene.donnee('motif')) });
        await scene.montrer(version, 2500);
      },
    },
  },
  'DEMO-ADM-12': {
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller('Administration', 'Règles de signature', 'Règles de signature');
        await scene.montrer(scene.page.getByRole('heading', { level: 2, name: 'Règles en vigueur' }));
        await scene.montrer(regleDuPlan(scene), 1500);
      },
      regle: async (scene) => {
        const publication = scene.page.getByRole('region', { name: 'Publier une version' });
        await scene.choisir(publication.getByLabel('Type de document'), scene.donnee('typeDeDocument'));
        await scene.choisir(publication.getByLabel('Règle visée'), scene.donnee('typeDePlan'));
        await scene.cliquer(bouton(publication, 'Ajouter une étape'));
        await scene.choisir(publication.getByLabel('Nature de l’étape'), scene.donnee('nature'));
        await scene.choisir(publication.getByLabel('Rôle ou équipe'), scene.donnee('groupe'));
        await scene.taper(publication.getByLabel('Motif du changement'), scene.suffixe(scene.donnee('motif')));
      },
      publier: async (scene) => {
        await scene.cliquer(bouton(scene.page, 'Publier la version'));
        await expect(regleDuPlan(scene).locator('p').first()).toContainText(scene.donnee('groupe'));
        await expect(regleDuPlan(scene)).toContainText(scene.suffixe(scene.donnee('motif')));
        await scene.montrer(regleDuPlan(scene), 2500);
      },
    },
  },
  'DEMO-ADM-13': {
    gestes: {
      tenter: (scene) => scene.tenterUneAdresseFermee('/taches'),
      menu: (scene) => scene.montrerQuAucunMenuNyMene('/taches'),
    },
    apres: (scene) => scene.verifierLeRefusDuServeur('/api/taches', '/api/exploitation/etablissements'),
  },
});
