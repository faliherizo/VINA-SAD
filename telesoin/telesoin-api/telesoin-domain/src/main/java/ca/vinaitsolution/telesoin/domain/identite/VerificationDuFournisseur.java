package ca.vinaitsolution.telesoin.domain.identite;

/** Les vérifications de l'essai de connexion d'un fournisseur, à l'écran d'exploitation (ADR-0249). */
public enum VerificationDuFournisseur {
    /** La découverte répond et déclare l'émetteur configuré, à l'identique. */
    DECOUVERTE,
    /** Les clefs de signature sont publiées et lisibles. */
    CLEFS_PUBLIEES,
    /** L'émetteur découvert nomme le locataire Entra ID déclaré. */
    LOCATAIRE,
    /** Le secret, ou la clef privée et le certificat, sont fournis au serveur et lisibles. */
    IDENTIFIANTS_DU_CLIENT,
    /** Le certificat du client reste valable au-delà du préavis. */
    ECHEANCE_DU_CERTIFICAT
}
