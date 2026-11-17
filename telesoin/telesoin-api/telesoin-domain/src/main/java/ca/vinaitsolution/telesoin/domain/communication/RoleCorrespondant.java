package ca.vinaitsolution.telesoin.domain.communication;

/**
 * À quel titre une personne figure parmi les correspondants d'un usager.
 *
 * <p>Le titre est affiché, et ce n'est pas décoratif : avant de lancer un appel, l'usager doit
 * savoir s'il s'adresse à son équipe de soins ou à son fils. Une liste de noms sans qualité conduit
 * à appeler la mauvaise personne — et, pour un usager âgé, à renoncer.
 */
public enum RoleCorrespondant {

    USAGER("Usager suivi"),
    EQUIPE_DE_SOINS("Équipe de soins"),
    PROCHE_AIDANT("Proche aidant"),
    MILIEU_DE_VIE("Personnel du milieu de vie");

    private final String libelle;

    RoleCorrespondant(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
