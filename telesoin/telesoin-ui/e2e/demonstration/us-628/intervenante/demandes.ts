import { Locator, Page, expect } from '@playwright/test';

import { trouverDePageEnPage } from '../aides/pagination-filmee';
import { enCoulisses } from '../moteur/coulisses';
import { Scene, motif as motifDuNom } from '../moteur/scene';
import type { Geste, MisesEnScene } from '../moteur/tournage';
import { USAGER, dansJours, depuis, instantDe, laisserPartirLesMessages, lire, messageAnnonce, partage } from './communs';
import { assurerLePartenaire } from './preparation';

/** Diapositives 4 à 14 : la file des demandes et les gestes qui les traitent. Chaque diapositive reçoit sa demande. */

const DEMANDE = partage('demande');
const TITRE_DE_LA_FICHE = `Demande — ${USAGER.nom}`;

// ————— Repères de la fiche d'une demande —————

const barre = (page: Page): Locator => page.getByRole('toolbar', { name: 'Traiter la demande' });
const bouton = (page: Page, nom: string | RegExp): Locator => barre(page).getByRole('button', { name: nom, exact: typeof nom === 'string' });
const panneau = (page: Page): Locator => page.locator('#panneau-du-geste');
const motifDuGeste = (page: Page): Locator => panneau(page).getByLabel(/^Motif/);
const historique = (page: Page): Locator => page.getByRole('table', { name: 'Historique de la demande' });
const situation = (page: Page): Locator => page.getByRole('list', { name: 'Situation de la demande' });
const fiche = (page: Page): Locator => page.getByRole('region', { name: 'La demande', exact: true });
const orientations = (page: Page): Locator => page.getByRole('region', { name: 'Orientations' });
const ligneDeLHistorique = (page: Page, texte: string): Locator => historique(page).getByRole('row').filter({ hasText: texte }).last();

const confirmer = (scene: Scene): Promise<void> => scene.cliquer(panneau(scene.page).getByRole('button', { name: 'Confirmer', exact: true }));

async function autreGeste(scene: Scene, nom: string | RegExp): Promise<void> {
  const liste = scene.page.getByRole('list', { name: 'Autres gestes' });
  if (!(await liste.isVisible())) await scene.cliquer(bouton(scene.page, 'Autres gestes'));
  await scene.cliquer(liste.getByRole('button', { name: nom }));
}

/** Un geste se confirme d'abord sans motif : le refus, puis le motif, puis ce que l'historique en garde. */
async function confirmerAvecUnMotifExige(scene: Scene, refus: string, motif: string): Promise<void> {
  await confirmer(scene);
  await messageAnnonce(scene, new RegExp(motifDuNom(refus)));
  await scene.tenir();
  await confirmerAvecLeMotif(scene, motif);
}

async function confirmerAvecLeMotif(scene: Scene, motif: string): Promise<void> {
  await scene.taper(motifDuGeste(scene.page), motif);
  await confirmer(scene);
  await scene.montrer(ligneDeLHistorique(scene.page, motif));
}

async function prendreEnCharge(scene: Scene): Promise<void> {
  await scene.cliquer(bouton(scene.page, 'Prendre en charge'));
  await confirmer(scene);
  await expect(historique(scene.page)).toContainText('Prendre en charge');
}

async function assignerA(scene: Scene, porteur: string): Promise<void> {
  await scene.cliquer(bouton(scene.page, 'Assigner'));
  await scene.choisir(scene.page.getByLabel("Intervenant de l'équipe"), porteur);
}

// ————— La file et la réception —————

async function ouvrirLaFile(scene: Scene): Promise<void> {
  const aller = (): Promise<void> => scene.aller('Demandes', 'Demandes', 'Demandes de services');
  if (new URL(scene.page.url()).pathname === '/demandes') await aller();
  else await attendreLaFile(scene, aller);
}

/** La file se relit du serveur à chaque filtre : cliquer une ligne avant sa réponse, c'est viser une ligne qui s'en va. */
async function attendreLaFile(scene: Scene, geste: () => Promise<void>): Promise<void> {
  const relue = scene.page.waitForResponse((reponse) => reponse.request().method() === 'GET'
    && new URL(reponse.url()).pathname === '/api/demandes');
  await geste();
  await (await relue).finished();
}

const categorie = (page: Page, nom: string): Locator => page.getByRole('list', { name: 'Catégories de la file' })
  .getByRole('button', { name: new RegExp(`^${nom} \\(\\d+\\)$`) });

async function choisirLaCategorie(scene: Scene, nom: string): Promise<void> {
  const choisie = categorie(scene.page, nom);
  if ((await choisie.getAttribute('aria-pressed')) !== 'true') await attendreLaFile(scene, () => scene.cliquer(choisie));
  await expect(categorie(scene.page, nom)).toHaveAttribute('aria-pressed', 'true');
}

const lienDeLaDemande = (page: Page, identifiant: string): Locator => page.locator(`main a[href$="/demandes/${identifiant}"]`);

/**
 * La demande dans la catégorie affichée : la file se range de la plus ancienne à la plus récente, celle qu'on vient
 * de recevoir est donc en dernière page; à défaut, on feuillette depuis la première.
 */
async function trouverDansLaFile(scene: Scene, identifiant: string): Promise<Locator> {
  const lien = lienDeLaDemande(scene.page, identifiant);
  const numeros = scene.page.locator('main nav.pagination button.numero');
  if (!(await lien.isVisible()) && (await numeros.count()) > 0) {
    await laisserPartirLesMessages(scene);
    await attendreLaFile(scene, () => scene.cliquer(numeros.last()));
  }
  if (!(await lien.isVisible()) && (await numeros.count()) > 0) await attendreLaFile(scene, () => scene.cliquer(numeros.first()));
  await trouverDePageEnPage(scene, scene.page.locator('main'), lien);
  return lien;
}

async function ouvrirDepuisLaFile(scene: Scene, identifiant: string): Promise<void> {
  await choisirLaCategorie(scene, 'Nouvelles');
  await scene.cliquer(await trouverDansLaFile(scene, identifiant));
  await expect(scene.titre(TITRE_DE_LA_FICHE)).toBeVisible();
  await scene.page.waitForLoadState('networkidle');
}

async function ouvrirLaReception(scene: Scene): Promise<void> {
  await ouvrirLaFile(scene);
  await scene.cliquer(scene.page.getByRole('button', { name: 'Recevoir une demande' }));
  await expect(scene.page.getByLabel("Nom de l'usager")).toBeVisible();
}

async function chercherLUsagere(scene: Scene): Promise<void> {
  await scene.taper(scene.page.getByLabel("Nom de l'usager"), DEMANDE['usager']!);
  await scene.cliquer(scene.page.getByRole('button', { name: "Chercher l'usager" }));
  const choisi = scene.page.getByLabel('Usager', { exact: true });
  await expect(choisi).not.toHaveValue('');
  await expect(choisi.locator('option:checked')).toContainText(USAGER.nom);
  await scene.montrer(choisi, 600);
}

async function choisirLeServiceEtLaProvenance(scene: Scene): Promise<void> {
  await scene.choisir(scene.page.getByLabel('Service demandé'), DEMANDE['service']!);
  await scene.choisir(scene.page.getByLabel('Provenance'), DEMANDE['provenance']!);
}

async function choisirLaPrioriteEtLEquipe(scene: Scene): Promise<void> {
  await scene.choisir(scene.page.getByLabel('Priorité', { exact: true }), scene.donnee('priorite'));
  await scene.choisir(scene.page.getByLabel('Équipe qui la prend'), DEMANDE['equipe']!);
}

async function enregistrerLaDemande(scene: Scene): Promise<string> {
  const creation = scene.page.waitForResponse(
    (reponse) => reponse.request().method() === 'POST' && new URL(reponse.url()).pathname === '/api/demandes');
  await attendreLaFile(scene, () => scene.cliquer(scene.page.getByRole('button', { name: 'Enregistrer la demande' })));
  const reponse = await creation;
  expect(reponse.status(), 'la demande est reçue').toBe(201);
  await messageAnnonce(scene, `Demande de ${USAGER.nom} reçue.`);
  return ((await reponse.json()) as { identifiant: string }).identifiant;
}

/** Le premier geste des diapositives 6 à 14 : recevoir la demande du jour, puis l'ouvrir depuis la file. */
const recevoir: Geste = async (scene) => {
  await ouvrirLaReception(scene);
  await chercherLUsagere(scene);
  await choisirLeServiceEtLaProvenance(scene);
  await choisirLaPrioriteEtLEquipe(scene);
  await scene.taper(scene.page.getByLabel('Objet de la demande'), scene.suffixe(scene.donnee('objet')));
  await ouvrirDepuisLaFile(scene, await enregistrerLaDemande(scene));
};

const depuisLaFile = depuis('/demandes');

// ————— Hors champ : compteurs et demandes préparées —————

const COMPTEURS = { Nouvelles: 'NOUVELLES', Urgentes: 'URGENTES', Incomplètes: 'INCOMPLETES' } as const;
type Compteurs = Readonly<Record<string, number>>;
let compteursAvant: Compteurs | null = null;
/** La demande urgente et incomplète de la diapositive 4, que la diapositive 5 retrouve dans la file. */
let demandeUrgente = '';

const lireLesCompteurs = (page: Page): Promise<Compteurs> => lire<Compteurs>(page, '/api/demandes/compteurs');

async function recevoirParLApi(scene: Scene, donnees: { priorite: string; objet: string; elementsManquants?: string; recueA?: string }): Promise<string> {
  return enCoulisses('intervenante', async ({ lire: lireEnCoulisses, ecrire, valeur }) => {
    const equipes = await lireEnCoulisses<readonly { identifiant: string; libelle: string }[]>('/api/organisation/equipes');
    const recue = await ecrire<{ identifiant: string }>('/api/demandes', {
      usager: USAGER.identifiant, programme: null, territoire: null, echeance: null,
      service: await valeur('service-offert', DEMANDE['service']!),
      provenance: await valeur('provenance-de-demande', DEMANDE['provenance']!),
      priorite: await valeur('priorite-de-demande', donnees.priorite),
      equipe: equipes.find((equipe) => equipe.libelle === DEMANDE['equipe'])?.identifiant,
      objet: scene.suffixe(donnees.objet), elementsManquants: donnees.elementsManquants ?? null, recueA: donnees.recueA ?? null,
    });
    return recue.identifiant;
  });
}

let demandeDHier = '';

// ————— Orientation —————

async function orienterVers(scene: Scene, destinataire: string, motif: string): Promise<void> {
  await scene.cliquer(bouton(scene.page, 'Orienter'));
  await scene.choisir(scene.page.getByLabel('Équipe destinataire, ou partenaire du réseau'), destinataire);
  await scene.taper(motifDuGeste(scene.page), motif);
  await confirmer(scene);
  await scene.montrer(orientations(scene.page).getByText(`Proposée — vers ${destinataire}`).first());
}

const reponse = (scene: Scene, geste: 'Accepter' | 'Refuser' | 'Retirer', destinataire: string): Locator =>
  orientations(scene.page).getByRole('button', { name: `${geste} l’orientation vers ${destinataire}` });

const confirmerLaReponse = (scene: Scene): Promise<void> =>
  scene.cliquer(orientations(scene.page).getByRole('button', { name: 'Confirmer la réponse' }));

async function repondreAvecMotif(scene: Scene, motif: string): Promise<void> {
  await scene.taper(orientations(scene.page).getByLabel('Motif', { exact: true }), motif);
  await confirmerLaReponse(scene);
  await scene.montrer(orientations(scene.page).getByText(new RegExp(motifDuNom(motif))).first());
}

const AUTRE_EQUIPE = DEMANDE['autreEquipe']!;
let partenaire = '';

export const DEMANDES: MisesEnScene = {
  'DEMO-INT-04': {
    depart: depuis('/agenda'),
    avant: async ({ page }) => { compteursAvant = await lireLesCompteurs(page); },
    gestes: {
      ouvrir: ouvrirLaReception,
      usager: chercherLUsagere,
      service: choisirLeServiceEtLaProvenance,
      priorite: choisirLaPrioriteEtLEquipe,
      objet: async (scene) => {
        await scene.taper(scene.page.getByLabel('Objet de la demande'), scene.suffixe(scene.donnee('objet')));
        await scene.taper(scene.page.getByLabel('Éléments manquants (facultatif)'), scene.donnee('elementsManquants'));
        demandeUrgente = await enregistrerLaDemande(scene);
      },
      fiche: async (scene) => {
        await ouvrirDepuisLaFile(scene, demandeUrgente);
        await scene.montrer(situation(scene.page));
        for (const valeur of [DEMANDE['provenance']!, scene.donnee('elementsManquants')]) {
          await scene.montrer(fiche(scene.page).getByRole('definition').filter({ hasText: valeur }));
        }
      },
    },
  },
  'DEMO-INT-05': {
    depart: async (scene) => depuis(`/demandes/${demandeUrgente}`)(scene),
    avant: async (scene) => {
      if (demandeUrgente && compteursAvant) return;
      compteursAvant = await lireLesCompteurs(scene.page);
      demandeUrgente = await recevoirParLApi(scene, {
        priorite: scene.donnee('priorite'), objet: scene.donnee('objet'), elementsManquants: scene.donnee('elementsManquants'),
      });
    },
    gestes: {
      ouvrir: async (scene) => {
        await scene.cliquer(scene.page.getByRole('navigation', { name: /Ariane/ }).getByRole('link').last());
        await expect(scene.titre('Demandes de services')).toBeVisible();
        for (const [nom, code] of Object.entries(COMPTEURS)) {
          await expect(categorie(scene.page, nom)).toHaveText(new RegExp(`\\(${(compteursAvant?.[code] ?? 0) + 1}\\)`));
          await scene.montrer(categorie(scene.page, nom), 600);
        }
      },
      urgentes: async (scene) => {
        await choisirLaCategorie(scene, 'Urgentes');
        await scene.montrer(await trouverDansLaFile(scene, demandeUrgente));
      },
      incompletes: async (scene) => {
        await choisirLaCategorie(scene, 'Incomplètes');
        await scene.montrer(await trouverDansLaFile(scene, demandeUrgente));
      },
      autres: async (scene) => {
        for (const nom of ['Assignées', 'En attente', 'Échues']) {
          await choisirLaCategorie(scene, nom);
          await scene.tenir();
        }
      },
    },
  },
  'DEMO-INT-06': {
    depart: depuisLaFile,
    gestes: {
      recevoir,
      sansMotif: async (scene) => {
        await scene.cliquer(bouton(scene.page, 'Changer la priorité'));
        await scene.choisir(scene.page.getByLabel('Nouvelle priorité'), scene.donnee('nouvellePriorite'));
        await confirmer(scene);
        await messageAnnonce(scene, new RegExp(scene.donnee('refus')));
      },
      motif: async (scene) => {
        await confirmerAvecLeMotif(scene, scene.donnee('motif'));
        await expect(fiche(scene.page)).toContainText(scene.donnee('nouvellePriorite'));
      },
      assigner: async (scene) => {
        await assignerA(scene, scene.donnee('porteur'));
        await confirmer(scene);
        await scene.montrer(situation(scene.page).getByText(`Assignée à ${scene.donnee('porteur')}`));
      },
      reassigner: async (scene) => {
        await assignerA(scene, scene.donnee('collegue'));
        await confirmer(scene);
        await messageAnnonce(scene, scene.donnee('refusReassignation'));
      },
      motifReassignation: async (scene) => {
        await confirmerAvecLeMotif(scene, scene.donnee('motifReassignation'));
        await scene.montrer(situation(scene.page).getByText(`Assignée à ${scene.donnee('collegue')}`));
      },
    },
  },
  'DEMO-INT-07': {
    depart: depuisLaFile,
    gestes: {
      recevoir,
      prendre: async (scene) => {
        await prendreEnCharge(scene);
        await scene.montrer(ligneDeLHistorique(scene.page, 'Prendre en charge'));
      },
      suspendre: async (scene) => {
        await autreGeste(scene, 'Suspendre');
        await confirmerAvecUnMotifExige(scene, scene.donnee('refus'), scene.donnee('motif'));
        await expect(situation(scene.page)).toContainText('Suspendue');
        await scene.montrer(situation(scene.page));
      },
      reprendre: async (scene) => {
        await autreGeste(scene, 'Reprendre');
        await confirmer(scene);
        await scene.montrer(ligneDeLHistorique(scene.page, 'Reprendre'));
      },
    },
  },
  'DEMO-INT-08': {
    depart: depuisLaFile,
    gestes: {
      recevoir,
      fermer: async (scene) => {
        await prendreEnCharge(scene);
        await autreGeste(scene, /^Fermer/);
        await confirmerAvecUnMotifExige(scene, scene.donnee('refus'), scene.donnee('motif'));
        await expect(situation(scene.page)).toContainText('Fermée');
        await scene.montrer(situation(scene.page));
      },
      rouvrir: async (scene) => {
        await autreGeste(scene, 'Rouvrir');
        await confirmerAvecLeMotif(scene, scene.donnee('motifReouverture'));
      },
      historique: async (scene) => {
        await scene.cliquer(scene.page.getByRole('button', { name: /^Voir tout l.historique/ }));
        for (const motif of [scene.donnee('motif'), scene.donnee('motifReouverture')]) {
          await expect(ligneDeLHistorique(scene.page, motif)).toContainText(scene.donnee('auteur'));
          await scene.montrer(ligneDeLHistorique(scene.page, motif));
        }
      },
    },
  },
  'DEMO-INT-09': {
    depart: depuisLaFile,
    gestes: {
      recevoir,
      refuser: async (scene) => {
        await autreGeste(scene, 'Refuser');
        await confirmerAvecLeMotif(scene, scene.donnee('motif'));
        await expect(situation(scene.page)).toContainText('Refusée');
        await scene.montrer(situation(scene.page));
      },
      rouvrir: async (scene) => {
        await autreGeste(scene, 'Rouvrir');
        await confirmerAvecLeMotif(scene, scene.donnee('motifReouverture'));
      },
    },
  },
  'DEMO-INT-10': {
    depart: depuisLaFile,
    avant: async (scene) => {
      demandeDHier = await recevoirParLApi(scene, {
        priorite: scene.donnee('priorite'), objet: scene.donnee('objet'), recueA: instantDe(dansJours(-1), '09:00'),
      });
    },
    gestes: {
      recevoir: async (scene) => {
        await ouvrirLaFile(scene);
        await ouvrirDepuisLaFile(scene, demandeDHier);
        await scene.montrer(scene.page.getByRole('row', { name: /^Réception/ }));
      },
      assigner: async (scene) => {
        await assignerA(scene, scene.donnee('porteur'));
        await confirmer(scene);
        await expect(situation(scene.page)).toContainText(`Assignée à ${scene.donnee('porteur')}`);
        await prendreEnCharge(scene);
        await scene.montrer(situation(scene.page));
      },
      declarer: async (scene) => {
        await autreGeste(scene, 'Première intervention');
        const maintenant = new Date(Date.now() - new Date().getTimezoneOffset() * 60_000).toISOString().slice(0, 16);
        await scene.fixer(scene.page.getByLabel('Date et heure de la première intervention'), maintenant);
        await confirmer(scene);
        await messageAnnonce(scene, scene.donnee('message'));
      },
      jalons: async (scene) => {
        const jalons = scene.page.getByRole('table', { name: 'Jalons et délais' });
        for (const jalon of ['Réception', 'Première assignation', 'Première intervention', 'Prise en charge']) {
          const ligne = jalons.getByRole('row', { name: new RegExp(`^${jalon}`) });
          await expect(ligne).not.toContainText('Aucune');
          await expect(ligne.getByRole('cell').last()).toHaveText(/\d+\s*(min|h|j)/);
          await scene.montrer(ligne, 700);
        }
      },
    },
  },
  'DEMO-INT-11': {
    depart: depuisLaFile,
    gestes: {
      recevoir,
      orienter: (scene) => orienterVers(scene, AUTRE_EQUIPE, scene.donnee('motif')),
      commentaire: async (scene) => {
        await scene.taper(orientations(scene.page).getByLabel('Commentaire', { exact: true }), scene.donnee('commentaire'));
        await scene.cliquer(orientations(scene.page).getByRole('button', { name: 'Commenter' }));
        await scene.montrer(scene.page.getByRole('list', { name: /^Commentaires sur l.orientation/ }).getByText(scene.donnee('commentaire')));
      },
      accepter: async (scene) => {
        await scene.cliquer(reponse(scene, 'Accepter', AUTRE_EQUIPE));
        await confirmerLaReponse(scene);
        await scene.montrer(orientations(scene.page).getByText(`Acceptée — vers ${AUTRE_EQUIPE}`));
        await scene.montrer(fiche(scene.page).getByRole('definition').filter({ hasText: AUTRE_EQUIPE }));
      },
    },
  },
  'DEMO-INT-12': {
    depart: depuisLaFile,
    gestes: {
      recevoir,
      retirer: async (scene) => {
        await orienterVers(scene, AUTRE_EQUIPE, scene.donnee('motif'));
        await scene.cliquer(reponse(scene, 'Retirer', AUTRE_EQUIPE));
        await confirmerLaReponse(scene);
        await messageAnnonce(scene, new RegExp(scene.donnee('refus')));
        await repondreAvecMotif(scene, scene.donnee('motifRetrait'));
        await expect(orientations(scene.page)).toContainText('Retirée');
      },
      refuser: async (scene) => {
        await orienterVers(scene, AUTRE_EQUIPE, scene.donnee('motif'));
        await scene.cliquer(reponse(scene, 'Refuser', AUTRE_EQUIPE));
        await repondreAvecMotif(scene, scene.donnee('motifRefus'));
        await scene.montrer(orientations(scene.page).getByText(`Refusée — vers ${AUTRE_EQUIPE}`));
      },
    },
  },
  'DEMO-INT-13': {
    depart: depuisLaFile,
    gestes: {
      recevoir,
      inscrire: async (scene) => {
        await scene.cliquer(bouton(scene.page, "Inscrire en liste d'attente"));
        await messageAnnonce(scene, scene.donnee('message'));
      },
      encore: async (scene) => {
        await scene.cliquer(bouton(scene.page, "Inscrire en liste d'attente"));
        await messageAnnonce(scene, new RegExp(scene.donnee('refus')));
      },
    },
  },
  'DEMO-INT-14': {
    depart: depuisLaFile,
    avant: async (scene) => { partenaire = await assurerLePartenaire(scene); },
    gestes: {
      recevoir,
      orienter: (scene) => orienterVers(scene, partenaire, scene.donnee('motif')),
      proposee: async (scene) => {
        await expect(reponse(scene, 'Accepter', partenaire)).toHaveCount(0);
        await scene.montrer(orientations(scene.page).getByText(`Proposée — vers ${partenaire}`), 2000);
      },
    },
  },
};
