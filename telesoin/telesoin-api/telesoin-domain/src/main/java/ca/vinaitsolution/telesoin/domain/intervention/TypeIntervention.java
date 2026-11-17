package ca.vinaitsolution.telesoin.domain.intervention;

/**
 * Nature de l'intervention documentée (section 8 : « la documentation des interventions réalisées »).
 *
 * <p>Liste fermée, et courte. Un champ libre serait plus commode à la saisie et inexploitable à
 * l'analyse : l'évaluation du projet doit pouvoir compter les appels téléphoniques sans dépouiller
 * quatorze mois de texte. Ce qui échappe à la liste tient dans le résumé, qui reste libre.
 */
public enum TypeIntervention {
    APPEL_TELEPHONIQUE("Appel téléphonique"),
    MESSAGE_SECURISE("Message sécurisé"),
    VISITE_A_DOMICILE("Visite à domicile"),
    AJUSTEMENT_DE_PROTOCOLE("Ajustement du protocole ou des seuils"),
    ENSEIGNEMENT("Enseignement à l'usager ou au proche"),
    COORDINATION("Coordination avec un autre service"),
    SOUTIEN_TECHNIQUE("Soutien technique sur un appareil"),
    AUTRE("Autre");

    private final String libelle;

    TypeIntervention(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
