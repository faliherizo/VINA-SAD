import { test } from '@playwright/test';

import type { Role } from '../../ovh/librairie/ovh';
import { enCoulisses } from './moteur/coulisses';

/**
 * Hors champ, une fois avant le tournage : chaque compte de démonstration se donne un nom d'affichage et une
 * profession, comme le ferait toute personne à sa première connexion. Sans cela, la personne suivie lirait « inf.tremblay »
 * au bas d'un message. Noms fictifs, ceux que la narration emploie.
 */
const PROFILS: readonly { readonly role: Role; readonly nom: string; readonly profession: string }[] = [
  { role: 'intervenante', nom: 'Julie Tremblay', profession: 'INFIRMIERE' },
  { role: 'pilote', nom: 'Docteur Gagnon', profession: 'MEDECIN' },
  { role: 'usagere', nom: 'Louise Tremblay', profession: 'USAGER' },
  { role: 'proche', nom: 'Marc Tremblay', profession: 'PROCHE_AIDANT' },
];

for (const { role, nom, profession } of PROFILS) {
  test(`préparation — ${nom}`, async () => {
    await enCoulisses(role, async ({ ecrire, valeur }) => {
      await ecrire('/api/profils/moi', { nomAffichage: nom, profession: await valeur('profession', profession), precision: null }, 'put');
    });
  });
}
