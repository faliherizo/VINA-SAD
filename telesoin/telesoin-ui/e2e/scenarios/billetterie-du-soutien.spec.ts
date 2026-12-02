import { Page, Route, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * US-457 — Devis 14.1, 14.2 et 13.8 (ADR-0105) : l'établissement ouvre une demande de soutien, reçoit son numéro de
 * référence et la suit; le soutien de la plateforme la qualifie, la prend en charge, écrit une note interne et la
 * résout; le rapport d'exploitation montre les délais du mois.
 *
 * <p>L'API est simulée selon la forme de /api/soutien/demandes et /api/exploitation/billetterie, avec un état en
 * mémoire : chaque geste rend la demande telle que le serveur la rendrait. Chaque état — liste, saisie refusée,
 * suivi déplié, traitement, refus — est éprouvé par axe-core (SGQRI 008 3.0 / WCAG 2.2 AA), sans débordement ni
 * recouvrement, cibles de 24 px, aux quatre largeurs de référence.
 */

interface Fait {
  identifiant: string;
  nature: string;
  auteur: string;
  survenuA: string;
  texte: string;
  interne: boolean;
  priorite?: string;
}

interface Demande {
  identifiant: string;
  numero: string;
  etablissement?: string;
  demandeur: string;
  categorie: string;
  objet: string;
  description: string;
  graviteDeclaree: string;
  priorite?: string;
  etat: string;
  ouvertA: string;
  priseEnCharge: { limite?: string; atteinte?: string; respect: string; delaiReelMinutes?: number };
  resolution: { limite?: string; respect: string };
  incident?: { empreinte: string; alerte: string; debutA: string; retabliA?: string };
  faits: Fait[];
}

const MAINTENANT = '2026-11-24T15:00:00Z';

function demande(numero: number, modifications: Partial<Demande> = {}): Demande {
  return {
    identifiant: `00000000-0000-4000-8000-${String(numero).padStart(12, '0')}`,
    numero: `SOU-2026-${String(numero).padStart(6, '0')}`,
    etablissement: 'SQ-CN',
    demandeur: 'intervenant.e2e',
    categorie: 'ANOMALIE',
    objet: 'Agenda de l’équipe vide',
    description: 'L’agenda ne s’affiche plus depuis ce matin.',
    graviteDeclaree: 'P3',
    etat: 'OUVERT',
    ouvertA: MAINTENANT,
    priseEnCharge: { limite: '2026-11-24T17:00:00Z', respect: 'EN_COURS' },
    resolution: { respect: 'SANS_CIBLE' },
    faits: [{ identifiant: `f${numero}-0`, nature: 'OUVERTURE', auteur: 'intervenant.e2e', survenuA: MAINTENANT, texte: '', interne: false }],
    ...modifications,
  };
}

const RAPPORT = {
  mois: '2026-11',
  fuseau: 'America/Toronto',
  calendrier: '08:00 à 17:00, du lundi au vendredi, hors 16 jour(s) férié(s) paramétré(s)',
  demandes: 2,
  parPriorite: [
    { priorite: 'P1', nombre: 1 },
    { priorite: 'P2', nombre: 0 },
    { priorite: 'P3', nombre: 0 },
    { priorite: 'P4', nombre: 0 },
  ],
  nonQualifiees: 1,
  ouvertesParLaSupervision: 1,
  priseEnCharge: { respectes: 1, depasses: 0, enCours: 1, sansCible: 0, moyenMinutes: 20, plusLongMinutes: 20 },
  resolution: { respectes: 0, depasses: 1, enCours: 0, sansCible: 1, moyenMinutes: 220, plusLongMinutes: 220 },
  priseEnChargeGenerale: '2 h ouvrables',
  cibles: [
    { priorite: 'P1', definition: 'Solution inopérante', reponse: '30 min pendant les heures de soutien, 3 h en dehors', resolution: '3 h d’horloge' },
    { priorite: 'P2', definition: 'Fonction essentielle', reponse: '30 min pendant les heures de soutien, 3 h en dehors', resolution: '3 h d’horloge' },
    { priorite: 'P3', definition: 'Fonction non essentielle', reponse: '12 h ouvrables', resolution: '12 h ouvrables' },
    { priorite: 'P4', definition: 'Autre problème', reponse: '48 h ouvrables', resolution: '48 h ouvrables' },
  ],
  source: 'Billetterie du soutien de Télésoin (ADR-0105)',
};

/** La billetterie simulée : un état en mémoire, des gestes qui le font avancer. */
async function simulerLaBilletterie(page: Page, refus = false): Promise<Demande[]> {
  const demandes: Demande[] = [
    demande(1, { etat: 'RESOLU', priorite: 'P3', priseEnCharge: { limite: '2026-11-24T17:00:00Z', atteinte: MAINTENANT, respect: 'RESPECTEE', delaiReelMinutes: 15 } }),
    demande(2, {
      etablissement: undefined,
      demandeur: 'supervision',
      categorie: 'INCIDENT',
      objet: 'Alerte TelesoinInstanceInjoignable',
      description: 'Une instance de l’API ne répond plus au collecteur.',
      graviteDeclaree: 'P1',
      priorite: 'P1',
      priseEnCharge: { limite: '2026-11-24T15:30:00Z', respect: 'DEPASSEE' },
      incident: { empreinte: 'a1b2c3d4e5f60718', alerte: 'TelesoinInstanceInjoignable', debutA: '2026-11-24T14:50:00Z' },
    }),
  ];
  let suivant = 3;
  const trouver = (url: string) => demandes.find((existante) => url.includes(existante.identifiant));
  const ajouter = (cible: Demande, nature: string, auteur: string, corps: { texte?: string; interne?: boolean; priorite?: string }) => {
    cible.faits.push({
      identifiant: `f${cible.numero}-${cible.faits.length}`,
      nature,
      auteur,
      survenuA: MAINTENANT,
      texte: corps.texte ?? '',
      interne: corps.interne ?? false,
      ...(corps.priorite ? { priorite: corps.priorite } : {}),
    });
  };
  const publique = (cible: Demande): Demande => ({ ...cible, faits: cible.faits.filter((fait) => !fait.interne) });
  const refuser = (route: Route) =>
    route.fulfill({
      status: 422,
      contentType: 'application/problem+json',
      json: { title: 'Règle métier non respectée', status: 422, detail: 'La demande a changé : rechargez-la.' },
    });

  await page.route('**/api/soutien/demandes**', async (route) => {
    const requete = route.request();
    const url = requete.url();
    const cible = trouver(url);
    if (requete.method() === 'GET') {
      await route.fulfill({ json: cible ? publique(cible) : demandes.filter((d) => d.etablissement).map(publique) });
      return;
    }
    if (refus) {
      await refuser(route);
      return;
    }
    const corps = (requete.postDataJSON() ?? {}) as Partial<Demande> & { texte?: string };
    if (!cible) {
      const nouvelle = demande(suivant++, corps);
      demandes.unshift(nouvelle);
      await route.fulfill({ status: 201, json: publique(nouvelle) });
      return;
    }
    if (url.endsWith('/commentaires')) {
      ajouter(cible, 'COMMENTAIRE', 'intervenant.e2e', corps);
    } else if (url.endsWith('/reouverture')) {
      ajouter(cible, 'REOUVERTURE', 'intervenant.e2e', corps);
      cible.etat = 'PRIS_EN_CHARGE';
    } else {
      ajouter(cible, 'FERMETURE', 'intervenant.e2e', corps);
      cible.etat = 'FERME';
    }
    await route.fulfill({ json: publique(cible) });
  });

  await page.route('**/api/exploitation/billetterie**', async (route) => {
    const requete = route.request();
    const url = requete.url();
    if (url.includes('/rapport')) {
      await route.fulfill({ json: { ...RAPPORT, mois: new URL(url).searchParams.get('mois') ?? '2026-11' } });
      return;
    }
    const cible = trouver(url);
    if (requete.method() === 'GET') {
      await route.fulfill({ json: cible ?? demandes.filter((d) => d.etat !== 'FERME') });
      return;
    }
    if (refus || !cible) {
      await refuser(route);
      return;
    }
    const corps = (requete.postDataJSON() ?? {}) as { texte?: string; interne?: boolean; priorite?: string };
    const geste = url.split('/').pop();
    const effets: Record<string, () => void> = {
      qualification: () => {
        ajouter(cible, 'QUALIFICATION', 'soutien.e2e', corps);
        cible.priorite = corps.priorite;
      },
      'prise-en-charge': () => {
        ajouter(cible, 'PRISE_EN_CHARGE', 'soutien.e2e', {});
        cible.etat = 'PRIS_EN_CHARGE';
        cible.priseEnCharge = { ...cible.priseEnCharge, atteinte: MAINTENANT, respect: 'RESPECTEE', delaiReelMinutes: 5 };
      },
      commentaires: () => ajouter(cible, 'COMMENTAIRE', 'soutien.e2e', corps),
      resolution: () => {
        ajouter(cible, 'RESOLUTION', 'soutien.e2e', corps);
        cible.etat = 'RESOLU';
      },
      fermeture: () => {
        ajouter(cible, 'FERMETURE', 'soutien.e2e', {});
        cible.etat = 'FERME';
      },
    };
    effets[geste ?? '']?.();
    await route.fulfill({ json: cible });
  });
  return demandes;
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, 24);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

test.describe('Billetterie du soutien (critères 14.1, 14.2, 13.8)', () => {
  test('l’intervenante ouvre une demande, reçoit son numéro et la suit', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await simulerLaBilletterie(page);
    await page.goto('/tableau-bord');
    // Depuis la refonte (US-568), « À propos » est rangé au panneau du compte, ouvert depuis la barre supérieure.
    await page.getByRole('button', { name: /Votre compte/ }).click();
    await page.getByRole('region', { name: 'Votre compte' }).getByRole('link', { name: /Demandes de soutien/ }).click();
    await expect(page).toHaveURL(/\/demandes-de-soutien$/);
    await expect(page.getByRole('heading', { name: 'Demandes de soutien', level: 1 })).toBeVisible();
    const mesDemandes = page.getByRole('region', { name: 'Mes demandes' });
    await expect(mesDemandes.locator('.numero').filter({ hasText: 'SOU-2026-000001' })).toBeVisible();
    await verifierLEtat(page, 'Demandes de soutien — liste');

    await page.getByRole('button', { name: 'Envoyer la demande' }).click();
    await expect(page.getByRole('alert').filter({ hasText: 'Indiquez l’objet de la demande.' })).toBeVisible();
    await verifierLEtat(page, 'Demandes de soutien — saisie incomplète');

    await page.getByLabel('Catégorie').selectOption('UTILISATION');
    await page.getByLabel('Gravité perçue').selectOption('P4');
    await page.getByLabel('Objet').fill('Exporter le rapport mensuel');
    await page.getByLabel('Description du problème').fill('Je ne trouve pas le bouton d’export.');
    await page.getByRole('button', { name: 'Envoyer la demande' }).click();
    await expect(page.getByRole('status').filter({ hasText: 'Demande SOU-2026-000003 ouverte' })).toBeAttached();
    await expect(mesDemandes.locator('.numero').filter({ hasText: 'SOU-2026-000003' })).toBeVisible();

    const resolue = mesDemandes.getByRole('listitem').filter({ hasText: 'SOU-2026-000001' }).first();
    await resolue.getByRole('button', { name: /Suivre/ }).click();
    await expect(resolue.getByRole('button', { name: /Masquer le suivi/ })).toHaveAttribute('aria-expanded', 'true');
    await resolue.getByLabel('Commentaire').fill('Merci, tout fonctionne.');
    await resolue.getByRole('button', { name: 'Ajouter le commentaire' }).click();
    await expect(resolue.getByText('Merci, tout fonctionne.')).toBeVisible();
    await verifierLEtat(page, 'Demandes de soutien — suivi déplié');

    await resolue.getByRole('button', { name: /Fermer la demande/ }).click();
    await expect(resolue.getByText('Fermée', { exact: true })).toBeVisible();
    await verifierLEtat(page, 'Demandes de soutien — demande fermée');
  });

  test('le soutien qualifie, prend en charge, écrit une note interne et résout', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await simulerLaBilletterie(page);
    await page.goto('/exploitation');
    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });
    await navigation.getByRole('link', { name: 'Administration', exact: true }).click();
    await navigation.getByRole('link', { name: /Billetterie du soutien/ }).click();
    await expect(page).toHaveURL(/\/exploitation\/billetterie$/);
    await expect(page.getByRole('heading', { name: 'Billetterie du soutien', level: 1 })).toBeVisible();

    const file = page.getByRole('region', { name: 'File du soutien' });
    const supervision = file.getByRole('listitem').filter({ hasText: 'SOU-2026-000002' }).first();
    await expect(supervision).toContainText('Supervision de la plateforme');
    await expect(supervision).toContainText('échéance dépassée');
    await verifierLEtat(page, 'Billetterie du soutien — file');

    await supervision.getByRole('button', { name: /Traiter/ }).click();
    await expect(supervision).toContainText('Alerte TelesoinInstanceInjoignable');
    await supervision.getByLabel('Priorité (Contrat 10.19.01)').selectOption('P2');
    await supervision.getByRole('button', { name: 'Attribuer la priorité' }).click();
    await expect(supervision).toContainText('Priorité : P2');
    await supervision.getByRole('button', { name: 'Prendre en charge' }).click();
    await expect(supervision).toContainText('Prise en charge');
    await supervision.getByLabel('Commentaire').fill('Instance relancée, cause à chercher.');
    await supervision.getByLabel('Note interne, que le demandeur ne lit pas').check();
    await supervision.getByRole('button', { name: 'Ajouter le commentaire' }).click();
    await expect(supervision).toContainText('note interne');
    await verifierLEtat(page, 'Billetterie du soutien — traitement');

    await supervision.getByRole('button', { name: 'Résoudre' }).click();
    await expect(supervision.getByRole('alert')).toContainText('Décrivez la correction');
    await supervision.getByLabel('Correction ou contournement appliqué').fill('Instance remplacée.');
    await supervision.getByRole('button', { name: 'Résoudre' }).click();
    await expect(supervision).toContainText('Résolue');
    await verifierLEtat(page, 'Billetterie du soutien — demande résolue');
  });

  test('un refus du serveur est affiché; l’écran reste utilisable', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await simulerLaBilletterie(page, true);
    await page.goto('/exploitation/billetterie');
    const demandeOuverte = page.getByRole('listitem').filter({ hasText: 'SOU-2026-000002' }).first();
    await demandeOuverte.getByRole('button', { name: /Traiter/ }).click();
    await demandeOuverte.getByRole('button', { name: 'Prendre en charge' }).click();
    await expect(page.getByText('La demande a changé : rechargez-la.').first()).toBeVisible();
    await expect(demandeOuverte.getByRole('button', { name: 'Prendre en charge' })).toBeEnabled();
    await verifierLEtat(page, 'Billetterie du soutien — refus');
  });

  test('le rapport d’exploitation montre les délais du soutien du mois', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await simulerLaBilletterie(page);
    await page.route('**/api/exploitation/incidents?**', (route) =>
      route.fulfill({
        json: {
          mois: '2026-11', fuseau: 'America/Toronto', debut: '2026-11-01T04:00:00Z', fin: '2026-12-01T04:59:59.999Z',
          source: 'Registre des incidents de Télésoin', enCours: 0, ciblesDepassees: 0, incidents: [],
          parGravite: ['P1', 'P2', 'P3', 'P4', 'NON_QUALIFIEE'].map((gravite) => ({ gravite, nombre: 0 })),
        },
      }),
    );
    await page.goto('/exploitation/incidents');
    const delais = page.getByRole('region', { name: /Délais du soutien du mois/ });
    await expect(delais).toBeVisible();
    await expect(delais.getByRole('row', { name: /Prise en charge 1 0 1 0 20 min 20 min/ })).toBeVisible();
    await expect(delais.getByRole('row', { name: /P4 48 h ouvrables 48 h ouvrables/ })).toBeVisible();
    await expect(delais).toContainText('Toute demande : prise en charge en 2 h ouvrables.');
    await verifierLEtat(page, 'Incidents d’exploitation — délais du soutien');
  });
});
