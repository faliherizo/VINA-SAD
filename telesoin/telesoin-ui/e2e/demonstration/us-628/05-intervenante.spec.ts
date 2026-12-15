import { ACCUEIL } from './intervenante/accueil';
import { DEMANDES } from './intervenante/demandes';
import { DOSSIER_DE_L_USAGERE } from './intervenante/dossier';
import { ECHANGES } from './intervenante/echanges';
import { MOBILE } from './intervenante/mobile';
import { NOTES } from './intervenante/notes';
import { PLANS_DE_L_USAGERE } from './intervenante/plans';
import { SERVICES_RENDUS } from './intervenante/services';
import { SUIVI } from './intervenante/suivi';
import { filmerLeProfil } from './moteur/tournage';

/** Acte 5 — la journée de l'infirmière Julie Tremblay (`profil-intervenante.md`), un module par thème. */
filmerLeProfil('intervenante', 'Infirmière de soutien à domicile', {
  ...ACCUEIL,
  ...DEMANDES,
  ...DOSSIER_DE_L_USAGERE,
  ...NOTES,
  ...PLANS_DE_L_USAGERE,
  ...SUIVI,
  ...SERVICES_RENDUS,
  ...ECHANGES,
  ...MOBILE,
});
