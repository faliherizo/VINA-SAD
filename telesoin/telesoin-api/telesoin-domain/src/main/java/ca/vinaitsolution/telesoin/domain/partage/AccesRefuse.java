package ca.vinaitsolution.telesoin.domain.partage;

/** Accès refusé par le contrôle d'autorisation du domaine (refus par défaut). */
public class AccesRefuse extends RuntimeException {
    public AccesRefuse(String message) {
        super(message);
    }
}
