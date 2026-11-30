import { ContexteUtilisateur, Role } from './contexte-utilisateur';

/**
 * Actes de soin sur le dossier d'un usager, et la permission qui en décide (FONC-T01, ADR-0007).
 *
 * <p>Recopiées de `AccesAuDossier.Action` côté serveur : un rôle personnalisé qui porte la
 * permission se voit offrir le geste, un rôle de départ dont l'établissement l'a retirée ne le voit
 * plus. La portée d'équipe, elle, ne se lit qu'au serveur, qui refuse en disant « vos équipes ».
 */
export const PERMISSIONS_DES_ACTES = {
  ecrireAuDossier: 'communication.messages.ecrire-au-dossier',
  participerAUnAppel: 'communication.appels.participer',
  saisirPourAutrui: 'telesurveillance.mesures.saisir-pour-autrui',
  demanderUneSynthese: 'telesurveillance.interpretations.demander',
} as const;

export type ActeDeSoin = keyof typeof PERMISSIONS_DES_ACTES;

/** Seul rôle de départ dont le modèle porte les actes de soin. */
const ROLE_DE_DEPART: Role = 'ROLE_TS_INTERVENANT';

/**
 * Ceux qui écrivent et appellent à leur propre titre — l'usager lui-même, le proche ou le milieu de
 * vie consentis — et non par la permission : le serveur les admet par identité ou consentement.
 */
const AU_DOMICILE: readonly Role[] = ['ROLE_TS_USAGER', 'ROLE_TS_PROCHE', 'ROLE_TS_MILIEU_VIE'];

/** Le professionnel accomplit-il cet acte sur le dossier d'autrui ? */
export function peutAccomplirLActe(contexte: ContexteUtilisateur, acte: ActeDeSoin): boolean {
  return contexte.possedeLaPermission(PERMISSIONS_DES_ACTES[acte], ROLE_DE_DEPART);
}

/**
 * L'acte s'offre-t-il dans un écran partagé entre l'équipe et le domicile ? Le professionnel par sa
 * permission, l'usager et ses proches à leur propre titre.
 */
export function peutAccomplirAuDossier(contexte: ContexteUtilisateur, acte: ActeDeSoin): boolean {
  return contexte.possedeUnDes(...AU_DOMICILE) || peutAccomplirLActe(contexte, acte);
}
