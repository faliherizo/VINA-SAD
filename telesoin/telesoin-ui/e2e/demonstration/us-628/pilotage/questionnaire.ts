import { Locator, Page, expect } from '@playwright/test';

import { ecrireParLApi, jetonDAntiRejeu } from './ecriture';
import { voirLeMessage } from './gestes';
import { Scene } from '../moteur/scene';
import { lire } from './planification';

/** Le questionnaire « Prise de tension à domicile » : sa conception à l'écran, et sa fabrication hors champ. */

interface QuestionDuScenario {
  readonly code: string;
  readonly libelle: string;
  readonly type: string;
  readonly preremplir?: string;
}
export interface ValidationDuScenario {
  readonly code: string; readonly expression: string; readonly message: string; readonly question: string;
}

export const questionsDe = (scene: Scene): readonly QuestionDuScenario[] =>
  scene.diapositive.donnees['questions'] as readonly QuestionDuScenario[];
export const validationDe = (scene: Scene): ValidationDuScenario =>
  scene.diapositive.donnees['validation'] as ValidationDuScenario;

export const codeSaisi = (scene: Scene): string => scene.suffixe(scene.donnee('codeSaisi')).toLowerCase();
export const codeNormalise = (scene: Scene): string => codeSaisi(scene).replace(/\s+/g, '-').toUpperCase();
export const titreDuQuestionnaire = (scene: Scene): string => scene.suffixe(scene.donnee('titre'));

export const editeur = (page: Page): Locator => page.getByRole('region', { name: 'Édition du questionnaire' });
export const creation = (page: Page): Locator => page.getByRole('region', { name: "Création d'un questionnaire" });
export const brouillons = (page: Page): Locator => page.getByRole('region', { name: 'Brouillons de questionnaires' });

export async function saisirLeBrouillon(scene: Scene): Promise<void> {
  const { page } = scene;
  if (!(await creation(page).isVisible())) {
    await scene.cliquer(page.getByRole('button', { name: 'Nouveau questionnaire' }));
  }
  const code = creation(page).getByRole('textbox', { name: /^Code/ });
  await scene.taper(creation(page).getByRole('textbox', { name: 'Titre' }), titreDuQuestionnaire(scene));
  await scene.taper(code, codeSaisi(scene));
  await expect(code).toHaveValue(codeNormalise(scene));
}

export async function enregistrerLeBrouillon(scene: Scene): Promise<void> {
  const enregistre = scene.page.waitForResponse((une) => une.request().method() === 'PUT' && une.url().includes('/api/questionnaires/'));
  await scene.cliquer(editeur(scene.page).getByRole('button', { name: 'Enregistrer le brouillon' }));
  expect((await enregistre).ok(), 'le brouillon est enregistré').toBe(true);
  await voirLeMessage(scene, 'Questionnaire enregistré.');
  await scene.page.waitForLoadState('networkidle');
}

export async function publier(scene: Scene, version: number): Promise<void> {
  await scene.cliquer(editeur(scene.page).getByRole('button', { name: 'Publier une version' }));
  const publiee = editeur(scene.page).locator('strong').filter({ hasText: new RegExp(`^Version ${version}$`) });
  await expect(publiee).toBeVisible();
  await scene.montrer(publiee, 1800);
}

/** Abandonne les brouillons qu'un tournage interrompu a laissés sans version : rien ne les référence. */
export async function abandonnerLesBrouillonsLaisses(scene: Scene): Promise<void> {
  const { page } = scene;
  const prefixe = `${scene.donnee('codeSaisi').toUpperCase()}-`;
  const { elements } = await lire<{ elements: readonly { code: string }[] }>(page, '/api/questionnaires?taille=200');
  for (const { code } of elements.filter((un) => un.code.startsWith(prefixe))) {
    const adresse = `/api/questionnaires/${encodeURIComponent(code)}`;
    if ((await lire<readonly unknown[]>(page, `${adresse}/versions`)).length > 0) continue;
    const abandon = await page.request.delete(adresse, { headers: { 'X-XSRF-TOKEN': await jetonDAntiRejeu(page) } });
    expect(abandon.status(), `abandon de ${code}`).toBe(204);
  }
}

/** Le brouillon que la diapositive 3 laisse, fait par l'API quand la diapositive 4 se tourne seule. */
export async function exigerLeBrouillon(scene: Scene): Promise<void> {
  const { page } = scene;
  const adresse = `/api/questionnaires/${encodeURIComponent(codeNormalise(scene))}`;
  const lu = await page.request.get(adresse);
  // Un brouillon que la diapositive 3 n'a pas pu achever se complète ici.
  if (lu.ok() && ((await lu.json()) as { questions: readonly unknown[] }).questions.length === questionsDe(scene).length) return;
  if (!lu.ok()) await ecrireParLApi(page, '/api/questionnaires', { code: codeNormalise(scene), titre: titreDuQuestionnaire(scene) });
  const questions = questionsDe(scene).map(({ code, libelle, preremplir }, rang) => ({
    code, libelle, type: rang === 0 ? 'TEXTE' : 'NUMERIQUE', obligatoire: true, choix: [], aide: null,
    preremplissage: preremplir ? 'NOM' : null,
  }));
  await ecrireParLApi(page, `${adresse}/destination`, { destination: 'INTERVENANT' }, 'put');
  await ecrireParLApi(page, adresse, { titre: titreDuQuestionnaire(scene), questions }, 'put');
  const { question, ...regle } = validationDe(scene);
  await ecrireParLApi(page, `${adresse}/structure`, { sections: [], validations: [{ ...regle, codeQuestion: question }] }, 'put');
}

export async function ouvrirLEditeur({ page }: Scene, titre: string): Promise<void> {
  await page.goto('/questionnaires', { waitUntil: 'networkidle' });
  await brouillons(page).getByRole('button', { name: new RegExp(`^${titre}`) }).click();
  await expect(editeur(page).getByRole('heading', { level: 2, name: titre })).toBeVisible();
}
