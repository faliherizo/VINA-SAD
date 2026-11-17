package ca.vinaitsolution.telesoin.domain.sante;

/**
 * Degré d'urgence retenu à l'issue d'une consultation.
 *
 * <p>Distinct de {@code NiveauAlerte} : une alerte est produite par une règle sur un seuil, ce
 * niveau-ci est le <strong>jugement d'une personne</strong>. Les confondre ferait entrer dans la file
 * d'alertes des conclusions cliniques qu'aucune règle n'a produites, et personne ne saurait plus, en
 * regardant la file, ce qui vient d'un seuil et ce qui vient d'un soignant.
 */
public enum NiveauDUrgence {
    AUCUNE_URGENCE(0, "Aucune urgence"),
    SURVEILLANCE(1, "À surveiller"),
    CONSULTATION_SOUS_24H(2, "Consultation dans les 24 heures"),
    CONSULTATION_IMMEDIATE(3, "Consultation immédiate"),
    URGENCE_VITALE(4, "Urgence vitale");

    private final int gravite;
    private final String libelle;

    NiveauDUrgence(int gravite, String libelle) {
        this.gravite = gravite;
        this.libelle = libelle;
    }

    public int gravite() {
        return gravite;
    }

    public String libelle() {
        return libelle;
    }

    /**
     * Ce niveau exige-t-il qu'une suite soit décidée ?
     *
     * <p>Conclure « consultation immédiate » et laisser la case « suite » vide produit une
     * consultation qui alarme sans rien engager — le pire des deux mondes.
     */
    public boolean exigeUneSuite() {
        return gravite >= CONSULTATION_SOUS_24H.gravite;
    }
}
