import { test } from '@playwright/test';
import { ecrireLeReleve } from './sortie';
import { seConnecter } from '../librairie/ovh';

// Sonde (hors campagne, OVH_SONDES=1) : ce que les campagnes ont accumulé sur la démonstration.
test('sonde des cumuls sur OVH', async ({ page }) => {
  test.setTimeout(10 * 60_000);
  const sortie: Record<string, unknown> = {};
  const lire = async (cle: string, chemin: string): Promise<unknown> => {
    const r = await page.request.get(chemin);
    const corps = r.ok() ? await r.json() : r.status();
    sortie[cle] = corps;
    return corps;
  };
  await seConnecter(page, 'administration');
  const professions = (await lire('professions', '/api/administration/referentiels/profession/valeurs')) as { active: boolean; code: string }[];
  sortie['professions'] = Array.isArray(professions)
    ? { total: professions.length, inactives: professions.filter((v) => !v.active).length, codes: professions.filter((v) => !v.active).map((v) => v.code) }
    : professions;
  const types = (await lire('types', '/api/administration/referentiels')) as { cle: string; valeurs: number; actives: number }[];
  sortie['types'] = Array.isArray(types) ? types.filter((t) => t.valeurs - t.actives > 3).map((t) => `${t.cle}: ${t.actives}/${t.valeurs}`) : types;
  await seConnecter(page, 'pilote');
  const q = (await lire('questionnaires', '/api/questionnaires?taille=200')) as { elements: { code: string }[]; total?: number };
  const resume: string[] = [];
  for (const { code } of q.elements ?? []) {
    const v = await page.request.get(`/api/questionnaires/${encodeURIComponent(code)}/versions`);
    const versions = v.ok() ? ((await v.json()) as unknown[]).length : v.status();
    resume.push(`${code}: ${versions}`);
  }
  sortie['questionnaires'] = { total: (q as Record<string, unknown>)['totalElements'] ?? q.elements?.length, resume };
  ecrireLeReleve('cumuls.json', sortie);
});
