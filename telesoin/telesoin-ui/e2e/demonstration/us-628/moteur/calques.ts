import { Page } from '@playwright/test';

/**
 * Les deux calques que le film ajoute à l'écran : le pointeur (un navigateur piloté n'en montre aucun) et le
 * carton-titre. Dessinés dans le navigateur, donc filmés à vitesse réelle, sans montage.
 */

/** Couleur réservée au repère de synchronisation : le montage la cherche dans l'image pour caler la voix. */
export const COULEUR_DU_REPERE = '#ff00ff';
export const COTE_DU_REPERE = 32;

const POINTEUR = 'film-pointeur';
const CARTON = 'film-carton';

/** Posé avant tout script de la page : le pointeur suit la souris d'un écran à l'autre. */
export async function poserLePointeur(page: Page): Promise<void> {
  await page.addInitScript((identifiant) => {
    const dessiner = (x: number, y: number): void => {
      let calque = document.getElementById(identifiant);
      if (!calque) {
        calque = document.createElement('div');
        calque.id = identifiant;
        calque.setAttribute('aria-hidden', 'true');
        Object.assign(calque.style, {
          position: 'fixed', width: '22px', height: '22px', borderRadius: '50%', border: '3px solid #ffffff',
          background: 'rgba(200, 30, 60, 0.85)', boxShadow: '0 0 0 2px rgba(60, 0, 20, 0.9)', pointerEvents: 'none',
          zIndex: '2147483646', transform: 'translate(-50%, -50%)',
        });
        document.documentElement.append(calque);
      }
      Object.assign(calque.style, { left: `${x}px`, top: `${y}px` });
    };
    document.addEventListener('mousemove', (geste) => dessiner(geste.clientX, geste.clientY), { capture: true, passive: true });
  }, POINTEUR);
}

/** axe-core analyse l'écran du produit, non les calques du film. */
export async function retirerLePointeur(page: Page): Promise<void> {
  await page.evaluate((identifiant) => document.getElementById(identifiant)?.remove(), POINTEUR);
}

export interface Carton {
  readonly titre: string;
  readonly profil: string;
  readonly id: string;
}

/** Montre le carton et rend l'instant (heure du poste) où il a été peint. */
export async function montrerLeCarton(page: Page, carton: Carton): Promise<number> {
  return page.evaluate(async ({ contenu, identifiant, couleur, cote }) => {
    const calque = document.createElement('div');
    calque.id = identifiant;
    calque.setAttribute('role', 'status');
    Object.assign(calque.style, {
      position: 'fixed', inset: '0', zIndex: '2147483647', display: 'flex', flexDirection: 'column',
      justifyContent: 'center', gap: '20px', padding: '8%', boxSizing: 'border-box',
      background: '#0b2f4a', color: '#ffffff', fontFamily: 'system-ui, sans-serif',
    });
    const repere = document.createElement('div');
    Object.assign(repere.style, { position: 'absolute', left: '0', top: '0', width: `${cote}px`, height: `${cote}px`, background: couleur });
    const ligne = (texte: string, taille: string, graisse: string): HTMLElement => {
      const paragraphe = document.createElement('p');
      paragraphe.textContent = texte;
      Object.assign(paragraphe.style, { margin: '0', fontSize: taille, fontWeight: graisse, lineHeight: '1.25' });
      return paragraphe;
    };
    calque.append(repere, ligne(contenu.profil, 'clamp(16px, 2.2vw, 26px)', '400'),
      ligne(contenu.titre, 'clamp(26px, 4vw, 50px)', '700'), ligne(contenu.id, 'clamp(14px, 1.6vw, 20px)', '400'));
    document.documentElement.append(calque);
    await new Promise<void>((peint) => requestAnimationFrame(() => requestAnimationFrame(() => peint())));
    return Date.now();
  }, { contenu: carton, identifiant: CARTON, couleur: COULEUR_DU_REPERE, cote: COTE_DU_REPERE });
}

export async function retirerLeCarton(page: Page): Promise<void> {
  await page.evaluate((identifiant) => document.getElementById(identifiant)?.remove(), CARTON);
}
