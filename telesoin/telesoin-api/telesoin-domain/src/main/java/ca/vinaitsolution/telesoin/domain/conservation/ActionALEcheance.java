package ca.vinaitsolution.telesoin.domain.conservation;

/**
 * Ce que dit une version du calendrier à l'échéance (Devis 16.19, ADR-0091, ADR-0092) : détruire, comme
 * jusqu'ici, ou archiver — la conservation semi-active, où le dossier est scellé dans un paquet d'archive et
 * ne se lit plus qu'en lecture seule.
 *
 * <p>L'archivage ne vise que le dossier entier d'un usager : c'est l'unité que le paquet scellé emporte et que
 * la garde de lecture seule protège; ni le journal ni une catégorie de pièces ne s'archivent.
 */
public enum ActionALEcheance {

    DETRUIRE("Détruire"),
    ARCHIVER("Archiver (conservation semi-active)");

    private final String libelle;

    ActionALEcheance(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
