import { filmerLeProfil } from './moteur/tournage';
import { ICLSC } from './systemes/iclsc';
import { RESEAU_DE_SANTE } from './systemes/reseau-de-sante';
import { SERVICES_EXTERNES } from './systemes/services-externes';
import { SIGNATURE } from './systemes/signature';

/**
 * Acte 13 — les systèmes externes simulés et la signature électronique (`profil-systemes-externes.md`). Exige la pile de
 * tournage montée avec TELESOIN_TOURNAGE_SYSTEMES=oui.
 */
filmerLeProfil('systemes-externes', 'Les systèmes externes, simulés', { ...ICLSC, ...RESEAU_DE_SANTE, ...SIGNATURE, ...SERVICES_EXTERNES });
