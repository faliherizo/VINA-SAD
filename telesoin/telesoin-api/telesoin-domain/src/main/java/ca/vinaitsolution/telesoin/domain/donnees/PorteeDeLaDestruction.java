package ca.vinaitsolution.telesoin.domain.donnees;

/**
 * Ce qu'une instruction de destruction vise (Contrat 10.23.06).
 *
 * <p>Deux cas, ceux du contrat : en cours d'exécution, l'organisme peut exiger la destruction de
 * « certains » renseignements — ici, ceux d'un usager (10.23.06 a); au terme du contrat, le
 * fournisseur ne conserve « aucun » renseignement — tout l'établissement (10.23.06 b).
 */
public enum PorteeDeLaDestruction {
    USAGER,
    ETABLISSEMENT,
    /**
     * Certaines pièces jointes du dossier d'un usager, et elles seules (Devis 16.19, ADR-0091) : l'épuration
     * selon le calendrier de conservation, approuvée par l'établissement, en nomme chacune.
     */
    PIECES_JOINTES
}
