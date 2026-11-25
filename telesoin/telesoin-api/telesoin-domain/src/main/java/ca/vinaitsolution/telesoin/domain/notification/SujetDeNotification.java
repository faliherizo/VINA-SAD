package ca.vinaitsolution.telesoin.domain.notification;

import java.util.Set;

/**
 * Ce dont une notification avise, et son texte entier (critères 6.5 et 6.7, ADR-0095).
 *
 * <p>Le texte est fixé ici, non composé à l'envoi : une notification poussée traverse une passerelle tierce et
 * s'affiche sur un écran verrouillé, elle ne porte donc ni nom d'usager, ni lieu, ni heure, ni aucun renseignement
 * de santé. Aucune signature ne permet d'y glisser un texte libre : la minimisation tient au type, non à la vigilance
 * de chaque appelant.
 */
public enum SujetDeNotification {

    /** Critère 6.5 : une intervention a été confiée à l'intervenant, ou lui a été retirée. */
    TOURNEE_MODIFIEE("TourneeModifiee", "Votre tournée a changé",
            "Ouvrez Télésoin pour voir vos interventions à jour.", "/agenda", Set.of(Canal.APPLICATION, Canal.MOBILE)),

    /** Critère 6.7 : le plan de routes laisse des interventions qu'il n'a pas pu placer. */
    INTERVENTION_A_PLANIFIER("InterventionAPlanifier", "Une intervention reste à planifier",
            "Ouvrez l'écran des routes pour voir les anomalies.", "/routes", Set.of(Canal.APPLICATION));

    private static final String PREFIXE_DES_PARAMETRES = "notification";

    private final String cle;
    private final String titre;
    private final String corps;
    private final String lien;
    private final Set<Canal> canauxParDefaut;

    SujetDeNotification(String cle, String titre, String corps, String lien, Set<Canal> canauxParDefaut) {
        this.cle = cle;
        this.titre = titre;
        this.corps = corps;
        this.lien = lien;
        this.canauxParDefaut = canauxParDefaut;
    }

    public String titre() {
        return titre;
    }

    public String corps() {
        return corps;
    }

    /** L'écran de l'application que la notification ouvre. */
    public String lien() {
        return lien;
    }

    /** Le paramètre de l'établissement qui dit si ce sujet part par ce canal, p. ex. {@code notificationTourneeModifieeMobile}. */
    public String parametre(Canal canal) {
        return PREFIXE_DES_PARAMETRES + cle + canal.cle();
    }

    /** Vrai si ce sujet part par ce canal tant que l'établissement n'en a pas décidé autrement. */
    public boolean diffuseParDefaut(Canal canal) {
        return canauxParDefaut.contains(canal);
    }
}
