package ca.vinaitsolution.telesoin.domain.objetconnecte;

/**
 * Formats de message que la plateforme sait décoder.
 *
 * <p>Le protocole dit <em>comment</em> la trame arrive ; le format dit <em>comment elle se lit</em>.
 * Les deux sont indépendants : une trame GATT peut être relayée par MQTT, et un capteur LoRaWAN
 * peut émettre du JSON. Les confondre — un seul champ « type d'appareil » — oblige à réécrire un
 * décodeur chaque fois qu'un fabricant change de transport sans changer ses données.
 */
public enum FormatMessage {

    /**
     * Trame binaire d'une caractéristique GATT : un octet d'indicateurs, puis les valeurs en
     * IEEE-11073 SFLOAT ou FLOAT, en petit-boutiste. C'est ce que rend le Bluetooth SIG.
     */
    GATT_BINAIRE("Trame binaire GATT (IEEE-11073 SFLOAT/FLOAT)"),

    /**
     * Cayenne Low Power Payload : triplets canal / type / valeur, conçus pour tenir dans les onze
     * octets d'une trame LoRaWAN au facteur d'étalement le plus lent.
     */
    CAYENNE_LPP("Cayenne Low Power Payload"),

    /**
     * Grappe Zigbee « IAS Zone » (0x0500), commande « Zone Status Change Notification » : un champ
     * d'état sur deux octets, dont le bit 0 porte l'alarme.
     */
    ZCL_IAS_ZONE("Zigbee Cluster Library — IAS Zone"),

    /**
     * JSON normalisé par la plateforme. C'est ce que nous demandons à un fabricant qui peut s'y
     * plier, et ce que produit une passerelle qui a déjà décodé.
     */
    JSON_TELESOIN("JSON normalisé VINA TÉLÉSOIN"),

    /**
     * JSON propre au fabricant, décodé par une table de correspondance déclarée avec le modèle.
     * Aucun fabricant n'acceptera de réécrire son micrologiciel pour un projet pilote : le refuser
     * reviendrait à n'intégrer aucun appareil réellement disponible.
     */
    JSON_FABRICANT("JSON du fabricant, avec table de correspondance");

    private final String libelle;

    FormatMessage(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
