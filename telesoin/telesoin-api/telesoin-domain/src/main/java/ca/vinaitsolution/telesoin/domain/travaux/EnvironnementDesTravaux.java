package ca.vinaitsolution.telesoin.domain.travaux;

/**
 * Devis 14.8 (ADR-0187) — l'environnement que des travaux planifiés touchent, et le préavis qu'il exige : 20 jours
 * ouvrables pour l'environnement d'essai et de formation, 30 pour la production.
 *
 * <p>Le Devis regroupe le test et la formation sous un même préavis; la plateforme fait de même, plutôt que de
 * distinguer deux natures que l'organisme ne distingue pas.
 */
public enum EnvironnementDesTravaux {
    ESSAI_ET_FORMATION(20),
    PRODUCTION(30);

    private final int joursOuvrablesDePreavis;

    EnvironnementDesTravaux(int joursOuvrablesDePreavis) {
        this.joursOuvrablesDePreavis = joursOuvrablesDePreavis;
    }

    public int joursOuvrablesDePreavis() {
        return joursOuvrablesDePreavis;
    }

    /** L'environnement servi par une instance, selon qu'elle se déclare de production ou non. */
    public static EnvironnementDesTravaux servi(boolean instanceDeProduction) {
        return instanceDeProduction ? PRODUCTION : ESSAI_ET_FORMATION;
    }
}
