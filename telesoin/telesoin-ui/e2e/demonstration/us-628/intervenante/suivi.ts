import { Locator, Page, expect } from '@playwright/test';

import { trouverDePageEnPage } from '../aides/pagination-filmee';
import { enCoulisses } from '../moteur/coulisses';
import { Scene, motif } from '../moteur/scene';
import type { MisesEnScene } from '../moteur/tournage';
import { JEUDI, MERCREDI, iso, jourDuFilm, jourLong } from '../pilotage/dates';
import { dansJours, depuis, laisserPartirLesMessages, messageAnnonce } from './communs';
import { Visite, annulerLesVisites, assurerUnAvisALire, assurerUneNotification, assurerUneVisite, visitesDuJour } from './visites';

/** Diapositives 33 à 36 bis : les tâches, l'horaire, l'agenda, et ce que le plan des routes change à la journée. */

const MA_JOURNEE = 'Ma journée';
const AGENDA_ET_TOURNEES = 'Agenda et tournées';

// ————— Les tâches —————

const ouverture = (page: Page): Locator => page.getByRole('region', { name: "Ouverture d'une tâche" });
const file = (page: Page): Locator => page.getByRole('region', { name: 'File des tâches' });
const tache = (scene: Scene, cle: string): Locator =>
  scene.page.getByRole('row').filter({ hasText: scene.suffixe(scene.donnee(cle)) }).first();
const action = (ligne: Locator, nom: string): Locator => ligne.getByRole('button', { name: new RegExp(`^${nom}`) });

async function saisirUneTache(scene: Scene, cle: string): Promise<void> {
  const formulaire = ouverture(scene.page);
  await scene.cliquer(scene.page.getByRole('button', { name: 'Ouvrir une tâche', exact: true }));
  await scene.taper(formulaire.getByRole('combobox', { name: /^Usager/ }), scene.donnee('usager'));
  await scene.cliquer(formulaire.getByRole('option').filter({ hasText: scene.donnee('nomUsager') }));
  await scene.taper(formulaire.getByLabel("Ce qu'il y a à faire"), scene.suffixe(scene.donnee(cle)));
}

async function dater(scene: Scene): Promise<void> {
  await scene.fixer(ouverture(scene.page).getByLabel('Échéance'), dansJours(1));
  await scene.cliquer(ouverture(scene.page).getByRole('button', { name: 'Ouvrir la tâche' }));
  await messageAnnonce(scene, 'Tâche ouverte.');
}

/** Un filtre d'état de la file, puis la tâche, où qu'elle soit dans ses pages. */
async function filtrerSur(scene: Scene, etat: string, ligne: Locator): Promise<void> {
  await laisserPartirLesMessages(scene);
  const filtre = scene.page.getByRole('group', { name: 'Filtrer par état' }).getByRole('button', { name: etat, exact: true });
  await scene.cliquer(filtre);
  await expect(filtre).toHaveAttribute('aria-pressed', 'true');
  await trouverDePageEnPage(scene, file(scene.page), ligne);
  await scene.montrer(ligne);
}

// ————— Les absences —————

const ABSENCES = '/api/horaires';
const jourDAbsence = (): string => iso(jourDuFilm(MERCREDI, 1));
const absence = (scene: Scene): Locator => scene.page.getByRole('list', { name: 'Mes absences' }).getByRole('listitem')
  .filter({ hasText: scene.suffixe(scene.donnee('precision')) });

/** Hors champ : une absence laissée par un essai interrompu ferait refuser la première au lieu de la seconde. */
async function annulerLesAbsences(): Promise<void> {
  await enCoulisses('intervenante', async ({ lire, ecrire }) => {
    const { absences } = await lire<{ absences: readonly { identifiant: string; debut: string; annulee: boolean }[] }>(`${ABSENCES}/mon-horaire`);
    for (const une of absences.filter(({ annulee, debut }) => !annulee && debut.startsWith(jourDAbsence()))) {
      await ecrire(`${ABSENCES}/absences/${une.identifiant}/annulation`, { motif: 'Nettoyage de la démonstration' });
    }
  });
}

async function declarer(scene: Scene, type: string): Promise<void> {
  const { page } = scene;
  await scene.cliquer(page.getByRole('button', { name: 'Déclarer une absence' }));
  await scene.choisir(page.getByLabel("Type d'absence"), type);
  await scene.fixer(page.getByLabel('Du', { exact: true }), jourDAbsence());
  await scene.fixer(page.getByLabel('Au', { exact: true }), jourDAbsence());
  await scene.taper(page.getByLabel('Précision (facultative)'), scene.suffixe(scene.donnee('precision')));
  await scene.cliquer(page.getByRole('button', { name: "Déclarer l'absence" }));
}

// ————— L'agenda —————

const JOUR_DE_LA_VISITE = jourDuFilm(JEUDI);
const grille = (page: Page): Locator => page.getByRole('group', { name: 'Agenda, une colonne par jour' });
const panneau = (page: Page): Locator => page.locator('ts-occurrence-choisie');
const visiteDuJeudi = (scene: Scene): Locator => scene.page
  .getByRole('list', { name: `Interventions, ${jourLong(JOUR_DE_LA_VISITE)}` })
  .getByRole('button', { name: new RegExp(`^${scene.donnee('de')} à `) }).filter({ hasText: scene.donnee('nomUsager') }).filter({ hasNotText: 'Annulée' });

/** La visite que la diapositive a dû créer faute du pilote; celle du pilote, elle, n'est jamais annulée. */
let creee: Visite | null = null;

async function assurerLaVisiteDuJeudi(scene: Scene): Promise<void> {
  const jour = iso(JOUR_DE_LA_VISITE);
  creee = null;
  const deja = (await visitesDuJour(jour)).some(({ debut, usager }) => debut === scene.donnee('de') && usager?.nom === scene.donnee('nomUsager'));
  if (deja) return;
  creee = await assurerUneVisite({ jour, de: scene.donnee('de'), a: scene.donnee('a'), lieu: scene.donnee('lieu') });
}

async function avancerJusquALaVisite(scene: Scene): Promise<void> {
  const periode = scene.page.getByText(/Du \d{4}-\d{2}-\d{2} au \d{4}-\d{2}-\d{2}/i).first();
  for (let semaine = 0; semaine < 6 && !(await visiteDuJeudi(scene).first().isVisible()); semaine += 1) {
    const avant = await periode.innerText();
    const lue = scene.page.waitForResponse((reponse) => reponse.url().includes('/api/planification/agenda'));
    await scene.cliquer(scene.page.getByRole('button', { name: 'Suivant', exact: true }));
    await lue;
    await expect(periode).not.toHaveText(avant);
    // La visite se dessine juste après la période : sans ce répit, une semaine de trop serait tournée.
    await visiteDuJeudi(scene).first().waitFor({ state: 'visible', timeout: 700 }).catch(() => undefined);
  }
}

async function choisirLaVue(scene: Scene, vue: string): Promise<void> {
  await scene.cliquer(scene.page.getByRole('button', { name: vue, exact: true }));
}

// ————— La cloche —————

const cloche = (page: Page): Locator => page.locator('#bouton-notifications');
const notifications = (page: Page): Locator => page.getByRole('region', { name: 'Notifications', exact: true });
const avisDeTournee = (scene: Scene): Locator => notifications(scene.page).getByRole('listitem').filter({ hasText: scene.donnee('sujet') });

async function nombreDeNouvelles(page: Page): Promise<number> {
  return Number(/(\d+) nouvelle/.exec((await cloche(page).getAttribute('aria-label')) ?? await cloche(page).innerText())?.[1] ?? 0);
}

export const SUIVI: MisesEnScene = {
  'DEMO-INT-33': {
    depart: depuis('/accueil'),
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller(MA_JOURNEE, 'Tâches', 'Tâches de suivi');
        await scene.montrer(scene.page.getByText(/^Ouvertes/).first(), 700);
        await scene.montrer(scene.page.getByText(/^En retard/).first(), 700);
        await scene.montrer(scene.page.getByText(/^Achevées/).first(), 700);
      },
      nouvelle: (scene) => saisirUneTache(scene, 'texte'),
      sansEcheance: async (scene) => {
        await scene.cliquer(ouverture(scene.page).getByRole('button', { name: 'Ouvrir la tâche' }));
        await scene.montrer(ouverture(scene.page).getByRole('alert').filter({ hasText: /échéance/ }));
      },
      echeance: async (scene) => {
        await dater(scene);
        await filtrerSur(scene, 'À faire', tache(scene, 'texte'));
      },
      demarrer: async (scene) => {
        await scene.cliquer(action(tache(scene, 'texte'), 'Démarrer'));
        await messageAnnonce(scene, /Démarrer : fait/);
        await filtrerSur(scene, 'En cours', tache(scene, 'texte'));
        await expect(tache(scene, 'texte')).toContainText('En cours');
      },
      reassigner: async (scene) => {
        const boite = scene.page.getByRole('dialog', { name: 'Réassigner la tâche' });
        await scene.cliquer(action(tache(scene, 'texte'), 'Réassigner'));
        await scene.taper(boite.getByRole('combobox', { name: /Confier à/ }), scene.donnee('collegue'));
        await scene.cliquer(boite.getByRole('option').filter({ hasText: scene.donnee('nomCollegue') }));
        await scene.taper(boite.getByRole('textbox', { name: /^Motif/ }), scene.donnee('motifReassignation'));
        await scene.cliquer(boite.getByRole('button', { name: 'Réassigner', exact: true }));
        await messageAnnonce(scene, 'Tâche réassignée.');
        await scene.montrer(tache(scene, 'texte').getByText(scene.donnee('porteur'), { exact: true }));
      },
      terminer: async (scene) => {
        await scene.cliquer(action(tache(scene, 'texte'), 'Terminer'));
        await scene.taper(scene.page.getByRole('textbox', { name: 'Constat (obligatoire)' }), scene.donnee('constat'));
        await scene.cliquer(scene.page.getByRole('button', { name: 'Terminer et consigner' }));
        await messageAnnonce(scene, /réalisation consignée/);
        await filtrerSur(scene, 'Faites', tache(scene, 'texte'));
      },
      historique: async (scene) => {
        const boite = scene.page.getByRole('dialog', { name: 'Historique de la tâche' });
        await scene.cliquer(action(tache(scene, 'texte'), 'Historique'));
        await scene.montrer(boite.getByText('Ouverture').first(), 700);
        await scene.montrer(boite.getByText(scene.donnee('motifReassignation')).first(), 1000);
        await scene.montrer(boite.getByText(scene.donnee('constat')).first());
        await scene.cliquer(boite.getByRole('button', { name: /Fermer/ }));
        await expect(boite).toBeHidden();
      },
      annuler: async (scene) => {
        await saisirUneTache(scene, 'secondeTache');
        await dater(scene);
        await filtrerSur(scene, 'À faire', tache(scene, 'secondeTache'));
        await scene.cliquer(action(tache(scene, 'secondeTache'), 'Annuler'));
        const saisie = scene.page.getByRole('form', { name: /^Annuler/ });
        await scene.taper(saisie.getByLabel('Motif (obligatoire)'), scene.donnee('motifAnnulation'));
        await scene.cliquer(saisie.locator('button[type="submit"]'));
        await messageAnnonce(scene, /Annuler : fait/);
        await filtrerSur(scene, 'Annulées', tache(scene, 'secondeTache'));
        await scene.montrer(tache(scene, 'secondeTache').getByText(new RegExp(motif(scene.donnee('motifAnnulation')))));
      },
    },
  },

  'DEMO-INT-34': {
    avant: annulerLesAbsences,
    depart: depuis('/taches'),
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller(AGENDA_ET_TOURNEES, 'Mon horaire', 'Mon horaire');
        await scene.montrer(scene.page.getByRole('list', { name: 'Mes jours de la semaine' }));
      },
      declarer: async (scene) => {
        await declarer(scene, scene.donnee('type'));
        await messageAnnonce(scene, 'Absence déclarée.');
        await scene.montrer(absence(scene));
        await expect(absence(scene)).toContainText(jourDAbsence());
      },
      chevauchement: async (scene) => {
        await declarer(scene, scene.donnee('autreType'));
        await scene.montrer(scene.page.getByText(/couvre déjà une partie de cette période/).first(), 2000);
      },
      annuler: async (scene) => {
        await scene.cliquer(scene.page.getByRole('button', { name: 'Annuler', exact: true }));
        await laisserPartirLesMessages(scene);
        await scene.cliquer(absence(scene).getByRole('button', { name: /^Annuler l’absence/ }));
        await scene.taper(scene.page.getByLabel("Motif de l'annulation"), scene.donnee('motifAnnulation'));
        await scene.cliquer(scene.page.getByRole('button', { name: "Confirmer l'annulation" }));
        await expect(absence(scene)).toContainText('— Annulée');
        await scene.montrer(absence(scene));
      },
    },
    apres: annulerLesAbsences,
  },

  'DEMO-INT-35': {
    avant: assurerLaVisiteDuJeudi,
    depart: depuis('/mon-horaire'),
    gestes: {
      ouvrir: async (scene) => {
        await scene.aller(AGENDA_ET_TOURNEES, 'Agenda', 'Agenda');
        await scene.montrer(grille(scene.page));
        await expect(scene.page.getByRole('button', { name: 'Planifier une intervention' })).toHaveCount(0);
      },
      semaine: async (scene) => {
        await avancerJusquALaVisite(scene);
        await scene.montrer(visiteDuJeudi(scene));
      },
      jour: async (scene) => {
        await choisirLaVue(scene, 'Jour');
        await expect(grille(scene.page).getByRole('heading', { level: 3 })).toHaveCount(1);
        await scene.montrer(grille(scene.page));
        await choisirLaVue(scene, 'Semaine');
        await expect(grille(scene.page).getByRole('heading', { level: 3 })).toHaveCount(7);
        await scene.montrer(visiteDuJeudi(scene));
      },
      visite: async (scene) => {
        await scene.cliquer(visiteDuJeudi(scene));
        await scene.montrer(panneau(scene.page), 2000);
        await expect(panneau(scene.page)).toContainText(scene.donnee('intervenante'));
      },
    },
    apres: async () => {
      if (creee) await annulerLesVisites([creee]);
    },
  },

  'DEMO-INT-36': {
    avant: (scene) => assurerUnAvisALire(scene.donnee('precision')),
    depart: depuis('/agenda'),
    gestes: {
      avis: async (scene) => {
        const premier = scene.page.getByRole('list', { name: "Avis d'affectation" }).getByRole('listitem')
          .filter({ hasText: scene.donnee('precision') });
        if (!(await premier.first().isVisible())) {
          // L'agenda ouvert à la diapositive précédente date d'avant le plan : on y revient par le menu.
          await scene.aller(AGENDA_ET_TOURNEES, 'Mon horaire', 'Mon horaire');
          await scene.aller(AGENDA_ET_TOURNEES, 'Agenda', 'Agenda');
        }
        await scene.montrer(premier, 2000);
      },
      prendre: async (scene) => {
        const aLire = scene.page.getByRole('button', { name: /^J’en prends connaissance/ });
        const avant = await aLire.count();
        await scene.cliquer(aLire);
        await expect(aLire).toHaveCount(avant - 1);
        await scene.montrer(scene.page.getByText(/\d+ avis à lire/).first());
      },
    },
  },

  'DEMO-INT-36B': {
    avant: (scene) => assurerUneNotification(scene.donnee('precision')),
    depart: depuis('/agenda'),
    gestes: {
      cloche: async (scene) => {
        await expect(cloche(scene.page)).toHaveAccessibleName(/^Notifications, (1 nouvelle|\d+ nouvelles)$/);
        await scene.montrer(scene.page.locator('.cloche__pastille'), 1800);
      },
      ouvrir: async (scene) => {
        await scene.cliquer(cloche(scene.page));
        await expect(notifications(scene.page)).toBeVisible();
      },
      lire: (scene) => scene.montrer(avisDeTournee(scene), 2500),
      aller: async (scene) => {
        await scene.cliquer(avisDeTournee(scene).first().getByRole('link', { name: /^Ouvrir/ }));
        await expect(notifications(scene.page)).toBeHidden();
        await scene.montrer(scene.titre('Agenda'));
      },
      masquer: async (scene) => {
        const avant = await nombreDeNouvelles(scene.page);
        await scene.cliquer(cloche(scene.page));
        await expect(avisDeTournee(scene).first()).toBeVisible();
        const avis = await avisDeTournee(scene).count();
        await scene.cliquer(avisDeTournee(scene).first().getByRole('button', { name: /^Masquer/ }));
        await expect(avisDeTournee(scene)).toHaveCount(avis - 1);
        await expect.poll(() => nombreDeNouvelles(scene.page), 'la pastille diminue d’un').toBe(avant - 1);
        await scene.pointer(cloche(scene.page));
        await scene.tenir();
      },
      fermer: async (scene) => {
        await scene.page.keyboard.press('Escape');
        await expect(notifications(scene.page)).toBeHidden();
        await expect(cloche(scene.page)).toBeFocused();
        await scene.montrer(cloche(scene.page));
      },
    },
  },
};
