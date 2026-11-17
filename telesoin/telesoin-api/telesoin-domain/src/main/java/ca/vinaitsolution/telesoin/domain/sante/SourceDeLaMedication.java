package ca.vinaitsolution.telesoin.domain.sante;

/**
 * D'où vient l'information sur un médicament.
 *
 * <p>La distinction n'est pas administrative : elle porte le <strong>degré de confiance</strong>.
 * Tenir pour prescrit ce que la personne a déclaré de mémoire ferait conclure à une non-observance
 * là où il n'y a qu'un souvenir approximatif — et l'inverse ferait chercher une ordonnance qui
 * n'existe pas.
 */
public enum SourceDeLaMedication {
    PRESCRIPTION("Prescription", true),
    DECLARATION_USAGER("Déclaré par la personne", false),
    RELEVE_PHARMACIE("Relevé de pharmacie", false);

    private final String libelle;
    private final boolean exigeUnPrescripteur;

    SourceDeLaMedication(String libelle, boolean exigeUnPrescripteur) {
        this.libelle = libelle;
        this.exigeUnPrescripteur = exigeUnPrescripteur;
    }

    public String libelle() {
        return libelle;
    }

    /**
     * Le prescripteur est-il exigé ?
     *
     * <p>Exigé pour une prescription, et <strong>refusé autrement</strong> : un prescripteur inscrit
     * sur une ligne déclarée par l'usager lui donnerait l'apparence d'une ordonnance.
     */
    public boolean exigeUnPrescripteur() {
        return exigeUnPrescripteur;
    }
}
