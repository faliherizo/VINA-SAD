package ca.vinaitsolution.telesoin.domain.identite;

/**
 * Comment la plateforme prouve son identité au fournisseur, à l'échange du code (RFC 6749 § 2.3; OpenID Connect Core
 * 1.0 § 9; ADR-0249).
 */
public enum MethodeDAuthentificationDuClient {

    /** {@code client_secret_post} : un secret partagé, désigné par sa référence ({@code env:NOM}). */
    SECRET_PARTAGE,

    /**
     * {@code private_key_jwt} (RFC 7523) : une assertion signée par la clef privée d'un certificat, gardée au coffre
     * (Azure Key Vault). Rien de réutilisable ne transite : l'assertion vaut pour un échange et quelques minutes.
     */
    CERTIFICAT
}
