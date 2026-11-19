package ca.vinaitsolution.telesoin.domain.demande;

/**
 * Natures des états d'une demande de services (DYN-08, ADR-0029).
 *
 * <p>Les états eux-mêmes sont configurés par l'établissement (« En évaluation », « En attente de
 * documents »…); le code ne lit que leur nature, qui décide de la file, des compteurs et des jalons.
 *
 * <p>Une demande fermée ou refusée se <strong>rouvre</strong> (critère 2.2) : ces deux natures sont
 * closes pour la file, mais pas terminales pour le moteur de cycles de vie, qui interdit toute sortie
 * d'un état terminal. Seule l'annulation — une demande saisie en double ou par erreur — clôt le cycle.
 */
public enum NatureDeDemande {
    NOUVELLE,
    EN_COURS,
    EN_ATTENTE,
    FERMEE,
    REFUSEE,
    ANNULEE;

    /** Hors de la file de travail : rien n'y est plus attendu tant que personne ne la rouvre. */
    public boolean estClose() {
        return this == FERMEE || this == REFUSEE || this == ANNULEE;
    }
}
