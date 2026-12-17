import TOURNAGE from '../../donnees/comptes-du-tournage.json' with { type: 'json' };

import type { RoleDuFilm } from './comptes';
import { enCoulisses } from './coulisses';

const ROLES = ['intervenante', 'collegue', 'usagere', 'proche'] as const satisfies readonly RoleDuFilm[];

/** Chacun a inscrit son nom à « Mon compte » : sans quoi l'application montre l'identifiant de son compte. */
export async function assurerLesNoms(): Promise<void> {
  for (const role of ROLES) {
    const { nom, metier } = TOURNAGE.profils[role];
    await enCoulisses(role, async ({ lire, ecrire, valeur }) => {
      if ((await lire<{ nomAffichage?: string }>('/api/profils/moi')).nomAffichage === nom) return;
      await ecrire('/api/profils/moi', { nomAffichage: nom, profession: await valeur('profession', metier), precision: null }, 'put');
    });
  }
}
