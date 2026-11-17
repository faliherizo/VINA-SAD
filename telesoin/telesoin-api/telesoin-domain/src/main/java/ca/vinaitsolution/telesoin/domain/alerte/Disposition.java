package ca.vinaitsolution.telesoin.domain.alerte;

/**
 * Résultat documenté à la fermeture d'une alerte (section 17.1 de l'avis).
 *
 * <p>{@link #FAUX_POSITIF} est une disposition à part entière et non une note libre : le taux de
 * faux positifs par règle est l'indicateur qui pilote le recalibrage des seuils à 4, 8 et 12
 * semaines, et donc la survie du projet face à la fatigue d'alerte.
 */
public enum Disposition {
    INTERVENTION_A_DOMICILE("Intervention à domicile réalisée"),
    SUIVI_TELEPHONIQUE("Suivi téléphonique réalisé"),
    AJUSTEMENT_PROTOCOLE("Protocole ou seuils ajustés"),
    ORIENTATION_URGENCE("Usager orienté vers l'urgence"),
    ORIENTATION_MEDECIN("Usager orienté vers son médecin"),
    AUCUNE_ACTION_REQUISE("Aucune action requise"),
    FAUX_POSITIF("Faux positif documenté"),
    PROBLEME_TECHNIQUE("Problème technique de l'appareil ou de la transmission");

    private final String libelle;

    Disposition(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    public boolean estFauxPositif() {
        return this == FAUX_POSITIF;
    }
}
