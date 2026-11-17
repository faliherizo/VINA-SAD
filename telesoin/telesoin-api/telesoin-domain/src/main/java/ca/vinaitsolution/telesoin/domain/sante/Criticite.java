package ca.vinaitsolution.telesoin.domain.sante;

/**
 * Gravité de la réaction attendue.
 *
 * <p>Ordonnée : c'est ce qui permet d'afficher la plus grave en premier. La ranger dans un texte
 * libre — comme le fait le champ {@code allergie} du socle — la rendrait invisible à tout tri et à
 * toute alerte.
 *
 * <p>Le libellé est <strong>toujours affiché</strong> à côté de la pastille de couleur : porter la
 * criticité par la seule couleur contreviendrait au critère 1.4.1 de la WCAG, et laisserait une
 * personne daltonienne devant une information qu'elle ne peut pas lire.
 */
public enum Criticite {
    LEGERE(1, "Légère"),
    MODEREE(2, "Modérée"),
    SEVERE(3, "Sévère"),
    POTENTIELLEMENT_FATALE(4, "Potentiellement fatale");

    private final int gravite;
    private final String libelle;

    Criticite(int gravite, String libelle) {
        this.gravite = gravite;
        this.libelle = libelle;
    }

    public int gravite() {
        return gravite;
    }

    public String libelle() {
        return libelle;
    }

    /**
     * Cette criticité exige-t-elle que la réaction observée soit décrite ?
     *
     * <p>« Allergie potentiellement fatale » sans description n'aide personne à juger : c'est
     * l'anaphylaxie constatée, l'œdème, le choc, qui permettent à un soignant de décider.
     */
    public boolean exigeLaDescriptionDeLaReaction() {
        return this == POTENTIELLEMENT_FATALE;
    }

    public boolean estPlusGraveQue(Criticite autre) {
        return gravite > autre.gravite;
    }
}
