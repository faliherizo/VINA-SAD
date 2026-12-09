import { Locator, Page, expect, test } from '@playwright/test';

import DONNEES from './donnees/section-01.json' with { type: 'json' };
import { EXECUTION, casOvh, ouvrir, seConnecter, suffixe } from './librairie/ovh';

/**
 * Campagne OVH, section 1 (campagne-ovh.md) : langue, documentation, configuration sans développement et paramètres
 * par territoire, joués sur le vrai serveur de démonstration. Tout ce qu'un cas modifie est remis en place.
 */

const texte = (valeur: unknown): string => String(valeur);

async function ouvrirLeReferentiel(page: Page, type: string): Promise<Locator> {
  await ouvrir(page, '/referentiels', /Référentiels|Listes de valeurs/);
  await page.getByRole('button', { name: new RegExp(`^${type}`) }).click();
  const region = page.getByRole('region', { name: type });
  await expect(region.getByRole('table')).toBeVisible();
  return region;
}

/** La valeur cherchée peut être sur une autre page du tableau paginé : on avance jusqu'à la trouver. */
async function trouverLaLigne(region: Locator, libelle: string): Promise<Locator> {
  const ligne = region.getByRole('row').filter({ has: region.page().getByRole('rowheader', { name: new RegExp(libelle) }) });
  const suivante = region.locator('nav.pagination [data-cible="suivante"]');
  for (let essai = 0; essai < 20 && (await ligne.count()) === 0; essai++) {
    if ((await suivante.count()) === 0 || (await suivante.isDisabled())) break;
    await suivante.click();
  }
  await expect(ligne).toBeVisible();
  return ligne;
}

test.describe('Section 1 — exigences générales (OVH)', () => {
  casOvh(DONNEES, 'OVH-1.1-1', async ({ page, donnees }) => {
    await seConnecter(page, 'intervenante');
    await expect(page.locator('html')).toHaveAttribute('lang', 'fr');
    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });
    await expect(navigation.getByRole('link', { name: texte(donnees['navigation']) }).first()).toBeVisible();
    await ouvrir(page, texte(donnees['agenda']), new RegExp(`^${texte(donnees['titreAgenda'])}`));
    await expect(page.locator('html')).toHaveAttribute('lang', 'fr');
  });

  casOvh(DONNEES, 'OVH-1.1-2', async ({ page, donnees }) => {
    await seConnecter(page, 'intervenante');
    await ouvrir(page, texte(donnees['chemin']), new RegExp(`^${texte(donnees['titreEcran'])}`));
    await page.getByRole('button', { name: /Votre compte/ }).click();
    await page.getByRole('region', { name: 'Votre compte' }).getByRole('link', { name: texte(donnees['lien']) }).click();
    await expect(page).toHaveURL(/\/aide\?ecran=/);
    await expect(page.getByRole('heading', { name: new RegExp(`^${texte(donnees['section'])}`) }).first()).toBeVisible();
    await expect(page.locator('html')).toHaveAttribute('lang', 'fr');
  });

  casOvh(DONNEES, 'OVH-1.1-3', async ({ page, donnees }) => {
    await seConnecter(page, 'pilote');
    await ouvrir(page, texte(donnees['chemin']), texte(donnees['titreFrancais']));
    try {
      await page.getByRole('button', { name: 'English', exact: true }).click();
      await expect(page.getByRole('heading', { level: 1, name: texte(donnees['titreAnglais']) })).toBeVisible();
      await expect(page.locator('html')).toHaveAttribute('lang', 'en');
      await ouvrir(page, texte(donnees['autreEcran']), texte(donnees['autreTitreAnglais']));
      await expect(page.locator('html')).toHaveAttribute('lang', 'en');
    } finally {
      const versLeFrancais = page.getByRole('button', { name: 'Français', exact: true });
      if (await versLeFrancais.isVisible()) await versLeFrancais.click();
    }
    await expect(page.locator('html')).toHaveAttribute('lang', 'fr');
  });

  casOvh(DONNEES, 'OVH-1.2-1', async ({ page, donnees }) => {
    await seConnecter(page, 'administration');
    const region = await ouvrirLeReferentiel(page, texte(donnees['type']));
    const premiere = region.getByRole('rowheader').first();
    const boutonModifier = region.getByRole('button', { name: /^Modifier — / }).first();
    const original = (await boutonModifier.getAttribute('aria-label') ?? (await boutonModifier.innerText()))
      .replace(/^Modifier\s*—\s*/, '').trim();
    const dialogue = page.getByRole('dialog', { name: 'Modifier une valeur' });
    const champ = dialogue.getByLabel('Libellé français (obligatoire)');
    const renomme = `${original} ${texte(donnees['suffixe'])}`;
    try {
      await boutonModifier.click();
      await champ.fill('');
      await dialogue.getByRole('button', { name: 'Enregistrer' }).click();
      await expect(dialogue, 'un libellé vide est refusé').toBeVisible();
      await champ.fill(renomme);
      await dialogue.getByRole('button', { name: 'Enregistrer' }).click();
      await expect(dialogue).toBeHidden();
      await expect(premiere).toContainText(renomme);
    } finally {
      const aRetablir = region.getByRole('button', { name: `Modifier — ${renomme}` });
      if (await aRetablir.isVisible()) {
        await aRetablir.click();
        await champ.fill(original);
        await dialogue.getByRole('button', { name: 'Enregistrer' }).click();
      }
    }
    await expect(dialogue).toBeHidden();
    await expect(premiere).toContainText(original);
  });

  casOvh(DONNEES, 'OVH-1.2-2', async ({ page, donnees }) => {
    await seConnecter(page, 'administration');
    const region = await ouvrirLeReferentiel(page, texte(donnees['type']));
    const libelle = suffixe(texte(donnees['libelleFrancais']));
    const code = `${texte(donnees['code'])}_${EXECUTION}`;
    const dialogue = page.getByRole('dialog', { name: 'Ajouter une valeur' });
    const ajouter = async (): Promise<void> => {
      await region.getByRole('button', { name: 'Ajouter une valeur' }).click();
      await dialogue.getByLabel('Libellé français (obligatoire)').fill(libelle);
      await dialogue.getByLabel('Libellé anglais (facultatif)').fill(suffixe(texte(donnees['libelleAnglais'])));
      await dialogue.getByLabel('Code', { exact: true }).fill(code);
      await dialogue.getByRole('button', { name: 'Enregistrer' }).click();
    };
    await ajouter();
    await expect(dialogue).toBeHidden();
    await trouverLaLigne(region, libelle);

    await ajouter();
    await expect(page.getByText(new RegExp(texte(donnees['refus']))).first()).toBeVisible();
    await dialogue.getByRole('button', { name: 'Annuler' }).click();
    await expect(dialogue).toBeHidden();

    const ligne = await trouverLaLigne(region, libelle);
    await ligne.getByRole('button', { name: `Désactiver — ${libelle}` }).click();
    await expect(ligne.getByRole('button', { name: `Réactiver — ${libelle}` })).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-1.2-3', async ({ page, donnees }) => {
    await seConnecter(page, 'administration');
    await ouvrir(page, '/libelles-de-l-interface', 'Libellés de l’interface');
    const cle = texte(donnees['cle']);
    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });
    await page.getByLabel('Rechercher un libellé').fill(cle);
    await page.getByRole('button', { name: 'Rechercher', exact: true }).click();
    try {
      await page.getByRole('button', { name: `Modifier — ${cle} (Français)`, exact: true }).click();
      await page.getByLabel('Nouveau libellé (Français)').fill(texte(donnees['libelle']));
      await page.getByRole('button', { name: 'Enregistrer' }).click();
      await expect(navigation.getByRole('link', { name: texte(donnees['libelle']), exact: true })).toBeVisible();
      await page.getByRole('button', { name: `Historique — ${cle}`, exact: true }).click();
      await expect(page.getByRole('listitem').filter({ hasText: `Français : « ${texte(donnees['libelle'])} »` }).first()).toBeVisible();
    } finally {
      const revenir = page.getByRole('button', { name: `Revenir au libellé livré — ${cle} (Français)`, exact: true });
      if (await revenir.isVisible()) await revenir.click();
    }
    await expect(navigation.getByRole('link', { name: texte(donnees['livre']), exact: true })).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-1.2-4', async ({ page, donnees }) => {
    await seConnecter(page, 'administration');
    await ouvrir(page, '/parametres', /Paramètres/);
    const parametre = texte(donnees['parametre']);
    const champ = page.getByRole('spinbutton', { name: new RegExp(`^${parametre.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')} — en vigueur`) });
    const enVigueur = (await champ.ariaSnapshot()).match(/en vigueur : (\S+?)"/)?.[1] ?? '';
    expect(enVigueur, 'la valeur en vigueur est lue').not.toBe('');
    await champ.fill(texte(donnees['valeurInvalide']));
    let envois = 0;
    page.on('request', (r) => { if (r.method() === 'PUT' && r.url().includes('/parametres/')) envois++; });
    await page.getByRole('button', { name: `Fixer ${parametre}` }).click();
    const validite = await champ.evaluate((e) => ({ sous: (e as HTMLInputElement).validity.rangeUnderflow, message: (e as HTMLInputElement).validationMessage }));
    expect(validite.sous, 'la valeur est sous le minimum').toBe(true);
    expect(validite.message, 'le navigateur dit quoi corriger').not.toBe('');
    expect(envois, 'aucune valeur hors bornes ne part au serveur').toBe(0);
    await page.reload();
    await expect(page.getByRole('spinbutton', { name: `${parametre} — en vigueur : ${enVigueur}`, exact: true })).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-1.2-5', async ({ page, donnees }) => {
    await seConnecter(page, 'intervenante');
    await page.goto(texte(donnees['chemin']));
    await expect(page).not.toHaveURL(new RegExp(`${texte(donnees['chemin'])}$`));
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-1.3-1', async ({ page, donnees }) => {
    await seConnecter(page, 'administration');
    await ouvrir(page, '/parametres-locaux', /Paramètres/);
    const region = page.getByRole('region', { name: texte(donnees['parametre']) });
    await expect(region).toContainText('Établissement');
    await expect(region).toContainText(texte(donnees['territoire']));
    await expect(region).toContainText(texte(donnees['unite']));
    await expect(region).toContainText(/défaut du module|valeur de l’établissement|fixée pour/);
  });

  casOvh(DONNEES, 'OVH-1.3-2', async ({ page, donnees }) => {
    await seConnecter(page, 'administration');
    await ouvrir(page, '/parametres-locaux', /Paramètres/);
    const region = page.getByRole('region', { name: texte(donnees['parametre']) });
    const unite = texte(donnees['unite']);
    const modifier = region.getByRole('button', { name: `Modifier la valeur pour ${unite}` });
    try {
      await modifier.click();
      await region.getByLabel(new RegExp(`Valeur pour ${unite}`)).fill(texte(donnees['valeur']));
      await region.getByRole('button', { name: 'Enregistrer la valeur' }).click();
      await expect(region.getByText('fixée pour l’unité').first()).toBeVisible();
    } finally {
      await modifier.click();
      await region.getByRole('button', { name: 'Revenir à la valeur héritée' }).click();
    }
    await expect(region.getByText(new RegExp(`Historique de ${unite}`))).toBeVisible();
  });
});
