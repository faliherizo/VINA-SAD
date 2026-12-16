import { Locator, expect } from '@playwright/test';

import { personneFictive } from '../../../ovh/librairie/nam-ovh';
import { EXECUTION } from '../../../ovh/librairie/ovh';
import { trouverDePageEnPage } from '../aides/pagination-filmee';
import { enCoulisses } from '../moteur/coulisses';
import { Scene } from '../moteur/scene';
import { EQUIPE_DU_FILM_ID, lire } from './planification';
import { valeur } from './routes';

/** L'inscription de Rose Lavoie en liste d'attente : celle de l'acte 3, sinon une semblable faite hors champ. */

interface Inscription { readonly demande: string; readonly nomUsager: string; readonly inscriteA: string }

/** Rend la demande inscrite que la diapositive traite : celle de ce tournage, à défaut la plus récente de Rose. */
export async function exigerLInscriptionDeRose(scene: Scene): Promise<string> {
  const service = await valeur(scene.page, 'service-offert', 'SOINS_INFIRMIERS');
  const { elements } = await lire<{ elements: readonly Inscription[] }>(scene.page,
    `/api/demandes/listes-d-attente?service=${service}&taille=100`);
  const deRose = elements.filter(({ nomUsager }) => nomUsager.startsWith(scene.donnee('nom')) && nomUsager.endsWith(`, ${scene.donnee('prenom')}`));
  const recentes = [...deRose].sort((a, b) => b.inscriteA.localeCompare(a.inscriteA));
  const deCeTournage = recentes.find(({ nomUsager }) => nomUsager.startsWith(scene.suffixe(scene.donnee('nom'))));
  return (deCeTournage ?? recentes[0])?.demande ?? inscrireRose(scene);
}

/** L'accueil reçoit la demande; l'équipe l'inscrit, car le rôle d'inscription lit la liste sans la gérer. */
async function inscrireRose(scene: Scene): Promise<string> {
  const personne = personneFictive(EXECUTION, 1);
  const demande = await enCoulisses('inscription', async ({ ecrire, valeur: valeurDe }) => {
    const usager = await ecrire<{ identifiant: string }>('/api/registre-usagers', {
      ...personne, nom: scene.suffixe(scene.donnee('nom')), prenom: scene.donnee('prenom'),
    });
    return ecrire<{ identifiant: string }>('/api/demandes', {
      usager: usager.identifiant, service: await valeurDe('service-offert', 'SOINS_INFIRMIERS'), programme: null, territoire: null,
      provenance: await valeurDe('provenance-de-demande', 'MEDECIN'), priorite: await valeurDe('priorite-de-demande', 'REGULIERE'),
      echeance: null, objet: scene.suffixe("Évaluation à domicile après congé de l'hôpital"), elementsManquants: null,
      equipe: EQUIPE_DU_FILM_ID, recueA: new Date(Date.now() - 60_000).toISOString(),
    });
  });
  await enCoulisses('intervenante', ({ ecrire }) => ecrire(`/api/demandes/${demande.identifiant}/liste-d-attente`, {}));
  return demande.identifiant;
}

export const inscriptionDe = (scene: Scene, demande: string): Locator =>
  scene.page.getByRole('list', { name: 'Inscriptions en attente' }).locator('> li')
    .filter({ has: scene.page.locator(`a[href$="/demandes/${demande}"]`) });

/** La liste se range par priorité : l'inscription change de place, donc peut-être de page, quand sa priorité change. */
export async function retrouverLInscription(scene: Scene, demande: string): Promise<void> {
  const contenu = scene.page.locator('main');
  await scene.page.waitForLoadState('networkidle');
  const precedente = contenu.locator('nav.pagination [data-cible="precedente"]');
  while (!(await inscriptionDe(scene, demande).isVisible()) && (await precedente.count()) > 0 && await precedente.isEnabled()) {
    await scene.cliquer(precedente);
    await scene.page.waitForLoadState('networkidle');
  }
  await trouverDePageEnPage(scene, contenu, inscriptionDe(scene, demande));
  await expect(inscriptionDe(scene, demande)).toHaveCount(1);
}
