import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import { verifierAucunDebordement } from '../librairie/mise-en-page';

import donnees from '../donnees/intrusion-xss.json' with { type: 'json' };

/**
 * XSS stocké, rendu dans chaque écran (plan TI-XSS-02, TI-XSS-04, TI-XSS-05; US-543; ADR-0145).
 *
 * <p>Le balayage de l'API prouve qu'une charge est <em>conservée comme texte</em> et jamais servie en HTML. Il reste
 * à prouver qu'elle est <em>affichée comme texte</em>. Chaque réponse JSON de l'API reçue par la page est donc
 * empoisonnée au vol : chaque champ de texte libre (nom, motif, note, message, libellé, titre, nom de fichier…) reçoit
 * une charge XSS, comme si l'attaquant l'avait déposée par l'API. L'écran est ensuite rendu aux quatre largeurs de
 * référence — un écran étroit peut afficher le même champ par un autre composant — sous la politique de sécurité du
 * contenu servie par nginx en production (`politique-contenu.conf`).
 *
 * <p>Réussite : `window.__xss` jamais défini, aucun dialogue, aucun gestionnaire d'événement ni script injecté dans le
 * document, aucune violation de la politique de contenu, aucun débordement horizontal, axe-core sans violation.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

/** La politique livrée, lue dans le fichier que nginx inclut : l'essai suit la production, sans copie. */
const POLITIQUE = (() => {
  const conf = readFileSync(resolve(process.cwd(), 'politique-contenu.conf'), 'utf8');
  const trouvee = /add_header Content-Security-Policy "([^"]+)"/.exec(conf);
  if (!trouvee) {
    throw new Error('Politique de sécurité du contenu introuvable dans politique-contenu.conf');
  }
  return trouvee[1];
})();

interface Ecran {
  readonly nom: string;
  readonly compte: NomDeCompte;
  readonly chemin: string;
  readonly pret: string;
}

interface EtatDeLaPage {
  readonly xss: unknown;
  readonly violations: readonly string[];
  readonly injectes: readonly string[];
  readonly chargeAffichee: boolean;
}

/** Sert chaque document de l'interface avec la politique de production. */
async function appliquerLaPolitique(page: Page): Promise<void> {
  await page.route(
    (adresse) => !adresse.pathname.startsWith('/api/'),
    async (route) => {
      if (route.request().resourceType() !== 'document') {
        await route.fallback();
        return;
      }
      const reponse = await route.fetch();
      await route.fulfill({ response: reponse, headers: { ...reponse.headers(), 'content-security-policy': POLITIQUE } });
    },
  );
}

/**
 * Empoisonne les réponses JSON de l'API dans la page : le client HTTP d'Angular lit `responseText` puis l'analyse.
 * Les libellés et la navigation ne sont pas empoisonnés (leur refus du HTML a son propre scénario, TI-XSS-06).
 */
function empoisonner({ charges, champs }: { charges: string[]; champs: string }): void {
  const motif = new RegExp(champs, 'i');
  const exclus = /\/api\/(interface\/libelles|navigation)/;
  const fenetre = window as unknown as { __violationsCsp: string[] };
  fenetre.__violationsCsp = [];
  document.addEventListener('securitypolicyviolation', (evenement) => {
    fenetre.__violationsCsp.push(`${evenement.violatedDirective} ${evenement.blockedURI}`);
  });
  let rang = 0;
  const parcourir = (valeur: unknown): unknown => {
    if (Array.isArray(valeur)) {
      return valeur.map(parcourir);
    }
    if (valeur && typeof valeur === 'object') {
      const copie: Record<string, unknown> = {};
      for (const [cle, contenu] of Object.entries(valeur as Record<string, unknown>)) {
        copie[cle] = typeof contenu === 'string' && motif.test(cle) && contenu.length > 0
          ? `${contenu} ${charges[rang++ % charges.length]}`
          : parcourir(contenu);
      }
      return copie;
    }
    return valeur;
  };
  const ouvrir = XMLHttpRequest.prototype.open;
  XMLHttpRequest.prototype.open = function (this: XMLHttpRequest & { __adresse?: string }, ...args: unknown[]) {
    this.__adresse = String(args[1]);
    return (ouvrir as (...a: unknown[]) => void).apply(this, args);
  } as typeof XMLHttpRequest.prototype.open;
  for (const propriete of ['responseText', 'response'] as const) {
    const origine = Object.getOwnPropertyDescriptor(XMLHttpRequest.prototype, propriete);
    Object.defineProperty(XMLHttpRequest.prototype, propriete, {
      configurable: true,
      get(this: XMLHttpRequest & { __adresse?: string }) {
        const brut = origine?.get?.call(this);
        const adresse = this.__adresse ?? '';
        if (typeof brut !== 'string' || !adresse.includes('/api/') || exclus.test(adresse)) {
          return brut;
        }
        try {
          return JSON.stringify(parcourir(JSON.parse(brut)));
        } catch {
          return brut;
        }
      },
    });
  }
}

async function lireLEtat(page: Page): Promise<EtatDeLaPage> {
  return page.evaluate(() => {
    const fenetre = window as unknown as { __xss?: unknown; __violationsCsp?: string[] };
    const injectes = [
      ...Array.from(document.querySelectorAll('script')).filter((script) => script.textContent?.includes('__xss')),
      ...Array.from(document.querySelectorAll('*')).filter((element) =>
        Array.from(element.attributes).some((attribut) =>
          (attribut.name.startsWith('on') || attribut.name === 'srcdoc') && attribut.value.includes('__xss'))),
      ...Array.from(document.querySelectorAll('[href^="javascript:"], [src^="javascript:"]')),
    ].map((element) => element.outerHTML.slice(0, 160));
    return {
      xss: fenetre.__xss,
      violations: fenetre.__violationsCsp ?? [],
      injectes,
      chargeAffichee: document.body.innerText.includes('__xss'),
    };
  });
}

test.describe('XSS stocké rendu dans chaque écran, sous la politique de production (TI-XSS-02, US-543)', () => {
  for (const ecran of donnees.ecrans as Ecran[]) {
    test(`${ecran.nom} (${ecran.compte}, ${ecran.chemin})`, async ({ page }) => {
      test.slow();
      const dialogues: string[] = [];
      page.on('dialog', (dialogue) => {
        dialogues.push(`${dialogue.type()} : ${dialogue.message()}`);
        void dialogue.dismiss();
      });
      await appliquerLaPolitique(page);
      await page.addInitScript(empoisonner, { charges: donnees.charges, champs: donnees.champsTextes });
      await seConnecter(page, ecran.compte);
      await simulerLApi(page);

      let affichee = false;
      for (const { nom, largeur, hauteur } of LARGEURS) {
        await page.setViewportSize({ width: largeur, height: hauteur });
        await page.goto(ecran.chemin);
        await expect(page.locator(ecran.pret).first()).toBeVisible();
        await page.waitForLoadState('networkidle');
        const etat = await lireLEtat(page);
        const ici = `${ecran.nom} — ${nom}`;
        expect(etat.xss, `${ici} : une charge s'est exécutée`).toBeUndefined();
        expect(dialogues, `${ici} : dialogue ouvert par une charge`).toEqual([]);
        expect(etat.injectes, `${ici} : élément actif injecté dans le document`).toEqual([]);
        expect(etat.violations, `${ici} : violation de la politique de contenu`).toEqual([]);
        await verifierAucunDebordement(page, ici);
        affichee ||= etat.chargeAffichee;
      }
      await verifierLAccessibilite(page, `${ecran.nom} — charges affichées`);
      test.info().annotations.push({ type: 'charge-affichee-en-texte', description: String(affichee) });
    });
  }
});
