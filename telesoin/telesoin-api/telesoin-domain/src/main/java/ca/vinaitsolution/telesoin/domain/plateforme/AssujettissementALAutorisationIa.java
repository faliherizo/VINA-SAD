package ca.vinaitsolution.telesoin.domain.plateforme;

/**
 * Ce qui soumet un système du registre des usages à l'autorisation écrite de l'organisme (Contrat
 * 10.26, ADR-0020).
 *
 * <p>Le contrat ne définit pas « système d'intelligence artificielle ». La qualification retenue suit
 * la nature du moteur en service, déclarée par le moteur lui-même : un modèle appris produit un contenu
 * qu'aucune personne n'a écrit; un jeu de règles déclarées rend, sur les mêmes données, le même texte
 * relisible ligne par ligne. Le premier relève de 10.26, le second non — mais le registre le décrit
 * quand même, pour que l'établissement le sache plutôt que de le deviner.
 */
public enum AssujettissementALAutorisationIa {

    /** Le module du système exige l'autorisation (descripteur) : le catalogue en décide. */
    PAR_SON_MODULE,

    /** Le moteur en service est un modèle appris : soumis par nature, quel que soit son module. */
    PAR_SON_MOTEUR,

    /** Le moteur applique des règles déclarées et déterministes : hors du champ de 10.26, décrit par transparence. */
    AUCUN_REGLES_DETERMINISTES;

    /**
     * Le moteur choisit le régime : soumis s'il est un modèle, hors champ s'il applique des règles.
     *
     * @param fondeSurUnModele ce que le moteur en service déclare de lui-même
     */
    public static AssujettissementALAutorisationIa selonSonMoteur(boolean fondeSurUnModele) {
        return fondeSurUnModele ? PAR_SON_MOTEUR : AUCUN_REGLES_DETERMINISTES;
    }

    /**
     * Le régime d'un système selon le moteur que l'établissement a retenu (Devis 20.3) : un modèle est
     * soumis par nature; des règles le sont par leur module s'il l'exige, et sinon ne le sont pas.
     *
     * @param fondeSurUnModele ce que le moteur retenu déclare de lui-même
     * @param moduleSoumis     le descripteur du module du système exige l'autorisation
     */
    public static AssujettissementALAutorisationIa de(boolean fondeSurUnModele, boolean moduleSoumis) {
        if (fondeSurUnModele) {
            return PAR_SON_MOTEUR;
        }
        return moduleSoumis ? PAR_SON_MODULE : AUCUN_REGLES_DETERMINISTES;
    }

    /** @param moduleSoumis le descripteur du module du système exige l'autorisation */
    public boolean soumet(boolean moduleSoumis) {
        return this == PAR_SON_MOTEUR || this == PAR_SON_MODULE && moduleSoumis;
    }
}
