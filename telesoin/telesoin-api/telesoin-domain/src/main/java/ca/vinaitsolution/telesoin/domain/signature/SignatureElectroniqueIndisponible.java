package ca.vinaitsolution.telesoin.domain.signature;

/**
 * Le fournisseur de signature électronique ne répond pas, ou refuse l'application (critère 4.8, ADR-0093). Aucun acte
 * n'est consigné sans son sceau : la personne réessaie, le point d'entrée répond 503.
 */
public class SignatureElectroniqueIndisponible extends RuntimeException {

    public SignatureElectroniqueIndisponible(String message) {
        super(message);
    }

    public SignatureElectroniqueIndisponible(String message, Throwable cause) {
        super(message, cause);
    }
}
