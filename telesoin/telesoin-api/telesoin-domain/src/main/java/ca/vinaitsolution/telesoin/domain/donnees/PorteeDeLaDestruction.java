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
    ETABLISSEMENT
}
