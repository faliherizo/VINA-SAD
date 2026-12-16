import { Locator, expect } from '@playwright/test';

import { personneFictive } from '../../../ovh/librairie/nam-ovh';
import { appliquerUnPlanDesRoutes } from '../intervenante/visites';
import { MOT_DE_PASSE } from '../moteur/comptes';
import { enCoulisses } from '../moteur/coulisses';
import { Scene, motif, nomExact } from '../moteur/scene';
import type { MisesEnScene } from '../moteur/tournage';
import { choisirLaJournee, preparerLaJournee, etatDuPlan, montrerLaVersion, sequences } from '../pilotage/routes';
import { messagesRemis, requetesPoussees } from './bancs';
import { dejaEnPlace, liaison, ouvrir, partirDe } from './communs';
import { Echange, aLHeure, montrerLeJournal } from './console';
import { ANNUAIRE, ANTIVIRUS, CARTES, COURRIER, NOTIFICATIONS } from './liaisons';
import { LOUISE, attendre } from './situations';

/** L'annuaire du personnel, les courriels et textos, les notifications, les cartes, l'antivirus. */

const maintenant = (): string => aLHeure(new Date().toISOString());

// ————— L'annuaire du personnel —————

const ETABLISSEMENT = 'SQ-CN';
const LOCATAIRE = '5a9b0c1d-2e3f-4a5b-8c6d-7e8f9a0b1c2d';
const BOUTON_DE_L_ANNUAIRE = 'l’annuaire de l’établissement (simulé)';

const reglerLAnnuaire = (active: boolean): Promise<void> => enCoulisses('exploitation', async ({ ecrire }) => {
  await ecrire('/api/session/reauthentification', { motDePasse: MOT_DE_PASSE });
  await ecrire(`/api/exploitation/etablissements/${ETABLISSEMENT}/federation`, {
    libelle: BOUTON_DE_L_ANNUAIRE, emetteur: `http://localhost:8282/${LOCATAIRE}/v2.0`, identifiantClient: 'telesoin-secret',
    referenceDuSecret: 'env:TELESOIN_OIDC_ANNUAIRE_SIMULE', revendicationDIdentifiant: 'preferred_username', portees: ['profile'],
    approbationDesAttributs: 'Attributs approuvés pour la démonstration', mfaExigeeDuFournisseur: true, active,
    methodeDuClient: 'SECRET_PARTAGE', locataire: LOCATAIRE, lireLesGroupes: false,
  }, 'put');
});

const versLAnnuaire = (scene: Scene): Locator => scene.page.getByRole('button', { name: new RegExp(motif(BOUTON_DE_L_ANNUAIRE)) });

async function choisirDansLAnnuaire(scene: Scene, compte: string): Promise<void> {
  await scene.cliquer(versLAnnuaire(scene));
  await expect(scene.page).toHaveURL(/localhost:8282/);
  await scene.montrer(scene.page.getByRole('heading', { level: 1 }), 1800);
  await scene.cliquer(scene.page.getByRole('radio', { name: new RegExp(motif(compte)) }));
  await scene.cliquer(scene.page.locator('form button[type="submit"]'));
}

// ————— Les courriels et les textos —————

const EXECUTION = process.env['OVH_EXECUTION'] ?? Date.now().toString(36);
const RITA = { nom: 'Lavoie', prenom: 'Rita', courriel: 'rita.lavoie@exemple.test', telephone: '418 555-0142', ...personneFictive(EXECUTION, 2, 'LAVR') };
let remisDepuis = '';

interface Finalite { readonly identifiant: string; readonly libelle: string; readonly etat: string }

/** Hors champ : une usagère fictive, ses coordonnées et son accord pour le portail. */
async function inscrireRita(): Promise<string> {
  return enCoulisses('intervenante', async ({ lire, ecrire }) => {
    const connues = await lire<{ elements: readonly { identifiant: string }[] }>(`/api/registre-usagers?terme=${RITA.nam}`);
    const fiche = connues.elements[0] ?? await ecrire<{ identifiant: string }>('/api/registre-usagers', {
      nam: RITA.nam, nom: RITA.nom, prenom: RITA.prenom, dateDeNaissance: RITA.dateDeNaissance, telephone: RITA.telephone, courriel: RITA.courriel,
    });
    const consentements = `/api/registre-usagers/${fiche.identifiant}/consentements-par-finalite`;
    const portail = (await lire<readonly Finalite[]>(consentements)).find(({ libelle }) => /portail/i.test(libelle));
    if (!portail) throw new Error('Finalité « portail » absente.');
    if (portail.etat === 'NON_DECLARE') {
      const moyens = await lire<readonly { id: string }[]>('/api/referentiels/moyen-de-recueil-du-consentement');
      await ecrire(consentements, { finalite: portail.identifiant, nature: 'ACCORD', moyen: moyens[0]!.id, versionDuTexte: 'PORTAIL-2026-01', motif: null });
    }
    return fiche.identifiant;
  });
}

const accesAuPortail = (scene: Scene): Locator => scene.page.getByRole('region', { name: 'Accès au portail' });

/** Un lien ou un code d'activation ouvre un compte : le film en montre la forme, pas la valeur. */
const sansSecret = (texte: string): string => texte
  .replace(/https?:\/\/\S+/g, '[lien d’activation, masqué au film]').replace(/(compte du portail est )\S+/g, '$1[code masqué au film].').trim();

async function messagesPourRita(): Promise<readonly Echange[]> {
  const remis = await attendre('le courriel et le texto remis', async () => {
    const lus = await messagesRemis(remisDepuis);
    return lus.length >= 2 ? lus : undefined;
  });
  return remis.map(({ sujet, a, texte, recuA }) => ({ heure: aLHeure(recuA), quoi: sujet, resultat: `Remis à ${a}`, contenu: sansSecret(texte) }));
}

// ————— Les notifications mobiles —————

const JETON_DE_L_APPAREIL = 'ExponentPushToken[film-de-demonstration]';
let poussees: readonly Echange[] = [];

interface AvisPousse { readonly title?: string; readonly body?: string; readonly data?: object }

/** Ce que la passerelle a reçu pour l'appareil du film; le jeton de l'appareil n'est pas montré en entier. */
async function avisRecus(): Promise<readonly Echange[]> {
  const requetes = (await requetesPoussees()).filter(({ chemin, corps }) =>
    String(chemin).includes('push/send') && String(corps).includes(JETON_DE_L_APPAREIL));
  return requetes.slice(-2).map(({ corps }) => {
    const lu = JSON.parse(String(corps)) as AvisPousse | readonly AvisPousse[];
    const avis = (Array.isArray(lu) ? lu : [lu]) as readonly AvisPousse[];
    return { heure: maintenant(), quoi: avis.map(({ title }) => title ?? 'Avis').join(', '), resultat: 'Accepté, reçu de livraison rendu',
      contenu: avis.map(({ title, body, data }) => `titre : ${title ?? ''}\ntexte : ${body ?? ''}\nécran à ouvrir : ${JSON.stringify(data ?? {})}`).join('\n\n') };
  });
}

// ————— L'antivirus —————

/** Composé ici, jamais écrit d'un seul tenant au dépôt : un antivirus de poste mettrait le fichier source en quarantaine. */
const EICAR = ['X5O!P%@AP[4', '\\PZX54(P^)7CC)7}$', 'EICAR-STANDARD-', 'ANTIVIRUS-TEST-FILE!', '$H+H*'].join('');
const pieces = (scene: Scene): Locator => scene.page.getByRole('region', { name: 'Pièces jointes' });

export const SERVICES_EXTERNES: MisesEnScene = {
  'DEMO-EXT-07': {
    avant: () => reglerLAnnuaire(true),
    gestes: {
      connexion: liaison(ANNUAIRE),
      inconnu: async (scene) => {
        await scene.page.goto('/connexion', { waitUntil: 'networkidle' });
        await scene.montrer(versLAnnuaire(scene), 1500);
        await choisirDansLAnnuaire(scene, 'stagiaire');
        await expect(scene.page).toHaveURL(/\/connexion/);
        await scene.montrer(scene.page.getByRole('alert').or(scene.page.locator('p.information')).first(), 2500);
      },
      admise: async (scene) => {
        await choisirDansLAnnuaire(scene, 'inf.tremblay');
        await expect(scene.page).not.toHaveURL(/\/connexion|8282/);
        await expect(scene.titre()).toBeVisible();
        await scene.montrer(scene.page.getByRole('banner').getByText('Julie Tremblay').first(), 2500);
      },
    },
    apres: () => reglerLAnnuaire(false),
  },
  'DEMO-EXT-11': {
    avant: async (scene) => {
      const fiche = await inscrireRita();
      remisDepuis = new Date().toISOString();
      await scene.page.goto(`/usagers/${fiche}/fiche`, { waitUntil: 'networkidle' });
      await expect(accesAuPortail(scene)).toBeVisible();
    },
    depart: dejaEnPlace,
    gestes: {
      inviter: async (scene) => {
        await scene.cliquer(accesAuPortail(scene).getByRole('button', { name: 'Inviter au portail' }));
        await scene.cliquer(accesAuPortail(scene).getByLabel('Par courriel, au courriel inscrit à la fiche'));
        await scene.cliquer(accesAuPortail(scene).getByLabel('Par texto, au téléphone inscrit à la fiche').last());
      },
      emettre: async (scene) => {
        await scene.cliquer(accesAuPortail(scene).getByRole('button', { name: nomExact("Émettre l'invitation") }));
        await scene.montrer(accesAuPortail(scene).getByText(/Le lien d’activation est parti par courriel/).first(), 2500);
      },
      liaison: liaison(COURRIER),
      recus: async (scene) => montrerLeJournal(scene, COURRIER, await messagesPourRita()),
    },
  },
  'DEMO-EXT-12': {
    ...partirDe('/notifications', async (scene) => {
      await enCoulisses('intervenante', ({ ecrire }) => ecrire('/api/notifications/appareils', { jeton: JETON_DE_L_APPAREIL, plateforme: 'ANDROID' }, 'put'));
      const avant = (await avisRecus()).length;
      await appliquerUnPlanDesRoutes(scene.donnee('precision'));
      poussees = await attendre('l’avis reçu par la passerelle simulée', async () => {
        const recus = await avisRecus();
        return recus.length > 0 && recus.length >= avant ? recus : undefined;
      });
    }),
    gestes: {
      liaison: liaison(NOTIFICATIONS),
      avis: ouvrir((scene) => scene.montrer(scene.page.locator('main').getByRole('listitem').first(), 2500)),
      recu: (scene) => montrerLeJournal(scene, NOTIFICATIONS, poussees),
    },
  },
  'DEMO-EXT-13': {
    ...partirDe('/routes', ({ page }) => preparerLaJournee(page)),
    gestes: {
      liaison: liaison(CARTES),
      journee: ouvrir((scene) => choisirLaJournee(scene)),
      optimiser: async (scene) => {
        await scene.cliquer(scene.page.getByRole('button', { name: /^(Optimiser les routes|Relancer l.optimisation)$/ }));
        await montrerLaVersion(scene, /Version \d+ — /);
        await scene.montrer(etatDuPlan(scene.page), 1500);
        await scene.montrer(sequences(scene.page).first(), 2500);
      },
      carte: (scene) => scene.montrer(scene.page.locator('.maplibregl-map, ts-carte-des-routes').first(), 3000),
    },
  },
  'DEMO-EXT-14': {
    ...partirDe(`/usagers/${LOUISE.identifiant}/documents`),
    gestes: {
      liaison: liaison(ANTIVIRUS),
      joindre: async (scene) => {
        await scene.page.goto(`/usagers/${LOUISE.identifiant}/documents`, { waitUntil: 'networkidle' });
        await scene.choisir(pieces(scene).getByLabel('Type de pièce'), 'Document clinique');
        await scene.taper(pieces(scene).getByLabel('Titre de la pièce'), scene.donnee('titre'));
        await pieces(scene).getByLabel('Fichier à joindre').setInputFiles({ name: 'essai-antivirus.pdf', mimeType: 'application/pdf', buffer: Buffer.from(EICAR) });
        await scene.montrer(pieces(scene).getByLabel('Fichier à joindre'), 1200);
      },
      refuser: async (scene) => {
        await scene.cliquer(pieces(scene).getByRole('button', { name: nomExact('Joindre au dossier') }));
        await scene.montrer(scene.page.getByText(/a détecté une menace/).first(), 3000);
        await expect(pieces(scene).getByRole('list', { name: 'Pièces jointes au dossier' }).getByText(scene.donnee('titre'))).toHaveCount(0);
      },
    },
  },
};
