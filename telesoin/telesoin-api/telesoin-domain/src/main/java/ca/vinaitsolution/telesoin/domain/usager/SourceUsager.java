package ca.vinaitsolution.telesoin.domain.usager;

/**
 * D'où vient la fiche d'un usager.
 *
 * <p>Conservée parce qu'elle change ce qu'on peut en conclure. Une fiche rapatriée du dossier
 * clinique porte l'identité que l'Établissement tient pour vraie ; une fiche saisie à la main porte
 * ce qu'une personne a compris au téléphone, et une fiche importée d'un fichier porte ce qu'un
 * tableur contenait. Le jour où deux fiches se contredisent, cette colonne dit laquelle croire.
 *
 * <p>Reste une énumération, non un référentiel (FONC-T03) : chaque valeur est posée par le cas
 * d'utilisation qui enregistre la fiche — saisie, rapatriement, import —, jamais choisie. Une
 * source ajoutée par l'établissement ne serait posée par rien.
 */
public enum SourceUsager {

    DOSSIER_CLINIQUE("Dossier clinique informatisé"),
    SAISIE_MANUELLE("Saisie par l'équipe"),
    FICHIER("Import de fichier"),
    INDEX_PATIENT("Index patient maître");

    private final String libelle;

    SourceUsager(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
