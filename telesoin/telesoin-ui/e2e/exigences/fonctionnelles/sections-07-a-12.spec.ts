import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { Locator, Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../../librairie/accessibilite';
import { simulerLApi } from '../../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../../librairie/connexion';
import { simulerLesCasFonctionnels } from '../../librairie/fonctionnelles-07-a-12-simulees';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
} from '../../librairie/mise-en-page';
import donnees from '../donnees/fonctionnelles-sections-07-a-12.json' with { type: 'json' };

/**
 * Exigences fonctionnelles des sections 7 à 12 du Devis, éprouvées une à une par leur comportement.
 *
 * <p>Les cas sont décrits dans `cas-sections-07-a-12.md`; leurs données et leurs étapes dans
 * `../donnees/fonctionnelles-sections-07-a-12.json`. Ce fichier n'est qu'un interprète : un `test` par cas, titré de
 * son identifiant, qui joue ses étapes. Chaque état nommé (`etat`) passe par axe-core (WCAG 2.2 AA, SGQRI 008 3.0)
 * et par les contrôles de mise en page — ni débordement, ni recouvrement — au portable et au téléphone.
 *
 * <p>Un cas non applicable ne joue rien à l'écran : il vérifie que la matrice nomme toujours ce qui reste. Le jour où
 * elle dira la fonction livrée, l'essai échouera, et le cas devra être écrit.
 */

type Statut = 'implementee' | 'partielle';

interface Cible {
  readonly role?: string;
  readonly nom?: string;
  readonly motif?: string;
  readonly exact?: boolean;
}

interface Etape extends Cible {
  readonly faire: string;
  readonly dans?: Cible;
  readonly champ?: string;
  readonly valeur?: string;
  readonly option?: string;
  readonly texte?: string;
  readonly attendu?: string | readonly string[];
  readonly attribut?: string;
  readonly nombre?: number;
  readonly premier?: boolean;
  readonly compte?: string;
  readonly chemin?: string;
  readonly methode?: string;
  readonly fichier?: string | { readonly nom: string; readonly type: string; readonly contenu: string };
}

interface Cas {
  readonly id: string;
  readonly critere: string;
  readonly titre: string;
  readonly compte?: string;
  readonly chemin?: string;
  readonly simulations?: readonly string[];
  readonly etapes?: readonly Etape[];
  readonly nonApplicable?: { readonly motif: string; readonly resteDansLaMatrice: string };
}

interface Critere {
  readonly id: string;
  readonly statut: Statut;
  readonly titre: string;
}

const CRITERES = donnees.criteres as readonly Critere[];
const CAS = donnees.cas as readonly Cas[];

const MATRICE = resolve(__dirname, '../../../../../docs/XX977349-261102/analyse/01_analyse/10_exigences_du_devis.md');
const DESCRIPTION_DES_CAS = resolve(__dirname, 'cas-sections-07-a-12.md');
const SYMBOLES: Record<string, Statut> = { '✅': 'implementee', '🟡': 'partielle' };

const LARGEURS = [
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
] as const;

/** Première ligne de chaque critère 7.x à 12.x : la matrice en reprend certains plus bas, dans ses récapitulatifs. */
function lignesDeLaMatrice(): Map<string, { statut: string; reste: string }> {
  const lignes = new Map<string, { statut: string; reste: string }>();
  for (const ligne of readFileSync(MATRICE, 'utf-8').split('\n')) {
    const colonnes = ligne.split('|').map((colonne) => colonne.trim());
    const id = colonnes[1] ?? '';
    const section = Number(id.split('.')[0]);
    if (/^\d+\.\d+$/.test(id) && section >= 7 && section <= 12 && !lignes.has(id)) {
      lignes.set(id, { statut: colonnes[4] ?? '', reste: colonnes[6] ?? '' });
    }
  }
  return lignes;
}

function nomAccessible(cible: Cible): string | RegExp | undefined {
  return cible.motif ? new RegExp(cible.motif) : cible.nom;
}

function parRole(racine: Page | Locator, cible: Cible): Locator {
  return racine.getByRole((cible.role ?? 'button') as Parameters<Page['getByRole']>[0],
    { name: nomAccessible(cible), exact: cible.exact });
}

function racineDe(page: Page, etape: Etape): Page | Locator {
  return etape.dans ? parRole(page, etape.dans).first() : page;
}

function champ(page: Page, etape: Etape): Locator {
  const libelle = etape.motif ? new RegExp(etape.motif) : (etape.champ ?? '');
  const trouve = racineDe(page, etape).getByLabel(libelle, { exact: etape.exact });
  return etape.premier ? trouve.first() : trouve;
}

function element(page: Page, etape: Etape): Locator {
  const trouve = parRole(racineDe(page, etape), etape);
  return etape.premier ? trouve.first() : trouve;
}

/** Les messages de la coquille peuvent recouvrir un bouton : on les ferme avant d'agir ou de mesurer. */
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
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

/** Un refus du serveur paraît aux « Messages » de la coquille, un refus de l'écran dans son propre `alert`. */
function refus(page: Page, texte: string): Locator {
  return page.getByRole('alert').filter({ hasText: texte })
    .or(page.getByRole('region', { name: 'Messages' }).filter({ hasText: texte })).first();
}

async function jouer(page: Page, cas: Cas, etape: Etape, requetes: readonly string[]): Promise<void> {
  const texte = etape.texte ?? '';
  switch (etape.faire) {
    case 'cliquer':
      await element(page, etape).click();
      return;
    case 'cliquerTexte':
      await racineDe(page, etape).getByText(texte, { exact: true }).click();
      return;
    case 'remplir':
      await champ(page, etape).fill(etape.valeur ?? '');
      return;
    case 'choisir':
      await champ(page, etape).selectOption(etape.option !== undefined ? { label: etape.option } : (etape.valeur ?? ''));
      return;
    case 'cocher':
      await (etape.champ || etape.motif ? champ(page, etape) : element(page, { ...etape, role: 'checkbox' })).check();
      return;
    case 'decocher':
      await (etape.champ || etape.motif ? champ(page, etape) : element(page, { ...etape, role: 'checkbox' })).uncheck();
      return;
    case 'deposer': {
      const fichier = etape.fichier as { nom: string; type: string; contenu: string };
      await champ(page, etape).setInputFiles({ name: fichier.nom, mimeType: fichier.type, buffer: Buffer.from(fichier.contenu) });
      return;
    }
    case 'voir':
      if (etape.dans) {
        await expect(parRole(page, etape.dans).first()).toContainText(texte);
      } else {
        await expect(page.getByText(texte, { exact: false }).first()).toBeVisible();
      }
      return;
    case 'nePasVoir':
      if (etape.role || etape.nom || etape.motif) {
        await expect(element(page, etape)).toHaveCount(0);
      } else if (etape.dans) {
        await expect(parRole(page, etape.dans).first()).not.toContainText(texte);
      } else {
        await expect(page.getByText(texte, { exact: false })).toHaveCount(0);
      }
      return;
    case 'element':
      await expect(element(page, etape).first()).toBeVisible();
      return;
    case 'champVisible':
      await expect(champ(page, etape)).toBeVisible();
      return;
    case 'champAbsent':
      await expect(champ(page, etape)).toHaveCount(0);
      return;
    case 'titre':
      await expect(page.getByRole('heading', { name: texte })).toBeVisible();
      return;
    case 'refus':
      await expect(refus(page, texte)).toBeVisible();
      return;
    case 'ecranRefuse':
      await expect(page).toHaveURL(/\/accueil$/);
      await expect(refus(page, 'Écran non accessible')).toBeVisible();
      return;
    case 'valeur':
      await expect(champ(page, etape)).toHaveValue(String(etape.attendu ?? ''));
      return;
    case 'options':
      await expect(champ(page, etape).locator('option')).toHaveText([...(etape.attendu as readonly string[])]);
      return;
    case 'attribut':
      await expect(element(page, etape).first()).toHaveAttribute(etape.attribut ?? '', new RegExp(String(etape.attendu)));
      return;
    case 'desactive':
      await expect(element(page, etape).first()).toBeDisabled();
      return;
    case 'focus':
      await expect(element(page, etape).first()).toBeFocused();
      return;
    case 'lignes':
      await expect(racineDe(page, etape).locator('tbody tr')).toHaveCount(etape.nombre ?? 0);
      return;
    case 'premiereLigne':
      await expect(racineDe(page, etape).locator('tbody tr').first()).toContainText(texte);
      return;
    case 'telecharger': {
      const telechargement = page.waitForEvent('download');
      await element(page, etape).click();
      expect((await telechargement).suggestedFilename()).toBe(etape.fichier);
      return;
    }
    case 'requete': {
      const attendue = new RegExp(`^${etape.methode ?? 'GET'} ${etape.motif}`);
      await expect.poll(() => requetes.some((requete) => attendue.test(requete)), {
        message: `${cas.id} : requête ${attendue} émise`,
      }).toBe(true);
      return;
    }
    case 'seConnecter':
      await seConnecter(page, etape.compte as NomDeCompte);
      await page.goto(etape.chemin ?? '/');
      return;
    case 'aller':
      await page.goto(etape.chemin ?? '/');
      return;
    case 'fermerLesMessages':
      await fermerLesMessages(page);
      return;
    case 'etat':
      await verifierLEtat(page, `${cas.id} — ${texte}`);
      return;
    default:
      throw new Error(`${cas.id} : étape inconnue « ${etape.faire} ».`);
  }
}

test.describe('Exigences fonctionnelles du Devis, sections 7 à 12', () => {
  test('chaque critère 7.x à 12.x a ses cas, au statut de la matrice, et le .md les décrit tous', () => {
    const matrice = lignesDeLaMatrice();
    expect([...matrice.keys()].sort()).toEqual(CRITERES.map((critere) => critere.id).sort());
    for (const critere of CRITERES) {
      const symbole = Object.keys(SYMBOLES).find((cle) => matrice.get(critere.id)!.statut.startsWith(cle));
      expect(symbole && SYMBOLES[symbole], `${critere.id} : statut de la matrice`).toBe(critere.statut);
      const applicables = CAS.filter((cas) => cas.critere === critere.id && !cas.nonApplicable);
      expect(applicables.length, `${critere.id} : au moins deux cas qui l'exercent`).toBeGreaterThanOrEqual(2);
    }

    const decrits = [...readFileSync(DESCRIPTION_DES_CAS, 'utf-8').matchAll(/^\| (EF-\d+\.\d+-\d+) \|/gm)].map((m) => m[1]);
    expect(decrits.sort()).toEqual(CAS.map((cas) => cas.id).sort());
    for (const cas of CAS) {
      expect(cas.id.startsWith(`EF-${cas.critere}-`), `${cas.id} : identifiant du critère ${cas.critere}`).toBe(true);
    }
  });

  for (const cas of CAS) {
    if (cas.nonApplicable) {
      test(`${cas.id} — ${cas.titre} [non applicable : ${cas.nonApplicable.motif}]`, () => {
        const ligne = lignesDeLaMatrice().get(cas.critere);
        expect(ligne?.reste, `${cas.id} : la matrice nomme toujours ce reste`).toContain(cas.nonApplicable!.resteDansLaMatrice);
      });
      continue;
    }

    test(`${cas.id} — ${cas.titre}`, async ({ page }) => {
      test.slow();
      const requetes: string[] = [];
      page.on('request', (requete) => {
        const url = new URL(requete.url());
        if (url.pathname.startsWith('/api/')) {
          requetes.push(`${requete.method()} ${url.pathname}${url.search}`);
        }
      });

      await seConnecter(page, cas.compte as NomDeCompte);
      await simulerLApi(page);
      await simulerLesCasFonctionnels(page, cas.simulations ?? []);
      await page.goto(cas.chemin ?? '/');

      for (const etape of cas.etapes ?? []) {
        await test.step(`${etape.faire} ${etape.texte ?? etape.nom ?? etape.champ ?? etape.motif ?? etape.chemin ?? ''}`,
          () => jouer(page, cas, etape, requetes));
      }
    });
  }
});
