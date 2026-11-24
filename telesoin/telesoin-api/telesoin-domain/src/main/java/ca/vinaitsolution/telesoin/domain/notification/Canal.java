package ca.vinaitsolution.telesoin.domain.notification;

/**
 * Les voies par lesquelles une notification atteint son destinataire (critères 6.5 et 6.7, ADR-0095). Ajouter une
 * voie, c'est ajouter une valeur ici et l'adaptateur qui la sert : les paramètres de l'établissement et l'aiguillage
 * s'en déduisent sans autre changement.
 */
public enum Canal {

    /** Dans l'application web, en temps réel, et relue à l'ouverture. */
    APPLICATION("Application"),

    /** Sur l'appareil mobile de la personne, par la passerelle de notifications poussées. */
    MOBILE("Mobile");

    private final String cle;

    Canal(String cle) {
        this.cle = cle;
    }

    /** Fragment du nom des paramètres de l'établissement qui choisissent ce canal. */
    public String cle() {
        return cle;
    }
}
