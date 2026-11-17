package ca.vinaitsolution.telesoin.domain.communication;

/**
 * Canaux de communication (section 10.6 de l'avis).
 *
 * <p>Chaque canal déclare s'il peut porter du contenu clinique. Décision d'architecture AD-18 :
 * SMS et courriel n'en portent <strong>jamais</strong>. Ils transitent par des infrastructures
 * tierces et restent lisibles sur un écran verrouillé ; ils ne véhiculent donc qu'une invitation
 * neutre à ouvrir la plateforme. C'est l'engagement pris au document 6 de la réponse, rendu ici
 * impossible à contourner par distraction.
 */
public enum CanalCommunication {

    APPLICATION("Notification dans l'application", true),
    SMS("Message texte", false),
    COURRIEL("Courriel", false),
    VOIX("Appel téléphonique automatisé", false);

    private final String libelle;
    private final boolean peutPorterDuContenuClinique;

    CanalCommunication(String libelle, boolean peutPorterDuContenuClinique) {
        this.libelle = libelle;
        this.peutPorterDuContenuClinique = peutPorterDuContenuClinique;
    }

    public String libelle() {
        return libelle;
    }

    public boolean peutPorterDuContenuClinique() {
        return peutPorterDuContenuClinique;
    }
}
