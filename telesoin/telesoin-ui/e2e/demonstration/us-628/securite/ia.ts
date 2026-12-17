import { Locator, Page, expect } from '@playwright/test';

import SCENARIO from '../../donnees/profil-securite-et-ia.json' with { type: 'json' };
import { enCoulisses, temoinsDeSession } from '../moteur/coulisses';
import { Scene } from '../moteur/scene';
import type { MisesEnScene } from '../moteur/tournage';

/**
 * Diapositives 8 à 12 de l'acte 15 : l'assistant d'intelligence artificielle, de l'autorisation écrite de l'organisme
 * (Contrat 10.26, Devis 20.1) à son retrait, en passant par le choix du modèle (Devis 21.2, 21.4) et ses réponses à
 * l'usagère. Le modèle est réel : un petit modèle de langage ouvert, servi sur le réseau interne de la pile.
 */

const ETABLISSEMENT = 'SQ-CN';
const REGISTRE = `/api/exploitation/etablissements/${ETABLISSEMENT}/autorisations-ia`;
const MODULE = `/api/exploitation/etablissements/${ETABLISSEMENT}/modules/ia-assistance`;
const IA = 'Assistance par intelligence artificielle';
const ASSISTANT = 'Assistant du domicile';
const AUJOURDHUI = new Intl.DateTimeFormat('en-CA', { timeZone: 'America/Montreal' }).format(new Date());
/** Un modèle sur un poste chargé : la réponse peut prendre une minute. */
const REPONSE_DU_MODELE_MS = 150_000;

interface Autorisation { readonly identifiant: string; readonly reference: string; readonly etat: string }

const panneau = (page: Page): Locator => page.locator('ts-autorisations-ia');
const assistant = (page: Page): Locator => page.getByRole('region', { name: 'Aide automatisée' });

/** Hors champ : plus aucune autorisation en vigueur, le module d'IA inactif. */
async function sansAutorisation(): Promise<void> {
  await enCoulisses('exploitation', async ({ lire, ecrire }) => {
    const { autorisations } = await lire<{ autorisations: readonly Autorisation[] }>(REGISTRE);
    for (const une of autorisations.filter((a) => a.etat !== 'RETIREE')) {
      await ecrire(`${REGISTRE}/${une.identifiant}/decisions`, {
        nature: 'RETRAIT', reference: `${une.reference}-R`, dateDeLEcrit: AUJOURDHUI, effectifDu: null, texte: 'Remise en état du tournage',
      });
    }
    // Activé n'est pas actif : une autorisation retirée suspend le module sans fermer sa période d'activation.
    const modules = await lire<readonly { cle: string; actif: boolean; du?: string; au?: string }[]>(
      `/api/exploitation/etablissements/${ETABLISSEMENT}/modules`);
    const ia = modules.find((un) => un.cle === 'ia-assistance');
    if (ia?.actif || (ia?.du && !ia.au)) await ecrire(`${MODULE}/desactivation`, {});
  });
}

/** Hors champ, pour une reprise seule : une autorisation en vigueur, le module actif, le modèle retenu. */
async function avecLeModele(): Promise<void> {
  await enCoulisses('exploitation', async ({ lire, ecrire }) => {
    const { situation } = await lire<{ situation: string }>(REGISTRE);
    if (situation !== 'AUTORISEE') {
      const a = SCENARIO.diapositives.find((une) => une.id === 'DEMO-SEC-08')!.donnees['autorisation'] as unknown as Record<string, string>;
      await ecrire(REGISTRE, { ...a, reference: `${a['reference']}-${Date.now().toString(36)}`, dateDeLEcrit: AUJOURDHUI,
        valideDu: AUJOURDHUI, categories: ['RENSEIGNEMENTS_DE_SANTE'] });
    }
    const modules = await lire<readonly { cle: string; actif: boolean }[]>(`/api/exploitation/etablissements/${ETABLISSEMENT}/modules`);
    if (!modules.find((un) => un.cle === 'ia-assistance')?.actif) await ecrire(`${MODULE}/activation`, {});
  });
  await retenir('assistant-ouvert', 'Modèle hébergé avec Télésoin, au Québec');
}

const retenir = (moteur: string, motif: string): Promise<unknown> => enCoulisses('administration', ({ ecrire }) =>
  ecrire('/api/gouvernance-ia/systemes/assistant/moteur', { moteur, effectifDu: null, motif }));

async function ouvrirLesModules(scene: Scene): Promise<void> {
  await scene.cliquer(scene.page.getByRole('button', { name: `Modules — ${ETABLISSEMENT}` }));
  await expect(scene.page.getByRole('heading', { name: "Gouvernance de l'IA (Contrat 10.26)" })).toBeVisible();
}

async function poser(scene: Scene): Promise<Locator> {
  const section = assistant(scene.page);
  await scene.taper(section.getByLabel('Votre question'), scene.donnee('question'));
  await scene.cliquer(section.getByRole('button', { name: 'Poser ma question' }));
  const reponse = section.getByRole('status').first();
  await expect(reponse).toBeVisible({ timeout: REPONSE_DU_MODELE_MS });
  return reponse;
}

export const ASSISTANT_IA: MisesEnScene = {
  'DEMO-SEC-08': {
    avant: sansAutorisation,
    gestes: {
      ouvrir: async (scene) => {
        await ouvrirLesModules(scene);
        await scene.montrer(panneau(scene.page), 3000);
      },
      refus: async (scene) => {
        await scene.cliquer(scene.page.getByRole('button', { name: `Activer — ${IA}`, exact: true }));
        await scene.montrer(scene.page.getByText(/Aucune autorisation écrite de l'organisme/).first(), 3000);
      },
      inscrire: async (scene) => {
        const a = scene.diapositive.donnees['autorisation'] as Record<string, string>;
        await scene.cliquer(scene.page.getByRole('button', { name: 'Inscrire une autorisation' }));
        const dialogue = scene.page.getByRole('dialog', { name: "Inscrire une autorisation d'utiliser l'IA" });
        await scene.taper(dialogue.getByLabel("Référence de l'écrit"), `${a['reference']}`);
        await scene.fixer(dialogue.getByLabel("Date de l'écrit"), AUJOURDHUI);
        await scene.fixer(dialogue.getByLabel('Valide à partir du'), AUJOURDHUI);
        await scene.taper(dialogue.getByLabel('a) Nature et finalités'), a['natureEtFinalites']!);
        await scene.taper(dialogue.getByLabel('b) Types de données traitées'), a['typesDeDonnees']!);
        await scene.cliquer(dialogue.getByLabel('Renseignements de santé'));
        await scene.taper(dialogue.getByLabel('c) Mesures de sécurité'), a['mesures']!);
        await scene.taper(dialogue.getByLabel('d) Fournisseurs'), a['tiers']!);
        await scene.taper(dialogue.getByLabel("e) Lieu d'hébergement"), a['lieuDeTraitement']!);
        await scene.cliquer(dialogue.getByRole('button', { name: 'Inscrire', exact: true }));
        await expect(dialogue).toBeHidden();
        await scene.montrer(panneau(scene.page).getByText('IA autorisée.'), 3000);
      },
      activer: async (scene) => {
        await scene.cliquer(scene.page.getByRole('button', { name: `Activer — ${IA}`, exact: true }));
        await scene.montrer(scene.page.getByText(`« ${IA} » activé pour ${ETABLISSEMENT}.`).first(), 3000);
      },
    },
    reponsesAdmises: [/^4\d\d /],
  },
  'DEMO-SEC-09': {
    avant: async () => {
      await avecLeModele();
      await retenir('assistant-local', 'Remise en état du tournage');
    },
    gestes: {
      fiche: async (scene) => {
        await expect(scene.page.getByRole('heading', { name: 'Moteurs retenus et inventaire', level: 2 })).toBeVisible();
        await scene.montrer(scene.page.getByRole('heading', { name: ASSISTANT, level: 4 }), 1500);
        await scene.montrer(scene.page.getByRole('heading', { name: ASSISTANT, level: 4 }).locator('xpath=..'), 3000);
      },
      choisir: async (scene) => {
        const formulaire = scene.page.getByRole('form', { name: ASSISTANT });
        await scene.choisir(formulaire.getByLabel('Moteur à retenir'), { value: 'assistant-ouvert' });
        await scene.taper(formulaire.getByLabel('Motif du choix'), scene.donnee('motif'));
        await scene.cliquer(formulaire.getByRole('button', { name: `Retenir ce moteur — ${ASSISTANT}` }));
        await scene.montrer(scene.page.getByRole('list', { name: `Choix de moteur — ${ASSISTANT}` }), 3000);
      },
      inventaire: async (scene) => {
        await scene.cliquer(scene.page.getByRole('button', { name: "Exporter l'inventaire et les fiches (JSON)" }));
        await scene.montrer(scene.page.getByRole('status').filter({ hasText: 'Inventaire exporté' }), 2500);
      },
    },
  },
  'DEMO-SEC-10': {
    avant: avecLeModele,
    gestes: {
      ouvrir: async (scene) => {
        await scene.montrer(assistant(scene.page), 1500);
        await scene.montrer(assistant(scene.page).locator('.assistant__cadre'), 3000);
      },
      poser: async (scene) => {
        const reponse = await poser(scene);
        await scene.montrer(reponse.locator('.assistant__texte'), 4000);
        await scene.montrer(reponse.locator('.assistant__source'), 2000);
        await expect(reponse.locator('.assistant__signature')).toContainText('hébergé avec Télésoin');
        await scene.montrer(reponse.locator('.assistant__signature'), 2500);
      },
      effacer: async (scene) => {
        await scene.cliquer(assistant(scene.page).getByRole('button', { name: 'Effacer cette réponse' }));
        await expect(assistant(scene.page).getByRole('status')).toHaveCount(0);
        await scene.montrer(assistant(scene.page), 1500);
      },
    },
  },
  'DEMO-SEC-11': {
    avant: avecLeModele,
    gestes: {
      poser: async (scene) => {
        const reponse = await poser(scene);
        await expect(reponse.locator('.assistant__transmission'), 'une question de santé part à l’équipe').toBeVisible();
        await scene.montrer(reponse.locator('.assistant__texte'), 3000);
        await scene.montrer(reponse.locator('.assistant__propose'), 3000);
      },
      transmettre: async (scene) => {
        await scene.cliquer(assistant(scene.page).getByRole('button', { name: 'Transmettre à mon équipe' }));
        await scene.montrer(assistant(scene.page).locator('.assistant__confirme'), 2500);
      },
      equipe: async (scene) => {
        await scene.page.context().clearCookies();
        await scene.page.context().addCookies(await temoinsDeSession('intervenante'));
        await scene.page.goto('/accueil', { waitUntil: 'networkidle' });
        await scene.ouvrirLeFilDeMessages('Louise');
        await scene.montrer(scene.page.getByText(scene.donnee('question')).last(), 3500);
      },
    },
  },
  'DEMO-SEC-12': {
    avant: avecLeModele,
    gestes: {
      retirer: async (scene) => {
        await ouvrirLesModules(scene);
        const enVigueur = panneau(scene.page).getByRole('button', { name: /^Restreindre ou retirer — / }).first();
        await scene.cliquer(enVigueur);
        const r = scene.diapositive.donnees['retrait'] as Record<string, string>;
        const decision = scene.page.getByRole('dialog', { name: 'Restreindre ou retirer une autorisation' });
        await scene.cliquer(decision.getByLabel(/Retrait/));
        await scene.taper(decision.getByLabel("Référence de l'écrit"), r['reference']!);
        await scene.fixer(decision.getByLabel("Date de l'écrit"), AUJOURDHUI);
        await scene.taper(decision.getByLabel('Motif communiqué par l’organisme'), r['motif']!);
        await scene.cliquer(decision.getByRole('button', { name: 'Retirer l’autorisation' }));
        await expect(decision).toBeHidden();
      },
      suspendu: async (scene) => {
        await scene.montrer(panneau(scene.page).getByText('Usage suspendu.'), 3000);
        await scene.montrer(panneau(scene.page).getByText('Retirée', { exact: true }).first(), 2500);
      },
    },
    apres: async () => {
      await retenir('assistant-local', 'Remise en état du tournage');
      await sansAutorisation();
    },
  },
};

