package ca.vinaitsolution.telesoin.domain.sante;

/** Voie par laquelle le médicament est pris. */
public enum VoieDAdministration {
    ORALE("Voie orale"),
    SOUS_CUTANEE("Voie sous-cutanée"),
    INTRAMUSCULAIRE("Voie intramusculaire"),
    INTRAVEINEUSE("Voie intraveineuse"),
    INHALEE("Voie inhalée"),
    CUTANEE("Voie cutanée"),
    OPHTALMIQUE("Voie ophtalmique"),
    RECTALE("Voie rectale"),
    AUTRE("Autre voie");

    private final String libelle;

    VoieDAdministration(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
