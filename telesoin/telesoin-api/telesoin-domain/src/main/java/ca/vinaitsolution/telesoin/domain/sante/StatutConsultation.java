package ca.vinaitsolution.telesoin.domain.sante;

/** Où en est une consultation. */
public enum StatutConsultation {
    /** Consignée, pas encore conclue. L'écran la distingue visiblement des consultations closes. */
    EN_COURS("En cours"),
    /** Conclue : constat, niveau d'urgence et suite décidée. Elle ne se modifie plus. */
    CLOSE("Close"),
    /** Close puis corrigée par une consultation rectificative, qui fait foi à sa place. */
    RECTIFIEE("Rectifiée");

    private final String libelle;

    StatutConsultation(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
