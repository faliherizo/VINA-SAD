package ca.vinaitsolution.telesoin.domain.conservation;

/**
 * Où va le paquet d'archive d'un dossier (critère 3.8, ADR-0138) : un réglage de l'établissement, inscrit au
 * manifeste du paquet et à l'archivage.
 *
 * <p>Le paquet est toujours scellé et rangé d'abord à l'entrepôt de documents de la plateforme (ADR-0092), d'où il
 * se relit et se télécharge; le lieu dit sa destination de conservation. L'entrepôt d'archives dédié (conteneur à
 * verrou d'immuabilité, dépôt S3 à verrou d'objet) se déclare, mais n'est pas branché à cette installation : le
 * compte de stockage réel et sa politique d'immuabilité restent à souscrire (ADR-0133), et l'archivage vers lui est
 * refusé plutôt que prétendu.
 */
public enum LieuDArchivage {

    ENTREPOT_DE_LA_PLATEFORME("Entrepôt de documents de la plateforme, chiffré par la clé de l'établissement", false,
            true),
    ENTREPOT_D_ARCHIVES_DEDIE("Entrepôt d'archives dédié, à verrou d'immuabilité", true, false),
    REMISE_HORS_PLATEFORME("Remise hors de la plateforme (versement à un service d'archives)", true, true);

    private final String libelle;
    private final boolean exigeUneDestination;
    private final boolean estBranche;

    LieuDArchivage(String libelle, boolean exigeUneDestination, boolean estBranche) {
        this.libelle = libelle;
        this.exigeUneDestination = exigeUneDestination;
        this.estBranche = estBranche;
    }

    public String libelle() {
        return libelle;
    }

    /** Vrai si le lieu se désigne : le conteneur dédié, ou à qui le paquet est remis. */
    public boolean exigeUneDestination() {
        return exigeUneDestination;
    }

    /** Vrai si la plateforme sait y conduire le paquet aujourd'hui. */
    public boolean estBranche() {
        return estBranche;
    }
}
