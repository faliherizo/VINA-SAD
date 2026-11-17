package ca.vinaitsolution.telesoin.domain.suivi;

/**
 * États d'un épisode de suivi. Reprend exactement la liste de la section 17.4 de l'avis, augmentée
 * d'une suspension temporaire — indispensable en pratique pour une hospitalisation dont on attend le
 * retour, sans clore l'épisode ni fausser la durée effective de suivi.
 *
 * <p>Ce sont les états qui permettent de répondre aux questions 10 et 11 : identifier les usagers
 * ayant maintenu ou interrompu leur suivi, et documenter le motif d'interruption.
 */
public enum EtatSuivi {

    ACTIF("Suivi actif", false),
    SUSPENDU("Suivi suspendu temporairement", false),

    TERMINE_COMME_PREVU("Suivi terminé comme prévu", true),
    RETRAIT_VOLONTAIRE("Retrait volontaire de l'usager", true),
    RETRAIT_MOTIF_CLINIQUE("Retrait pour un motif clinique", true),
    HOSPITALISATION("Hospitalisation", true),
    CHANGEMENT_MILIEU_VIE("Changement de milieu de vie", true),
    PROBLEME_ADHESION("Problème d'adhésion", true),
    PROBLEME_TECHNOLOGIQUE("Problème technologique", true),
    PROBLEME_CONNECTIVITE("Problème de connectivité", true),
    PERTE_OU_BRIS_EQUIPEMENT("Perte ou bris de l'équipement", true),
    DECES("Décès", true);

    private final String libelle;
    private final boolean terminal;

    EtatSuivi(String libelle, boolean terminal) {
        this.libelle = libelle;
        this.terminal = terminal;
    }

    public String libelle() {
        return libelle;
    }

    public boolean estTerminal() {
        return terminal;
    }

    /** Le suivi produit-il encore des occurrences de mesure attendues ? */
    public boolean estEnCours() {
        return this == ACTIF;
    }

    /**
     * Un suivi interrompu est un suivi terminé autrement que comme prévu. C'est le dénominateur des
     * indicateurs de maintien du suivi demandés à la question 10.
     */
    public boolean estInterruption() {
        return terminal && this != TERMINE_COMME_PREVU;
    }
}
