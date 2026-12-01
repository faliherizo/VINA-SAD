package ca.vinaitsolution.telesoin.domain.usager;

/**
 * Pourquoi une ligne d'un fichier du RSIPA n'est pas versée d'elle-même (ADR-0177) : rejetée, elle n'est pas versée;
 * ambiguë, elle attend qu'une personne désigne l'usager. Le motif nomme la raison sans recopier la cellule.
 */
public enum MotifRsipa {
    /** Ni NAM ni identifiant source : le nom seul n'apparie jamais. */
    IDENTIFIANT_ABSENT(true),
    NAM_INVALIDE(true),
    IDENTIFIANT_SOURCE_INVALIDE(true),
    DATE_ABSENTE(true),
    DATE_ILLISIBLE(true),
    /** Une évaluation datée après aujourd'hui n'a pas encore eu lieu. */
    DATE_FUTURE(true),
    PROFIL_ABSENT(true),
    /** Le profil n'est pas un entier de 1 à 14. */
    PROFIL_INVALIDE(true),
    /** Le score n'est pas un nombre de 0 à -87, au dixième au plus. */
    SCORE_INVALIDE(true),
    TEXTE_TROP_LONG(true),
    /** Une cellule de texte commence par =, +, - ou @ : elle deviendrait une formule de tableur. */
    FORMULE_DE_TABLEUR(true),
    /** Guillemet non refermé, ligne trop longue ou trop de colonnes. */
    LIGNE_ILLISIBLE(true),
    /** La même évaluation figure plus haut dans le fichier. */
    LIGNE_EN_DOUBLE(true),
    /** Aucun usager de l'établissement ne porte ce NAM ni cet identifiant. */
    USAGER_INCONNU(true),
    /** Le NAM et l'identifiant source désignent des usagers différents, ou l'un d'eux personne. */
    IDENTIFIANTS_DISCORDANTS(false),
    /** L'usager désigné porte, à sa fiche, un autre nom que celui du fichier. */
    NOM_DISCORDANT(false);

    private final boolean rejet;

    MotifRsipa(boolean rejet) {
        this.rejet = rejet;
    }

    /** Vrai si la ligne est rejetée; faux si elle attend une décision. */
    public boolean estUnRejet() {
        return rejet;
    }
}
