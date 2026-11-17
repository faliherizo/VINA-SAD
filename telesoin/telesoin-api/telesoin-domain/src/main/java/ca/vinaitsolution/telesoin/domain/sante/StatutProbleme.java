package ca.vinaitsolution.telesoin.domain.sante;

/** Où en est un problème de santé au dossier. */
public enum StatutProbleme {
    /** Constaté et toujours en cours. */
    ACTIF("Actif"),
    /** L'épisode est terminé ; le problème demeure au dossier, daté de sa résolution. */
    RESOLU("Résolu"),
    /**
     * Consigné par erreur.
     *
     * <p>Ni supprimé ni caché : un diagnostic effacé rend incompréhensible la décision qui s'y
     * appuyait, et la revue d'incident ne peut plus reconstituer ce qui était su.
     */
    ERRONE("Consigné par erreur");

    private final String libelle;

    StatutProbleme(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    /** Le problème compte-t-il dans la situation clinique courante ? */
    public boolean compteDansLaSituationCourante() {
        return this == ACTIF;
    }
}
