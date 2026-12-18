import { expect } from '@playwright/test';

import { USAGER, dansJours, partage } from './intervenante/communs';
import { assurerLaFicheDeVisite } from './intervenante/fiche-de-visite';
import { Visite, assurerLaVisiteDAujourdhui, plusTard } from './intervenante/visites';
import { InfirmiereAuPoste, pontsDuServeurMedia } from './appel/infirmiere-au-poste';
import { enCoulisses } from './moteur/coulisses';
import { offrirLaSignatureDeLUsager } from './moteur/parametres';
import { assurerLesNoms } from './moteur/profils';
import { motif } from './moteur/scene';
import { lireLeScenario } from './moteur/scenario';
import { SceneAuTelephone, contient, exact, filmerLApplicationInstallee } from './moteur/tournage-appareil';

/** Acte 14 — l'application mobile installée sur un téléphone Android (`profil-application-installee.md`, US-654). */

const PROFIL = 'application-installee';
const VISITES = lireLeScenario(PROFIL).partage['visites'] as Readonly<Record<string, string>>;
const ENVOIS = /^État des envois/;
const HORS_LIGNE = /^État des envois : hors ligne/;

type Rang = 'premiere' | 'seconde';
const visites = new Map<Rang, Visite>();

async function assurerLesVisites(scene: SceneAuTelephone): Promise<void> {
  for (const rang of ['premiere', 'seconde'] as const) {
    // Une séquence confirme la visite, les suivantes la relisent : elle reste la même tout au long du tournage.
    if (visites.has(rang)) continue;
    visites.set(rang, await assurerLaVisiteDAujourdhui(scene, VISITES[`${rang}Heure`]!, VISITES[`${rang}Lieu`]!));
  }
}

const serviceRendu = (rang: Rang): Promise<string | null> => enCoulisses('intervenante', async ({ lire }) =>
  (await lire<{ serviceRendu: { versions: readonly { nature: string }[] } | null }>(
    `/api/services-rendus/occurrences/${visites.get(rang)!.identifiant}`)).serviceRendu?.versions.at(-1)?.nature ?? null);
const recueParLeServeur = (rang: Rang): Promise<void> =>
  expect.poll(() => serviceRendu(rang), { message: 'le serveur a reçu la confirmation', timeout: 90_000 }).toBe('REALISE');

/** Le bouton de la visite, non son seul texte : lui seul dit si elle est annulée, et une annulée peut porter la même heure. */
function ligne(rang: Rang): RegExp {
  const { debut } = visites.get(rang)!;
  return new RegExp(`^${motif(`${debut}–${plusTard(debut, 30)} · ${USAGER.nom}. `)}Ouvrir`);
}

// ————— L'appel vidéo (DEMO-APP-12) : l'infirmière à son poste, la personne au téléphone —————

const LOUISE = '11111111-1111-4111-8111-111111111111';
const NATURE_DE_L_APPEL = 'Suivi programmé';
interface AppelLu { readonly identifiant: string; readonly avecVideo: boolean; readonly etat: string; readonly participants: readonly unknown[] }
let infirmiere: InfirmiereAuPoste | null = null;
let appelFilme: string | null = null;

// ————— Hors champ : qui tient le téléphone, et à quel écran —————

let connecte: string | null = null;

/** L'application telle qu'au premier jour, prête à la connexion filmée. */
async function depuisLaConnexion(scene: SceneAuTelephone): Promise<void> {
  await assurerLesNoms();
  await scene.telephone.retablirLeReseau();
  await scene.telephone.remettreANeuf();
  await scene.telephone.attendre(/Votre identifiant/, 120_000);
  connecte = scene.compte;
}

const PREMIER_ONGLET: Readonly<Record<string, RegExp>> = { intervenante: /^Ma tournée/, usagere: /^Mes mesures/, proche: /^Mon compte/ };

/** L'application ouverte au nom du compte filmé; une diapositive tournée seule s'y connecte d'abord. */
async function dansLApplication(scene: SceneAuTelephone): Promise<void> {
  await scene.telephone.retablirLeReseau();
  if (connecte !== scene.compte) {
    await depuisLaConnexion(scene);
    await scene.seConnecter();
  }
  await scene.telephone.attendre(PREMIER_ONGLET[scene.compte]!, 90_000);
}

async function ouvrirLaVisite(scene: SceneAuTelephone, rang: Rang): Promise<void> {
  await scene.toucher(ligne(rang));
  await scene.telephone.attendre(contient(`Visite — ${USAGER.nom}`));
}

const depuisLaVisite = (rang: Rang) => async (scene: SceneAuTelephone): Promise<void> => {
  await depuisLaTournee(scene);
  await ouvrirLaVisite(scene, rang);
};

async function depuisLaTournee(scene: SceneAuTelephone): Promise<void> {
  await assurerLesVisites(scene);
  await dansLApplication(scene);
  await scene.telephone.relancer();
  await scene.telephone.attendre(PREMIER_ONGLET['intervenante']!, 90_000);
  await scene.ouvrirLOnglet('Ma tournée');
  await scene.telephone.attendre(/^Tournée à jour/, 60_000);
}

/** Le pilote clinique a écrit le premier : l'infirmière lui répond. */
const assurerLaDiscussion = (): Promise<void> => enCoulisses('pilote', async ({ lire, ecrire }) => {
  const { discussions } = await lire<{ discussions: readonly { nature: string; nom: string }[] }>('/api/echanges');
  if (discussions.some(({ nature, nom }) => nature !== 'EQUIPE' && nom.startsWith('Julie Tremblay'))) return;
  const { fil } = await ecrire<{ fil: string }>('/api/echanges/a-deux', { compte: 'inf.tremblay' });
  await ecrire(`/api/echanges/fils/${fil}/messages`, { texte: 'Comment va le pansement de Mme Boucher ?', priveA: null, repondA: null });
});

async function confirmerHorsLigne(scene: SceneAuTelephone): Promise<void> {
  await scene.toucher(exact('Réalisé'));
  await scene.toucher(exact('Mettre la confirmation en file'));
}

async function depuisUneSaisieEnAttente(scene: SceneAuTelephone): Promise<void> {
  await depuisLaTournee(scene);
  if (await serviceRendu('seconde')) throw new Error('La seconde visite est déjà confirmée : tourner sous un suffixe neuf.');
  await scene.telephone.couperLeReseau();
  await ouvrirLaVisite(scene, 'seconde');
  await confirmerHorsLigne(scene);
  await scene.telephone.attendre(/1 saisie/);
}

filmerLApplicationInstallee(PROFIL, "L'application mobile installée", {
  'DEMO-APP-01': {
    avant: async (scene) => {
      await assurerLaFicheDeVisite(lireLeScenario(PROFIL).partage['fiche'] as Parameters<typeof assurerLaFicheDeVisite>[0]);
      await assurerLesVisites(scene);
      await depuisLaConnexion(scene);
    },
    gestes: {
      connexion: async (scene) => {
        await scene.seConnecter();
        await scene.telephone.attendre(exact('Ma journée'), 90_000);
        await scene.tenir(2000);
      },
      tournee: async (scene) => {
        await scene.ouvrirLOnglet('Ma tournée');
        await scene.telephone.attendre(/^Tournée à jour/, 60_000);
        await scene.montrer(ligne('premiere'), 2000);
      },
      fiche: async (scene) => {
        await ouvrirLaVisite(scene, 'premiere');
        for (const rubrique of ['Consignes de sécurité', 'Adresse', "Plan d'intervention en vigueur"]) await scene.montrer(exact(rubrique), 1800);
      },
    },
  },

  'DEMO-APP-02': {
    avant: depuisLaVisite('premiere'),
    gestes: {
      note: async (scene) => {
        await scene.ecrireDans(/^Texte de la note/, scene.donnee('texte'), -1);
        await scene.montrer(contient(scene.donnee('texte')), 2000);
      },
      fermeture: async (scene) => {
        await scene.telephone.relancer();
        await scene.telephone.attendre(PREMIER_ONGLET['intervenante']!, 90_000);
      },
      reprise: async (scene) => {
        await scene.ouvrirLOnglet('Ma tournée');
        await scene.telephone.attendre(/^Tournée à jour/, 60_000);
        await ouvrirLaVisite(scene, 'premiere');
        await scene.montrer(contient(scene.donnee('texte')), 2500);
      },
    },
  },

  'DEMO-APP-03': {
    avant: async (scene) => {
      await offrirLaSignatureDeLUsager(true);
      await depuisLaVisite('premiere')(scene);
    },
    gestes: {
      preuve: async (scene) => {
        await scene.toucher(exact('Réalisé'));
        await scene.toucher(exact('Confirmer en ligne avec une preuve'));
        await scene.telephone.attendre(exact('Confirmer maintenant'));
      },
      signature: async (scene) => {
        await scene.toucher(/^Signature de l['’]usager/);
        await scene.montrer(/^Récapitulatif que l['’]usager confirme/, 2000);
        await scene.ecrireDans(/^Nom de qui signe/, scene.donnee('signataire'), -1);
        await scene.telephone.tracer(await scene.telephone.amener(/^Zone de signature(?! vide)/));
        await scene.montrer(/^Signature tracée/, 2000);
      },
      confirmer: async (scene) => {
        await scene.toucher(exact('Confirmer maintenant'));
        await scene.montrer(/^Service confirmé, avec sa preuve/, 2500, 'haut');
      },
    },
    apres: async () => {
      await recueParLeServeur('premiere');
      await offrirLaSignatureDeLUsager(false);
    },
  },

  'DEMO-APP-04': {
    avant: depuisLaTournee,
    gestes: {
      avion: async (scene) => {
        await scene.telephone.couperLeReseau();
        await scene.telephone.attendre(HORS_LIGNE, 60_000);
        await scene.tenir(2500);
      },
      fiche: async (scene) => {
        await ouvrirLaVisite(scene, 'seconde');
        await scene.montrer(exact('Adresse'), 2000);
      },
      confirmer: async (scene) => {
        await confirmerHorsLigne(scene);
        await scene.telephone.attendre(/1 saisie/);
        await scene.tenir(2500);
      },
    },
    apres: async () => {
      expect(await serviceRendu('seconde'), 'rien n’est parti').toBeNull();
    },
  },

  'DEMO-APP-05': {
    avant: async (scene) => {
      // Enchaînée à la précédente, la saisie attend déjà; seule, la diapositive la refait.
      if (connecte !== scene.compte || !(await scene.telephone.chercher(/1 saisie/))) await depuisUneSaisieEnAttente(scene);
    },
    gestes: {
      attente: async (scene) => {
        await scene.telephone.toucher(await scene.telephone.attendre(ENVOIS));
        await scene.telephone.attendre(/En attente sur l['’]appareil/);
        await scene.tenir(2500);
      },
      retour: async (scene) => {
        await scene.toucher(exact('Retour'), { sens: 'haut' });
        await scene.telephone.attendre(HORS_LIGNE);
        await scene.tenir(1500);
        await scene.telephone.retablirLeReseau();
        await recueParLeServeur('seconde');
      },
      envois: async (scene) => {
        await scene.telephone.toucher(await scene.telephone.attendre(ENVOIS));
        await scene.montrer(/^Rien n['’]attend sur l['’]appareil/, 2500);
      },
    },
  },

  'DEMO-APP-06': {
    avant: depuisLaTournee,
    gestes: {
      liste: async (scene) => {
        await scene.ouvrirLOnglet('Mes tâches');
        await scene.telephone.attendre(/^À jour à/);
        await scene.tenir(2000);
      },
      ajouter: async (scene) => {
        await scene.toucher(exact('Ajouter une tâche'));
        await scene.toucher(exact(USAGER.nom));
        await scene.ecrireDans(/^Ce qu['’]il faut faire/, scene.suffixe(scene.donnee('tache')), -1);
        await scene.ecrireDans(/^Échéance \(AAAA/, dansJours(1), -1);
        await scene.toucher(exact('Ajouter la tâche'));
        await scene.telephone.attendre(/^Tâche ajoutée/);
      },
      etat: async (scene) => {
        await scene.toucher(new RegExp(`^Changer l['’]état : ${motif(scene.suffixe(scene.donnee('tache')))}`));
        await scene.toucher(/Annuler$/);
        await scene.ecrireDans(/^Motif \(exigé\)/, scene.donnee('motif'), -1);
        await scene.toucher(/^Enregistrer l['’]état/);
        await scene.telephone.attendre(/^État enregistré/);
      },
    },
  },

  'DEMO-APP-07': {
    avant: async (scene) => {
      await assurerLaDiscussion();
      await dansLApplication(scene);
    },
    gestes: {
      discussion: async (scene) => {
        await scene.ouvrirLOnglet("Messages de l'équipe");
        await scene.toucher(/^Docteur Gagnon, pilote clinique/);
        await scene.tenir(2000);
      },
      repondre: async (scene) => {
        await scene.ecrireDans(/^Votre réponse/, scene.donnee('reponse'), -1);
        await scene.toucher(exact('Envoyer'));
        await scene.montrer(contient(scene.donnee('reponse')), 2500);
      },
    },
  },

  'DEMO-APP-08': {
    avant: depuisLaConnexion,
    gestes: {
      connexion: async (scene) => {
        await scene.seConnecter();
        await scene.telephone.attendre(exact('Prochaine visite'), 90_000);
        await scene.montrer(/^À faire aujourd['’]hui/, 2000);
      },
      mesure: async (scene) => {
        await scene.ouvrirLOnglet('Mes mesures');
        await scene.toucher(exact('Saisir ma mesure'));
        await scene.ecrireDans(/^Inscrivez votre saturation/, scene.donnee('mesure'), -1);
        await scene.toucher(exact('Envoyer'));
        await scene.montrer(/^Merci, votre mesure est transmise/, 2500, 'haut');
      },
    },
  },

  'DEMO-APP-09': {
    avant: dansLApplication,
    gestes: {
      message: async (scene) => {
        await scene.ouvrirLOnglet('Messages');
        await scene.ecrireDans(/^Nouveau message/, scene.donnee('message'), -1);
        await scene.toucher(exact('Envoyer'));
        await scene.montrer(contient(scene.donnee('message')), 2000, 'haut');
      },
      sante: async (scene) => {
        await scene.ouvrirLOnglet('Ma santé');
        // Défiler avant la réponse du serveur dépasserait ce qu'elle insère en tête de page.
        await scene.telephone.attendre(/Insuffisance cardiaque/, 30_000);
        await scene.montrer(/Insuffisance cardiaque/, 2500);
      },
    },
  },

  'DEMO-APP-10': {
    avant: dansLApplication,
    gestes: {
      acces: async (scene) => {
        await scene.ouvrirLOnglet('Mon compte');
        // Le compte se lit au serveur : défiler avant sa réponse dépasserait la liste des accès.
        await scene.tenir(3000);
        await scene.montrer(/^Qui a accès à mes données/, 1200);
        await scene.montrer(/^Proche aidant/, 2000);
      },
      consentements: async (scene) => {
        await scene.toucher(exact('Mes consentements'), { rang: -1 });
        await scene.montrer(/Communications/, 2500);
      },
    },
  },

  'DEMO-APP-12': {
    avant: async (scene) => {
      await scene.telephone.joindreLeServeurMedia(pontsDuServeurMedia());
      await dansLApplication(scene);
      await scene.ouvrirLOnglet('Accueil');
      infirmiere = await InfirmiereAuPoste.ouvrir();
    },
    gestes: {
      sonnerie: async (scene) => {
        appelFilme = await infirmiere!.appelerEnVideo(LOUISE, NATURE_DE_L_APPEL);
        await scene.telephone.attendre(/Votre équipe vous appelle en vidéo/, 30_000);
        await scene.montrer(/^Refuser l['’]appel/, 2500);
      },
      repondre: async (scene) => {
        await scene.toucher(exact('Répondre'));
        // Caméra et micro sont accordés à l'installation : l'explication qui les précède est épargnée (US-634).
        await scene.telephone.attendre(/^Appel en cours/, 45_000);
        await infirmiere!.attendreLaPersonne();
        await scene.tenir(5000);
      },
      raccrocher: async (scene) => {
        await scene.toucher(exact('Raccrocher'));
        await infirmiere!.attendreLaFin();
        await scene.telephone.attendre(exact('Prochaine visite'), 30_000);
        await scene.tenir(2000);
      },
    },
    apres: async () => {
      try {
        const appel = await enCoulisses('intervenante', ({ lire }) => lire<{ elements: readonly AppelLu[] }>(
          `/api/appels/usagers/${LOUISE}?page=0&taille=20`));
        const filme = appel.elements.find((un) => un.identifiant === appelFilme);
        expect(filme?.avecVideo, 'un appel vidéo').toBe(true);
        expect(filme?.etat, 'terminé par la personne').toBe('TERMINE');
        expect(filme?.participants.length, 'la personne est entrée dans la salle').toBeGreaterThan(0);
      } finally {
        await infirmiere?.fermer();
        infirmiere = null;
      }
    },
  },

  'DEMO-APP-11': {
    avant: depuisLaConnexion,
    gestes: {
      connexion: async (scene) => {
        await scene.seConnecter();
        await scene.telephone.attendre(/^Qui accompagnez-vous/, 90_000);
        await scene.tenir(2500);
      },
      espace: async (scene) => {
        await scene.toucher(/^Continuer avec/);
        await scene.telephone.attendre(exact('Prochaine visite'), 60_000);
        await scene.montrer(/^À faire aujourd['’]hui/, 2500);
      },
    },
  },
});
