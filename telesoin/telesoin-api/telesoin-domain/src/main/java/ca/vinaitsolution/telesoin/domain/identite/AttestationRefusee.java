package ca.vinaitsolution.telesoin.domain.identite;

/**
 * Le fournisseur n'a pas produit d'attestation recevable (devis 18.12, 18.13).
 *
 * <p>Le motif est destiné au journal de sécurité, jamais à l'écran : dire à qui essaie que la
 * signature était fausse mais l'émetteur juste l'aiderait à corriger sa contrefaçon.
 */
public class AttestationRefusee extends RuntimeException {

    /** Pourquoi le jeton ou l'échange a été refusé. */
    public enum Motif {
        FOURNISSEUR_INJOIGNABLE,
        DECOUVERTE_INVALIDE,
        SECRET_INDISPONIBLE,
        CERTIFICAT_ILLISIBLE,
        ECHANGE_REFUSE,
        JETON_ABSENT,
        JETON_ILLISIBLE,
        ALGORITHME_REFUSE,
        CLEF_INCONNUE,
        SIGNATURE_INVALIDE,
        EMETTEUR_ERRONE,
        LOCATAIRE_ERRONE,
        AUDIENCE_ERRONEE,
        JETON_EXPIRE,
        JETON_PREMATURE,
        NONCE_ERRONE,
        IDENTIFIANT_ABSENT,
        SUJET_ABSENT,
        MFA_NON_ATTESTEE,
        AUTHENTIFICATION_ANCIENNE
    }

    private final Motif motif;

    public AttestationRefusee(Motif motif) {
        super("Attestation d'identité refusée : " + motif);
        this.motif = motif;
    }

    public Motif motif() {
        return motif;
    }
}
