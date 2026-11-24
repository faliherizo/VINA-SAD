package ca.vinaitsolution.telesoin.domain.chronologie;

/**
 * La forme sous laquelle le dossier d'un usager est exporté (critères 3.8 et 22.2 du Devis, ADR-0054, ADR-0088).
 *
 * <p>Une valeur par producteur codé, non une liste de l'établissement : chaque format est réalisé par un
 * adaptateur derrière le même port, {@link ProducteurDuPaquetDuDossier}. Le format d'archivage attendu par
 * l'établissement n'est pas confirmé (question 3.8 : PDF/A, FHIR ou CDA) : aucun des deux ne prétend l'être.
 */
public enum FormatDuDossierExporte {
    ARCHIVE("Archive ZIP : document PDF lisible, JSON par rubrique, manifeste", "application/zip"),
    FHIR_R4("FHIR R4 : Bundle de type document, en JSON", "application/fhir+json");

    private final String libelle;
    private final String typeDeMedia;

    FormatDuDossierExporte(String libelle, String typeDeMedia) {
        this.libelle = libelle;
        this.typeDeMedia = typeDeMedia;
    }

    public String libelle() {
        return libelle;
    }

    /** Le type de média du fichier produit, tel que la réponse HTTP l'annonce. */
    public String typeDeMedia() {
        return typeDeMedia;
    }
}
