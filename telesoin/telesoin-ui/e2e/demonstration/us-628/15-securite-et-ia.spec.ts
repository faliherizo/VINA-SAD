import { filmerLeProfil } from './moteur/tournage';
import { ASSISTANT_IA } from './securite/ia';
import { COMPTE_PROTEGE } from './securite/compte';
import { HORODATAGE } from './securite/vina-time';

/**
 * Acte 15 — la sécurité du compte, VINA Time et l'assistant d'intelligence artificielle (`profil-securite-et-ia.md`).
 * Exige la pile de tournage montée avec TELESOIN_TOURNAGE_SYSTEMES=oui et TELESOIN_TOURNAGE_ASSISTANT=oui.
 */
filmerLeProfil('securite-et-ia', 'Sécurité du compte, VINA Time et IA', { ...COMPTE_PROTEGE, ...HORODATAGE, ...ASSISTANT_IA });
