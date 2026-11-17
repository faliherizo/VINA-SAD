package ca.vinaitsolution.telesoin.domain.sante;

/** Nature de la rencontre consignée. */
public enum TypeDeConsultation {
    TELECONSULTATION("Téléconsultation"),
    APPEL_DE_SUIVI("Appel de suivi"),
    VISITE_A_DOMICILE("Visite à domicile"),
    CONSULTATION_EN_ETABLISSEMENT("Consultation en établissement"),
    APPEL_URGENT("Appel urgent");

    private final String libelle;

    TypeDeConsultation(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
