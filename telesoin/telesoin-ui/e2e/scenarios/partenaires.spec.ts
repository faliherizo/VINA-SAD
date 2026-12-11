import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import { DEMANDE_URGENTE } from '../librairie/demandes-simulees';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Lot I — critères 2.4 et 8.1 à 8.6 du Devis (ADR-0047) : le pilotage tient le répertoire (fiche, suspension,
 * entente), l'administration rattache un compte, l'intervenante oriente une demande vers un partenaire et suit
 * ses mandats (message, prise en charge, fin), le partenaire répond, échange et signale depuis son portail.
 *
 * <p>Chaque état (liste, fiche ouverte, formulaire ouvert, refus affiché, après le geste) est éprouvé : axe-core
 * sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement ni recouvrement, cibles d'au moins 44 px, aux
 * quatre largeurs.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

async function ouvrir(page: Page, compte: NomDeCompte, chemin: string): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(chemin);
}

/** Les messages de la coquille sont éprouvés par leurs propres scénarios : on les ferme avant de mesurer. */
async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
  await expect(fermer).toHaveCount(0);
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await fermerLesMessages(page);
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, 44);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

test.describe('Répertoire des partenaires (critères 8.1, 8.3)', () => {
  test('le pilotage lit, ouvre, suspend un partenaire et lui ajoute une entente', async ({ page }) => {
    await ouvrir(page, 'pilote', '/partenaires');
    const liste = page.getByRole('list', { name: 'Partenaires du répertoire' });
    await expect(liste).toContainText('EÉSAD de la Côte');
    await expect(liste).toContainText('Ne reçoit pas d’orientation');
    await verifierLEtat(page, 'Répertoire — liste');

    await page.getByRole('button', { name: 'Ouvrir la fiche de EÉSAD de la Côte' }).click();
    await expect(page.getByRole('group', { name: 'Fiche de EÉSAD de la Côte' })).toContainText('C-2027-01');
    await verifierLEtat(page, 'Répertoire — fiche ouverte');

    await page.getByRole('button', { name: 'Modifier ou suspendre' }).click();
    await page.getByLabel('Statut').selectOption('SUSPENDU');
    await page.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(page.getByRole('alert')).toContainText('Une suspension dit pourquoi');
    await verifierLEtat(page, 'Répertoire — refus de suspension');
    await page.getByLabel('Motif de la suspension').fill('Vérification annuelle');
    await page.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(page.getByRole('group', { name: 'Fiche de EÉSAD de la Côte' })).toContainText('Version 2');

    await page.getByRole('button', { name: 'Ajouter une entente' }).click();
    await page.getByLabel('Référence de l\'entente').fill('C-2028-01');
    await page.getByLabel('Premier jour').fill('2028-01-01');
    await page.getByRole('checkbox', { name: 'Soins infirmiers' }).check();
    await verifierLEtat(page, 'Répertoire — nouvelle entente');
    await page.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(page.getByRole('group', { name: 'Fiche de EÉSAD de la Côte' })).toContainText('C-2028-01');
  });

  test('le pilotage inscrit un partenaire; une fiche incomplète est refusée en clair', async ({ page }) => {
    await ouvrir(page, 'pilote', '/partenaires');
    await page.getByRole('button', { name: 'Inscrire un partenaire' }).click();
    await page.getByLabel('Nom', { exact: true }).fill('Résidence des Îles');
    await page.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(page.getByRole('alert')).toContainText('Une valeur de « Types de partenaires et de prestataires » est obligatoire.');
    await verifierLEtat(page, 'Répertoire — inscription refusée');

    await page.getByLabel('Type de partenaire').selectOption({ label: 'Résidence privée pour aînés (RPA)' });
    await page.getByLabel('Téléphone', { exact: true }).fill('418-555-0120');
    await page.getByRole('group', { name: 'Territoires desservis' }).getByRole('checkbox').first().check();
    await page.getByRole('checkbox', { name: 'Soins infirmiers' }).check();
    await page.getByLabel('Nom du responsable').fill('Anne Roy');
    await page.getByLabel('Téléphone du responsable').fill('418-555-0121');
    // US-620 (critère 8.1) : plusieurs responsables s'ajoutent et se retirent à l'écran.
    await page.getByRole('button', { name: 'Ajouter un responsable' }).click();
    const second = page.getByRole('group', { name: 'Responsable 2' });
    await expect(second.getByLabel('Nom du responsable')).toBeFocused();
    await second.getByLabel('Nom du responsable').fill('Marc Gagnon');
    await second.getByLabel('Fonction').fill('Coordonnateur');
    await second.getByLabel('Courriel du responsable').fill('marc@iles.example');
    await page.getByRole('button', { name: 'Ajouter un responsable' }).click();
    await verifierLEtat(page, 'Répertoire — trois responsables');
    await page.getByRole('button', { name: 'Retirer ce responsable (responsable 3)' }).click();
    await expect(page.getByRole('group', { name: 'Responsable 3' })).toHaveCount(0);
    await page.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(page.getByRole('list', { name: 'Partenaires du répertoire' })).toContainText('Résidence des Îles');
  });

  test('l’administration rattache un compte au portail, puis retire celui de Julie, motivé', async ({ page }) => {
    await ouvrir(page, 'administration', '/partenaires');
    await page.getByRole('button', { name: 'Ouvrir la fiche de EÉSAD de la Côte' }).click();
    await page.getByRole('button', { name: 'Rattacher un compte' }).click();
    await page.getByLabel('Identifiant du compte').fill('eesad.marc');
    await verifierLEtat(page, 'Répertoire — rattacher un compte');
    await page.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(page.getByRole('group', { name: 'Fiche de EÉSAD de la Côte' })).toContainText('eesad.marc');

    await page.getByRole('button', { name: 'Retirer le compte eesad.julie' }).click();
    await page.getByLabel('Motif du retrait').fill('Départ de l’employée');
    await page.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(page.getByRole('group', { name: 'Fiche de EÉSAD de la Côte' })).toContainText('Départ de l’employée');
  });
});

test.describe('Orientation et mandats (critères 2.4, 8.4, 8.5)', () => {
  test('l’intervenante oriente une demande vers un partenaire : lui seul en décide', async ({ page }) => {
    await ouvrir(page, 'intervenant', `/demandes/${DEMANDE_URGENTE}`);
    await page.getByRole('button', { name: 'Orienter' }).click();
    await page.getByLabel('Équipe destinataire').selectOption({ label: 'EÉSAD de la Côte' });
    await page.getByLabel('Motif').fill('Soins de plaie par l’EÉSAD');
    await verifierLEtat(page, 'Demande — orienter vers un partenaire');
    await page.getByRole('button', { name: 'Confirmer', exact: true }).click();
    await expect(page.getByText('Proposée — vers EÉSAD de la Côte')).toBeVisible();
    await expect(page.getByRole('button', { name: 'Accepter l’orientation vers EÉSAD de la Côte' })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Retirer l’orientation vers EÉSAD de la Côte' })).toBeVisible();
  });

  test('l’intervenante suit le mandat : écrit, prend un signalement en charge, met fin au mandat', async ({ page }) => {
    await ouvrir(page, 'intervenant', '/mandats-partenaires');
    const mandats = page.getByRole('list', { name: 'Mandats des partenaires' });
    await expect(mandats).toContainText('Usager absent au domicile');
    await verifierLEtat(page, 'Mandats — liste');

    await page.getByRole('button', { name: 'Prendre en charge : Usager absent au domicile' }).click();
    await page.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(page.getByRole('alert')).toContainText('quelle suite');
    await verifierLEtat(page, 'Mandats — prise en charge refusée');
    await page.getByLabel('Suite donnée').fill('Appel à la fille');
    await page.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(mandats).toContainText('pris en charge par inf.tremblay : Appel à la fille');

    await page.getByRole('button', { name: 'Écrire à EÉSAD de la Côte' }).click();
    await page.getByRole('textbox', { name: 'Message' }).fill('Pouvez-vous passer jeudi?');
    await page.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(mandats).toContainText('Pouvez-vous passer jeudi?');

    await page.getByRole('button', { name: 'Mettre fin au mandat de EÉSAD de la Côte' }).click();
    await page.getByLabel('Motif de la fin').fill('Service terminé');
    await verifierLEtat(page, 'Mandats — fin du mandat');
    await page.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(mandats).toContainText('Terminé le');
  });
});

test.describe('Portail du partenaire (critères 8.2, 8.4 à 8.6)', () => {
  test('le partenaire lit ses avis, commente, refuse en motivant, puis accepte', async ({ page }) => {
    await ouvrir(page, 'partenaire', '/portail-partenaire');
    await expect(page.getByRole('list', { name: 'Avis du portail' })).toContainText('Nouvelle demande à accepter');
    await expect(page.getByRole('list', { name: 'Demandes orientées' })).toContainText('Gagnon, Paul');
    await expect(page.getByRole('list', { name: 'Visites de vos mandats' })).toContainText('à confirmer');
    await verifierLEtat(page, 'Portail — accueil');

    await page.getByRole('button', { name: 'Commenter la demande de Gagnon, Paul' }).click();
    await page.getByLabel('Commentaire').fill('Nous commençons lundi.');
    await page.getByRole('button', { name: 'Envoyer' }).click();
    await expect(page.getByRole('list', { name: 'Commentaires sur la demande' })).toContainText('Nous commençons lundi.');

    await page.getByRole('button', { name: 'Refuser la demande de Gagnon, Paul' }).click();
    await page.getByRole('button', { name: 'Envoyer' }).click();
    await expect(page.getByRole('alert')).toContainText('exige un motif');
    await verifierLEtat(page, 'Portail — refus sans motif');
    await page.getByRole('button', { name: 'Annuler' }).click();

    await page.getByRole('button', { name: 'Accepter la demande de Gagnon, Paul' }).click();
    await expect(page.getByRole('list', { name: 'Mes mandats' })).toContainText('Gagnon, Paul');
  });

  test('le partenaire écrit et signale un écart sur son mandat', async ({ page }) => {
    await ouvrir(page, 'partenaire', '/portail-partenaire');
    await page.getByRole('button', { name: 'Signaler un écart ou un événement au sujet de Tremblay, Louise' }).click();
    await page.getByLabel('Nature', { exact: true }).selectOption({ label: 'Événement nécessitant un suivi' });
    await page.getByLabel('Description').fill('Chute sans blessure apparente');
    await verifierLEtat(page, 'Portail — signalement');
    await page.getByRole('button', { name: 'Envoyer' }).click();
    await expect(page.getByRole('list', { name: 'Mes mandats' })).toContainText('Chute sans blessure apparente');

    await page.getByRole('button', { name: 'Écrire à l’établissement au sujet de Tremblay, Louise' }).click();
    await page.getByRole('textbox', { name: 'Message' }).fill('Visite reportée à mardi.');
    await page.getByRole('button', { name: 'Envoyer' }).click();
    await expect(page.getByRole('list', { name: 'Mes mandats' })).toContainText('Visite reportée à mardi.');
  });

  test('le portail reste fermé à qui n’est pas partenaire : l’écran n’est pas offert', async ({ page }) => {
    await ouvrir(page, 'intervenant', '/portail-partenaire');
    await expect(page.getByRole('heading', { name: /^Ma journée/, level: 1 })).toBeVisible();
    await expect(page.getByRole('heading', { name: /Portail partenaire/ })).toHaveCount(0);
    await verifierLEtat(page, 'Portail — non offert');
  });

  test('l’équipe ouvre une pièce au partenaire, qui la télécharge; retirée, elle disparaît (8.2)', async ({ page }) => {
    await ouvrir(page, 'intervenant', '/mandats-partenaires');
    const ouvertes = page.getByRole('list', { name: 'Pièces ouvertes au partenaire' });
    await expect(ouvertes).toContainText('rien n\'est partagé par défaut');
    await page.getByLabel('Pièce du dossier à ouvrir').selectOption({ label: 'Ordonnance de pansements · Ordonnance' });
    await page.getByRole('button', { name: 'Ouvrir au partenaire' }).click();
    await expect(ouvertes).toContainText('Ordonnance de pansements — ouverte le 2026-11-24');
    await verifierLEtat(page, 'Mandats — pièce ouverte au partenaire');

    await seConnecter(page, 'partenaire');
    await page.goto('/portail-partenaire');
    const documents = page.getByRole('list', { name: 'Documents partagés par l\'établissement' });
    await expect(documents).toContainText('Ordonnance de pansements · Ordonnance');
    const telechargement = page.waitForEvent('download');
    await page.getByRole('button', { name: 'Télécharger Ordonnance de pansements' }).click();
    expect((await telechargement).suggestedFilename()).toBe('ordonnance.pdf');
    await verifierLEtat(page, 'Portail partenaire — documents partagés');

    await seConnecter(page, 'intervenant');
    await page.goto('/mandats-partenaires');
    await page.getByRole('button', { name: 'Retirer le partage de Ordonnance de pansements' }).click();
    await expect(ouvertes).toContainText('partage retiré');
    await seConnecter(page, 'partenaire');
    await page.goto('/portail-partenaire');
    await expect(documents).toContainText('Aucun document partagé avec vous.');
  });

  test('le partenaire déclare un service rendu hors plan; l’équipe le conteste, motivé (8.5)', async ({ page }) => {
    await ouvrir(page, 'partenaire', '/portail-partenaire');
    await page.getByLabel('Jour du service').first().fill('2026-11-25');
    await page.getByLabel('Durée (minutes)').first().fill('45');
    await page.getByLabel('Ce qui a été fait').first().fill('Aide au bain imprévue');
    await page.getByRole('button', { name: 'Déclarer le service' }).first().click();
    await expect(page.getByRole('region', { name: 'Messages' })).toContainText('pas à l’avance');
    await page.getByLabel('Jour du service').first().fill('2026-11-23');
    await page.getByRole('button', { name: 'Déclarer le service' }).first().click();
    await expect(page.getByText('2026-11-23 · 45 min — Aide au bain imprévue (en attente de l’établissement)')).toBeVisible();
    await verifierLEtat(page, 'Portail partenaire — service déclaré');

    await seConnecter(page, 'intervenant');
    await page.goto('/mandats-partenaires');
    await page.getByRole('button', { name: 'Contester le service du 2026-11-23' }).click();
    await page.getByLabel('Motif de la contestation').fill('Aucune visite ce jour au registre');
    await verifierLEtat(page, 'Mandats — contestation d’un service déclaré');
    await page.getByRole('button', { name: 'Contester', exact: true }).click();
    await expect(page.getByText('(contesté : Aucune visite ce jour au registre)')).toBeVisible();
  });

  test('le partenaire dépose une pièce en quarantaine; l’équipe la télécharge, la verse au dossier non analysée ou la refuse (8.4)',
    async ({ page }) => {
      await ouvrir(page, 'partenaire', '/portail-partenaire');
      const messages = page.getByRole('region', { name: 'Messages' });
      await page.getByLabel('Titre de la pièce').first().fill('Rapport de visite');
      await page.getByLabel('Fichier à déposer').first().setInputFiles({ name: 'rapport.pdf', mimeType: 'application/pdf',
        buffer: Buffer.from('MZ exécutable renommé') });
      await page.getByRole('button', { name: 'Déposer la pièce' }).first().click();
      await expect(messages).toContainText('PDF, JPEG et PNG');
      await verifierLEtat(page, 'Portail partenaire — dépôt refusé');

      await page.getByLabel('Fichier à déposer').first().setInputFiles({ name: '../rapport.pdf', mimeType: 'application/pdf',
        buffer: Buffer.from('%PDF-1.7 rapport de visite') });
      await page.getByRole('button', { name: 'Déposer la pièce' }).first().click();
      await expect(page.getByText('Rapport de visite — rapport.pdf', { exact: false }).first()).toContainText('(en quarantaine)');
      await expect(page.getByText('Antivirus : non analysé', { exact: false }).first()).toBeVisible();
      await fermerLesMessages(page);
      await page.getByLabel('Titre de la pièce').first().fill('Photo de la plaie');
      await page.getByLabel('Fichier à déposer').first().setInputFiles({ name: 'plaie.pdf', mimeType: 'application/pdf',
        buffer: Buffer.from('%PDF-1.7 photo') });
      await page.getByRole('button', { name: 'Déposer la pièce' }).first().click();
      await expect(page.getByText('Photo de la plaie — plaie.pdf', { exact: false }).first()).toBeVisible();
      await verifierLEtat(page, 'Portail partenaire — pièce déposée en quarantaine');

      await seConnecter(page, 'intervenant');
      await page.goto('/mandats-partenaires');
      const telechargement = page.waitForEvent('download');
      await page.getByRole('button', { name: 'Télécharger la pièce déposée Rapport de visite' }).click();
      expect((await telechargement).suggestedFilename()).toBe('rapport.pdf');
      await page.getByRole('button', { name: 'Accepter la pièce déposée Rapport de visite' }).click();
      await expect(page.getByText('n\'a pas été analysée par un antivirus', { exact: false })).toBeVisible();
      await verifierLEtat(page, 'Mandats — acceptation d’une pièce non analysée');
      await page.getByLabel('Catégorie au dossier').selectOption({ label: 'Document clinique' });
      await page.getByRole('button', { name: 'Verser au dossier', exact: true }).click();
      await expect(page.getByText('Rapport de visite — rapport.pdf', { exact: false }).first())
        .toContainText('(acceptée et versée au dossier)');
      await fermerLesMessages(page);

      await page.getByRole('button', { name: 'Refuser la pièce déposée Photo de la plaie' }).click();
      await page.getByLabel('Motif du refus').fill('Photo floue, à reprendre');
      await verifierLEtat(page, 'Mandats — refus d’une pièce déposée');
      await page.getByRole('button', { name: 'Refuser la pièce', exact: true }).click();
      await expect(page.getByText('(refusée : Photo floue, à reprendre)', { exact: false })).toBeVisible();

      await seConnecter(page, 'partenaire');
      await page.goto('/portail-partenaire');
      await expect(page.getByText('(refusée : Photo floue, à reprendre)', { exact: false })).toBeVisible();
      await expect(page.getByText('(acceptée et versée au dossier)', { exact: false }).first()).toBeVisible();
    });

  test('le partenaire déclare ses disponibilités; le pilotage les lit au répertoire (8.4)', async ({ page }) => {
    await ouvrir(page, 'partenaire', '/portail-partenaire');
    await expect(page.getByText('Disponibilité aujourd\'hui : 3 place(s)', { exact: false })).toBeVisible();
    await page.getByLabel('Du', { exact: true }).fill('2026-11-24');
    await page.getByLabel('Au', { exact: true }).fill('2026-11-30');
    await page.getByLabel('Places disponibles').fill('0');
    await page.getByLabel('Précision (facultative)').fill('Fermé pour formation');
    await page.getByRole('button', { name: 'Déclarer', exact: true }).click();
    await expect(page.getByRole('list', { name: 'Disponibilités déclarées' }))
      .toContainText('Du 2026-11-24 au 2026-11-30 : 0 place(s) — Fermé pour formation');
    await verifierLEtat(page, 'Portail partenaire — disponibilités');
  });
});
