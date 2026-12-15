import { Locator, expect } from '@playwright/test';

import { ecrireParLApi } from '../../ovh/librairie/api-ovh';
import { namACleFausse, personneFictive } from '../../ovh/librairie/nam-ovh';
import { EXECUTION } from '../../ovh/librairie/ovh';
import { trouverDePageEnPage } from './aides/pagination-filmee';
import { Coulisses, enCoulisses } from './moteur/coulisses';
import { Scene, motif, nomExact } from './moteur/scene';
import { filmerLeProfil } from './moteur/tournage';

/** Acte 3 — une personne entre au registre, et sa demande dans la file (`profil-accueil-et-inscription.md`). */

const ROSE = personneFictive(EXECUTION, 1);
const REGISTRE = '/api/registre-usagers';

/** La demande reçue à la diapositive 5, que les suivantes retrouvent; recréée hors champ si elles se tournent seules. */
let demandeDeRose: string | null = null;

const bouton = (racine: Scene['page'] | Locator, nom: string): Locator => racine.getByRole('button', { name: nomExact(nom) });

async function lire<T>(scene: Scene, chemin: string): Promise<T> {
  const reponse = await scene.page.request.get(chemin);
  expect(reponse.status(), `GET ${chemin}`).toBe(200);
  return (await reponse.json()) as T;
}

// --- Le registre (diapositives 2 à 4)

/** Le nom porte le suffixe : la recherche par nom ne retrouve alors que la personne de ce tournage. */
const nomDeRose = (scene: Scene): string => scene.suffixe(String(scene.diapositive.donnees['nom'] ?? 'Lavoie'));
const nomAffiche = (scene: Scene): string => `${nomDeRose(scene)}, ${String(scene.diapositive.donnees['prenom'] ?? 'Rose')}`;

/** Le NAM est la clé du registre : inscrire deux fois Rose Lavoie rend la même fiche. */
async function inscrireRose(scene: Scene): Promise<string> {
  const fiche = await ecrireParLApi(scene.page, REGISTRE, {
    nam: ROSE.nam, nom: nomDeRose(scene), prenom: 'Rose', dateDeNaissance: ROSE.dateDeNaissance,
  }) as { identifiant: string };
  return fiche.identifiant;
}

const champNam = (scene: Scene): Locator => scene.page.getByLabel("Numéro d'assurance maladie", { exact: true });

async function saisirLaFiche(scene: Scene, nam: string): Promise<void> {
  const fermerLaRecherche = bouton(scene.page, 'Fermer la recherche détaillée');
  if (await fermerLaRecherche.isVisible()) await scene.cliquer(fermerLaRecherche);
  await scene.cliquer(bouton(scene.page, 'Nouvelle fiche'));
  await scene.taper(scene.page.getByLabel('Nom de famille'), nomDeRose(scene));
  await scene.taper(scene.page.getByLabel('Prénom', { exact: true }), scene.donnee('prenom'));
  await scene.fixer(scene.page.getByLabel('Date de naissance', { exact: true }), ROSE.dateDeNaissance);
  await scene.taper(champNam(scene), nam);
}

async function creerLaFiche(scene: Scene): Promise<string> {
  const reponse = scene.page.waitForResponse((une) => une.request().method() === 'POST' && new URL(une.url()).pathname === REGISTRE);
  await scene.cliquer(bouton(scene.page, 'Créer la fiche'));
  const recue = await reponse;
  expect(recue.status(), 'la fiche est enregistrée').toBe(201);
  return ((await recue.json()) as { identifiant: string }).identifiant;
}

const registre = (scene: Scene): Locator => scene.page.getByRole('tabpanel', { name: 'Registre' });
const ligneDeRose = (scene: Scene): Locator => registre(scene).getByRole('row').filter({ hasText: nomAffiche(scene) });

async function ouvrirLaFicheDeRose(scene: Scene): Promise<void> {
  await scene.cliquer(ligneDeRose(scene).getByRole('link'));
  await expect(scene.titre(nomAffiche(scene))).toBeVisible();
  await scene.montrer(scene.titre(nomAffiche(scene)), 2000);
}

let ficheDeRose = '';

// --- Les demandes (diapositives 5 à 7)

interface DemandeLue { readonly identifiant: string; readonly objet: string }

/** Hors champ : la demande de la diapositive 5, quand la diapositive se tourne sans elle. */
async function recevoirLaDemandeDeRose(scene: Scene): Promise<void> {
  if (demandeDeRose) return;
  const usager = await inscrireRose(scene);
  const recue = await enCoulisses('inscription', (coulisses) => recevoir(coulisses, {
    usager, service: 'SOINS_INFIRMIERS', provenance: 'MEDECIN', priorite: 'REGULIERE', recueIlYADesJours: 0,
    objet: scene.suffixe("Évaluation à domicile après congé de l'hôpital"), elementsManquants: 'Résumé de congé',
  }));
  demandeDeRose = recue.identifiant;
}

/** Une demande de la file, telle que l'écrit `demandesDeLaFile` : les valeurs de référentiel par leur code. */
interface DemandeEcrite {
  readonly usager: string; readonly service: string; readonly provenance: string; readonly priorite: string; readonly objet: string;
  readonly recueIlYADesJours: number; readonly echeanceIlYADesJours?: number; readonly elementsManquants?: string;
  readonly geste?: 'assigner' | 'suspendre';
}

const ilYA = (jours: number): string => new Date(Date.now() - jours * 24 * 60 * 60 * 1000 - 60_000).toISOString();

async function recevoir(coulisses: Coulisses, ecrite: DemandeEcrite): Promise<DemandeLue> {
  const equipes = await coulisses.lire<readonly { identifiant: string; libelle: string }[]>('/api/organisation/equipes');
  const equipe = equipes.find((une) => une.libelle === 'Soutien à domicile — secteur Nord');
  expect(equipe, 'l’équipe du secteur Nord existe').toBeDefined();
  return coulisses.ecrire<DemandeLue>('/api/demandes', {
    usager: ecrite.usager, programme: null, territoire: null, equipe: equipe!.identifiant, objet: ecrite.objet,
    service: await coulisses.valeur('service-offert', ecrite.service),
    provenance: await coulisses.valeur('provenance-de-demande', ecrite.provenance),
    priorite: await coulisses.valeur('priorite-de-demande', ecrite.priorite),
    elementsManquants: ecrite.elementsManquants ?? null, recueA: ilYA(ecrite.recueIlYADesJours),
    echeance: ecrite.echeanceIlYADesJours === undefined ? null : ilYA(ecrite.echeanceIlYADesJours),
  });
}

/** Une plateforme neuve a une file presque vide : ni pagination, ni demande assignée, en attente ou échue à montrer. */
async function garnirLaFile(scene: Scene): Promise<void> {
  const ecrites = scene.diapositive.donnees['demandesDeLaFile'] as readonly DemandeEcrite[];
  await enCoulisses('intervenante', async (coulisses) => {
    const { elements } = await coulisses.lire<{ elements: readonly DemandeLue[] }>('/api/demandes?categorie=OUVERTES&taille=100');
    const presentes = new Set(elements.map((demande) => demande.objet));
    for (const ecrite of ecrites.filter((une) => !presentes.has(une.objet))) {
      const { identifiant } = await recevoir(coulisses, ecrite);
      if (ecrite.geste === 'assigner') {
        await coulisses.ecrire(`/api/demandes/${identifiant}/assignation`, { intervenant: scene.donnee('intervenant'), motif: null });
      }
      if (ecrite.geste === 'suspendre') {
        await coulisses.ecrire(`/api/demandes/${identifiant}/transitions`, { transition: 'SUSPENDRE', motif: scene.donnee('motifDeSuspension') });
      }
    }
  });
}

/** Le rôle d'inscription lit les listes d'attente sans les gérer : l'inscription est le geste de l'équipe. */
async function inscrireEnListeDAttente(scene: Scene): Promise<void> {
  await recevoirLaDemandeDeRose(scene);
  await enCoulisses('intervenante', async (coulisses) => {
    const { elements } = await coulisses.lire<{ elements: readonly { demande: string }[] }>(
      `/api/demandes/listes-d-attente?service=${await coulisses.valeur('service-offert', 'SOINS_INFIRMIERS')}&taille=100`);
    if (elements.some((inscription) => inscription.demande === demandeDeRose)) return;
    await coulisses.ecrire(`/api/demandes/${demandeDeRose}/liste-d-attente`, {});
  });
}

const lienDeLaDemande = (scene: Scene): Locator => scene.page.locator('main').locator(`a[href$="/demandes/${demandeDeRose}"]`);

const inscription = (scene: Scene): Locator => scene.page.getByRole('list', { name: 'Inscriptions en attente' })
  .locator('> li').filter({ has: scene.page.locator(`a[href$="/demandes/${demandeDeRose}"]`) });

const categorie = (scene: Scene, nom: string): Locator => scene.page.getByRole('list', { name: 'Catégories de la file' })
  .getByRole('button', { name: new RegExp(`^${motif(nom)} \\(\\d+\\)$`) });

/** Le décompte affiché est celui de la catégorie choisie. */
async function filtrer(scene: Scene, nom: string): Promise<void> {
  await scene.cliquer(categorie(scene, nom));
  await expect(categorie(scene, nom)).toHaveAttribute('aria-pressed', 'true');
  const nombre = /\((\d+)\)/.exec((await categorie(scene, nom).textContent()) ?? '')?.[1];
  expect(Number(nombre), `la catégorie ${nom} n’est pas vide`).toBeGreaterThan(0);
  const decompte = scene.page.getByRole('status').filter({ hasText: new RegExp(`affichée\\(s\\) sur ${nombre}\\.`) });
  await expect(decompte).toBeVisible();
  await scene.montrer(decompte, 900);
}

filmerLeProfil('accueil-et-inscription', 'Accueil et inscription', {
  'DEMO-INS-01': {
    gestes: {
      connexion: (scene) => scene.seConnecter(),
      accueil: (scene) => scene.montrer(scene.page.getByRole('navigation', { name: 'Vos espaces' }), 2500),
      navigation: (scene) => scene.parcourirLaNavigation(),
    },
  },
  'DEMO-INS-02': {
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller('Usagers', 'Usagers', /^Usagers$/);
        await scene.cliquer(bouton(scene.page, 'Recherche détaillée'));
        await scene.montrer(scene.page.getByRole('search', { name: nomExact("Recherche détaillée d'un usager") }));
      },
      chercher: async (scene) => {
        const recherche = scene.page.getByRole('search', { name: nomExact("Recherche détaillée d'un usager") });
        await scene.taper(recherche.getByLabel('Nom', { exact: true }), nomDeRose(scene));
        await scene.taper(recherche.getByLabel('Prénom', { exact: true }), scene.donnee('prenom'));
        await scene.cliquer(bouton(recherche, 'Rechercher'));
        await scene.montrer(scene.page.getByText(new RegExp(motif(scene.donnee('aucun')))), 2000);
      },
    },
  },
  'DEMO-INS-03': {
    gestes: {
      saisir: (scene) => saisirLaFiche(scene, namACleFausse(ROSE.nam)),
      refus: async (scene) => {
        await scene.montrer(scene.page.getByText(new RegExp(motif(scene.donnee('refus')))), 2000);
        const creer = bouton(scene.page, 'Créer la fiche');
        await expect(creer).toBeDisabled();
        await scene.montrer(creer);
      },
      corriger: async (scene) => {
        await scene.taper(champNam(scene), ROSE.nam);
        await expect(bouton(scene.page, 'Créer la fiche')).toBeEnabled();
        await scene.montrer(bouton(scene.page, 'Créer la fiche'));
      },
      creer: async (scene) => {
        ficheDeRose = await creerLaFiche(scene);
        await trouverDePageEnPage(scene, registre(scene), ligneDeRose(scene));
        await scene.montrer(ligneDeRose(scene), 1800);
        await ouvrirLaFicheDeRose(scene);
      },
    },
  },
  'DEMO-INS-04': {
    avant: async (scene) => { ficheDeRose = await inscrireRose(scene); },
    gestes: {
      encore: async (scene) => {
        await scene.aller('Usagers', 'Usagers', /^Usagers$/);
        await saisirLaFiche(scene, ROSE.nam);
        expect(await creerLaFiche(scene), 'un seul dossier par NAM').toBe(ficheDeRose);
        await trouverDePageEnPage(scene, registre(scene), ligneDeRose(scene));
        await expect(ligneDeRose(scene)).toHaveCount(1);
        await scene.montrer(ligneDeRose(scene), 1800);
      },
      fiche: async (scene) => {
        await ouvrirLaFicheDeRose(scene);
        expect(scene.page.url(), 'le même dossier').toContain(ficheDeRose);
      },
    },
  },
  'DEMO-INS-05': {
    avant: async (scene) => { await inscrireRose(scene); },
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller('Demandes', 'Demandes', 'Demandes de services');
        await scene.cliquer(bouton(scene.page, 'Recevoir une demande'));
        await scene.montrer(scene.page.getByRole('heading', { level: 2, name: 'Recevoir une demande' }));
      },
      usager: async (scene) => {
        await scene.taper(scene.page.getByLabel("Nom de l'usager"), scene.suffixe(scene.donnee('usager')));
        await scene.cliquer(bouton(scene.page, "Chercher l'usager"));
        const choisie = scene.page.getByLabel('Usager', { exact: true });
        await expect(choisie.locator('option:checked')).toContainText(`${scene.suffixe(scene.donnee('usager'))}, Rose`);
        await scene.montrer(choisie, 1800);
      },
      service: async (scene) => {
        await scene.choisir(scene.page.getByLabel('Service demandé'), scene.donnee('service'));
        await scene.choisir(scene.page.getByLabel('Provenance'), scene.donnee('provenance'));
        await scene.choisir(scene.page.getByLabel('Priorité', { exact: true }), scene.donnee('priorite'));
        await scene.choisir(scene.page.getByLabel('Équipe qui la prend'), scene.donnee('equipe'));
      },
      objet: async (scene) => {
        await scene.taper(scene.page.getByLabel('Objet de la demande'), scene.donnee('objet'));
        await scene.taper(scene.page.getByLabel('Éléments manquants (facultatif)'), scene.donnee('elementsManquants'));
        const creation = scene.page.waitForResponse((une) => une.request().method() === 'POST' && new URL(une.url()).pathname === '/api/demandes');
        await scene.cliquer(bouton(scene.page, 'Enregistrer la demande'));
        const recue = await creation;
        expect(recue.status(), 'la demande est reçue').toBe(201);
        demandeDeRose = ((await recue.json()) as DemandeLue).identifiant;
        const message = scene.page.getByRole('region', { name: 'Messages' }).getByText(/^Demande de .+ reçue\.$/);
        await expect(message.first()).toBeVisible();
      },
      fiche: async (scene) => {
        await trouverDePageEnPage(scene, scene.page.locator('main'), lienDeLaDemande(scene));
        await scene.cliquer(lienDeLaDemande(scene));
        const fiche = scene.page.getByRole('region', { name: 'La demande', exact: true });
        await expect(fiche).toContainText(scene.donnee('elementsManquants'));
        await expect(fiche).toContainText(scene.donnee('provenance'));
        await scene.montrer(fiche.getByText(scene.donnee('elementsManquants')), 2000);
      },
    },
  },
  'DEMO-INS-06': {
    avant: inscrireEnListeDAttente,
    depart: async (scene) => { await scene.page.goto(`/demandes/${demandeDeRose}`, { waitUntil: 'networkidle' }); },
    gestes: {
      demande: async (scene) => {
        await scene.montrer(scene.titre(/^Demande — /));
        await expect(scene.page.getByRole('toolbar', { name: 'Traiter la demande' })).toHaveCount(0);
        await scene.montrer(scene.page.getByRole('region', { name: 'La demande', exact: true }), 2000);
      },
      liste: async (scene) => {
        await scene.aller('Demandes', "Listes d'attente", 'Demandes de services');
        await scene.choisir(scene.page.getByLabel('Service', { exact: true }), scene.donnee('service'));
        await trouverDePageEnPage(scene, scene.page.locator('main'), inscription(scene));
        await expect(inscription(scene)).toHaveCount(1);
        await scene.montrer(inscription(scene).locator('.ligne__meta').first(), 2500);
      },
      historique: async (scene) => {
        await scene.cliquer(inscription(scene).getByRole('button', { name: /^Historique/ }));
        await scene.montrer(inscription(scene).getByRole('list').getByRole('listitem'), 2000);
      },
      lecture: async (scene) => {
        await expect(inscription(scene).getByRole('button')).toHaveCount(1);
        await scene.montrer(inscription(scene).locator('.actions'), 2500);
      },
    },
  },
  'DEMO-INS-07': {
    avant: async (scene) => {
      await recevoirLaDemandeDeRose(scene);
      await garnirLaFile(scene);
    },
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller('Demandes', 'Demandes', 'Demandes de services');
        await expect(categorie(scene, 'Toutes')).not.toHaveText(/\(0\)/);
        await scene.montrer(scene.page.getByRole('list', { name: 'Catégories de la file' }), 2000);
      },
      incompletes: async (scene) => {
        await filtrer(scene, 'Incomplètes');
        await trouverDePageEnPage(scene, scene.page.locator('main'), lienDeLaDemande(scene));
        await scene.montrer(lienDeLaDemande(scene), 1800);
      },
      autres: async (scene) => {
        for (const nom of scene.diapositive.donnees['autres'] as readonly string[]) await filtrer(scene, nom);
      },
      pagination: async (scene) => {
        await filtrer(scene, 'Toutes');
        const pied = scene.page.locator('main nav.pagination');
        for (const [cible, debut] of [['suivante', '11'], ['precedente', '1']] as const) {
          await scene.cliquer(pied.locator(`[data-cible="${cible}"]`));
          await expect(pied.locator('p.etat')).toHaveText(new RegExp(`Lignes ${debut} à`));
          await scene.montrer(pied.locator('p.etat'), 1500);
        }
      },
    },
  },
  'DEMO-INS-08': {
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller('Usagers', "Doublons d'usagers", "Doublons d'usagers");
        await scene.montrer(scene.titre());
      },
      etat: async (scene) => {
        const contenu = scene.page.locator('main').getByText('Aucun doublon à décider.').or(scene.page.getByRole('button', { name: 'Fusionner' }));
        await scene.montrer(contenu, 1800);
        await scene.montrer(scene.page.getByText(new RegExp(motif(scene.donnee('regle')))), 2000);
      },
      decides: async (scene) => {
        const decides = scene.page.getByLabel('Afficher aussi les doublons déjà décidés');
        await scene.cliquer(decides);
        await expect(decides).toBeChecked();
        await scene.page.waitForLoadState('networkidle');
      },
    },
  },
  'DEMO-INS-09': {
    gestes: {
      tenter: (scene) => scene.tenterUneAdresseFermee('/rapports'),
      menu: (scene) => scene.montrerQuAucunMenuNyMene('/rapports'),
    },
    apres: (scene) => scene.verifierLeRefusDuServeur('/api/exploitation/billetterie', '/api/administration/parametres'),
  },
});
