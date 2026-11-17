package ca.vinaitsolution.telesoin.domain.consentement;

/**
 * Qui bénéficie du consentement. La distinction n'est pas cosmétique : le personnel d'une ressource
 * intermédiaire ou d'une résidence privée pour aînés n'est ni employé de l'établissement ni
 * professionnel de la santé, et sa rotation est élevée — la traçabilité par catégorie d'utilisateur
 * est explicitement demandée à la section 10.5 de l'avis.
 */
public enum TypeBeneficiaire {
    PROCHE_AIDANT("Proche aidant"),
    PERSONNEL_MILIEU_VIE("Personnel d'une RI ou d'une RPA");

    private final String libelle;

    TypeBeneficiaire(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
