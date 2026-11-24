package ca.vinaitsolution.telesoin.domain.conservation;

/**
 * La forme du paquet d'archive d'un dossier (ADR-0092) : l'un des formats de l'export du dossier (ADR-0088), que la
 * configuration choisit. La conservation, module du socle, les nomme ici sans dépendre du module qui les produit.
 */
public enum FormatDuPaquetDArchive {

    ARCHIVE("Archive ZIP : document PDF lisible, JSON par rubrique, manifeste", "application/zip"),
    FHIR_R4("FHIR R4 : Bundle de type document, en JSON", "application/fhir+json");

    private final String libelle;
    private final String typeDeMedia;

    FormatDuPaquetDArchive(String libelle, String typeDeMedia) {
        this.libelle = libelle;
        this.typeDeMedia = typeDeMedia;
    }

    public String libelle() {
        return libelle;
    }

    /** Le type de média du paquet en clair, tel que le téléchargement l'annonce. */
    public String typeDeMedia() {
        return typeDeMedia;
    }
}
