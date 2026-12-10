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
  casOvh(DONNEES, 'OVH-1.1-1', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'intervenante');
    await dire('accueil');
    await expect(page.locator('html')).toHaveAttribute('lang', 'fr');
    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });
    await dire('navigation');
    await expect(navigation.getByRole('link', { name: texte(donnees['navigation']) }).first()).toBeVisible();
    await dire('agenda');
    await ouvrir(page, texte(donnees['agenda']), new RegExp(`^${texte(donnees['titreAgenda'])}`));
    await dire('titre');
    await expect(page.locator('html')).toHaveAttribute('lang', 'fr');
  });

  casOvh(DONNEES, 'OVH-1.1-2', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'intervenante');
    await dire('agenda');
    await ouvrir(page, texte(donnees['chemin']), new RegExp(`^${texte(donnees['titreEcran'])}`));
    await dire('compte');
    await page.getByRole('button', { name: /Votre compte/ }).click();
    await dire('aide');
    await page.getByRole('region', { name: 'Votre compte' }).getByRole('link', { name: texte(donnees['lien']) }).click();
    await expect(page).toHaveURL(/\/aide\?ecran=/);
    await dire('section');
    await expect(page.getByRole('heading', { name: new RegExp(`^${texte(donnees['section'])}`) }).first()).toBeVisible();
    await expect(page.locator('html')).toHaveAttribute('lang', 'fr');
  });

  casOvh(DONNEES, 'OVH-1.1-3', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'pilote');
    await dire('ouvrir');
    await ouvrir(page, texte(donnees['chemin']), texte(donnees['titreFrancais']));
    try {
      await dire('anglais');
      await page.getByRole('button', { name: 'English', exact: true }).click();
      await expect(page.getByRole('heading', { level: 1, name: texte(donnees['titreAnglais']) })).toBeVisible();
      await expect(page.locator('html')).toHaveAttribute('lang', 'en');
      await dire('autreEcran');
      await ouvrir(page, texte(donnees['autreEcran']), texte(donnees['autreTitreAnglais']));
      await expect(page.locator('html')).toHaveAttribute('lang', 'en');
    } finally {
      await dire('francais');
      const versLeFrancais = page.getByRole('button', { name: 'Français', exact: true });
      if (await versLeFrancais.isVisible()) await versLeFrancais.click();
    }
    await expect(page.locator('html')).toHaveAttribute('lang', 'fr');
  });

  casOvh(DONNEES, 'OVH-1.2-1', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'administration');
    await dire('referentiels');
    const region = await ouvrirLeReferentiel(page, texte(donnees['type']));
    const premiere = region.getByRole('rowheader').first();
    const boutonModifier = region.getByRole('button', { name: /^Modifier — / }).first();
    const original = (await boutonModifier.getAttribute('aria-label') ?? (await boutonModifier.innerText()))
      .replace(/^Modifier\s*—\s*/, '').trim();
    const dialogue = page.getByRole('dialog', { name: 'Modifier une valeur' });
    const champ = dialogue.getByLabel('Libellé français (obligatoire)');
    const renomme = `${original} ${texte(donnees['suffixe'])}`;
    try {
      await dire('modifier');
      await boutonModifier.click();
      await dire('vide');
      await champ.fill('');
      await dialogue.getByRole('button', { name: 'Enregistrer' }).click();
      await expect(dialogue, 'un libellé vide est refusé').toBeVisible();
      await dire('renommer');
      await champ.fill(renomme);
      await dialogue.getByRole('button', { name: 'Enregistrer' }).click();
      await expect(dialogue).toBeHidden();
      await expect(premiere).toContainText(renomme);
    } finally {
      await dire('retablir');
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

  casOvh(DONNEES, 'OVH-1.2-2', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'administration');
    await dire('referentiels');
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
    await dire('ajouter');
    await ajouter();
    await expect(dialogue).toBeHidden();
    await dire('liste');
    await trouverLaLigne(region, libelle);

    await dire('doublon');
    await ajouter();
    await expect(page.getByText(new RegExp(texte(donnees['refus']))).first()).toBeVisible();
    await dire('annuler');
    await dialogue.getByRole('button', { name: 'Annuler' }).click();
    await expect(dialogue).toBeHidden();

    await dire('desactiver');
    const ligne = await trouverLaLigne(region, libelle);
    await ligne.getByRole('button', { name: `Désactiver — ${libelle}` }).click();
    await expect(ligne.getByRole('button', { name: `Réactiver — ${libelle}` })).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-1.2-3', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'administration');
    await dire('ouvrir');
    await ouvrir(page, '/libelles-de-l-interface', 'Libellés de l’interface');
    const cle = texte(donnees['cle']);
    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });
    await dire('chercher');
    await page.getByLabel('Rechercher un libellé').fill(cle);
    await page.getByRole('button', { name: 'Rechercher', exact: true }).click();
    try {
      await dire('modifier');
      await page.getByRole('button', { name: `Modifier — ${cle} (Français)`, exact: true }).click();
      await page.getByLabel('Nouveau libellé (Français)').fill(texte(donnees['libelle']));
      await dire('enregistrer');
      await page.getByRole('button', { name: 'Enregistrer' }).click();
      await expect(navigation.getByRole('link', { name: texte(donnees['libelle']), exact: true })).toBeVisible();
      await dire('historique');
      await page.getByRole('button', { name: `Historique — ${cle}`, exact: true }).click();
      await expect(page.getByRole('listitem').filter({ hasText: `Français : « ${texte(donnees['libelle'])} »` }).first()).toBeVisible();
    } finally {
      await dire('revenir');
      const revenir = page.getByRole('button', { name: `Revenir au libellé livré — ${cle} (Français)`, exact: true });
      if (await revenir.isVisible()) await revenir.click();
    }
    await expect(navigation.getByRole('link', { name: texte(donnees['livre']), exact: true })).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-1.2-4', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'administration');
    await dire('ouvrir');
    await ouvrir(page, '/parametres', /Paramètres/);
    const parametre = texte(donnees['parametre']);
    const champ = page.getByRole('spinbutton', { name: new RegExp(`^${parametre.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')} — en vigueur`) });
    const enVigueur = (await champ.ariaSnapshot()).match(/en vigueur : (\S+?)"/)?.[1] ?? '';
    expect(enVigueur, 'la valeur en vigueur est lue').not.toBe('');
    await dire('saisir');
    await champ.scrollIntoViewIfNeeded();
    await champ.fill(texte(donnees['valeurInvalide']));
    let envois = 0;
    page.on('request', (r) => { if (r.method() === 'PUT' && r.url().includes('/parametres/')) envois++; });
    await dire('fixer');
    await page.getByRole('button', { name: `Fixer ${parametre}` }).click();
    const validite = await champ.evaluate((e) => ({ sous: (e as HTMLInputElement).validity.rangeUnderflow, message: (e as HTMLInputElement).validationMessage }));
    expect(validite.sous, 'la valeur est sous le minimum').toBe(true);
    expect(validite.message, 'le navigateur dit quoi corriger').not.toBe('');
    expect(envois, 'aucune valeur hors bornes ne part au serveur').toBe(0);
    await dire('recharger');
    await page.reload();
    const relu = page.getByRole('spinbutton', { name: `${parametre} — en vigueur : ${enVigueur}`, exact: true });
    await expect(relu).toBeVisible();
    await relu.scrollIntoViewIfNeeded();
  });

  casOvh(DONNEES, 'OVH-1.2-5', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'intervenante');
    await dire('accueil');
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
    await dire('tenter');
    await page.goto(texte(donnees['chemin']));
    await dire('refus');
    await expect(page).not.toHaveURL(new RegExp(`${texte(donnees['chemin'])}$`));
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  });

  casOvh(DONNEES, 'OVH-1.3-1', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'administration');
    await dire('ouvrir');
    await ouvrir(page, '/parametres-locaux', /Paramètres/);
    const region = page.getByRole('region', { name: texte(donnees['parametre']) });
    await dire('regle');
    await region.scrollIntoViewIfNeeded();
    await dire('etablissement');
    await expect(region).toContainText('Établissement');
    await dire('territoire');
    await expect(region).toContainText(texte(donnees['territoire']));
    await region.getByText(texte(donnees['territoire'])).first().scrollIntoViewIfNeeded();
    await dire('unite');
    await expect(region).toContainText(texte(donnees['unite']));
    await region.getByText(texte(donnees['unite'])).first().scrollIntoViewIfNeeded();
    await dire('provenance');
    await expect(region).toContainText(/défaut du module|valeur de l’établissement|fixée pour/);
  });

  casOvh(DONNEES, 'OVH-1.3-2', async ({ page, donnees, dire }) => {
    await seConnecter(page, 'administration');
    await dire('ouvrir');
    await ouvrir(page, '/parametres-locaux', /Paramètres/);
    const region = page.getByRole('region', { name: texte(donnees['parametre']) });
    const unite = texte(donnees['unite']);
    const modifier = region.getByRole('button', { name: `Modifier la valeur pour ${unite}` });
    try {
      await dire('modifier');
      await modifier.click();
      await dire('saisir');
      await region.getByLabel(new RegExp(`Valeur pour ${unite}`)).fill(texte(donnees['valeur']));
      await dire('enregistrer');
      await region.getByRole('button', { name: 'Enregistrer la valeur' }).click();
      await expect(region.getByText('fixée pour l’unité').first()).toBeVisible();
    } finally {
      await dire('revenir');
      await modifier.click();
      await region.getByRole('button', { name: 'Revenir à la valeur héritée' }).click();
    }
    await dire('historique');
    await expect(region.getByText(new RegExp(`Historique de ${unite}`))).toBeVisible();
  });
});
