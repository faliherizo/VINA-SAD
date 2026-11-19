package ca.vinaitsolution.telesoin.domain.identite;

/**
 * Protocole de fédération d'identité — port du domaine (devis 18.12; ADR-0025).
 *
 * <p>Il ne rend jamais un compte : il rend une <strong>identité attestée</strong>. C'est la
 * plateforme, et elle seule, qui décide si un compte y correspond, quels rôles il porte et de quel
 * établissement il relève. Laisser un fournisseur externe dicter les habilitations reviendrait à
 * confier le contrôle d'accès d'un dossier de santé à un annuaire.
 */
public interface ProtocoleDeFederation {

    /** Adresse vers laquelle envoyer la personne, porteuse de l'état, du nonce et du défi PKCE. */
    String adresseDAutorisation(ConfigurationDeFederation configuration, DemandeDeFederation demande);

    /**
     * Échange le code contre un jeton d'identité, et le valide entièrement.
     *
     * @throws AttestationRefusee si l'échange échoue ou si le jeton n'est pas recevable
     */
    IdentiteAttestee attester(ConfigurationDeFederation configuration, DemandeDeFederation demande, String code);
}
