package ca.vinaitsolution.telesoin.domain.objetconnecte;

/**
 * Protocoles par lesquels un objet connecté remonte ses mesures (section 9 de l'avis).
 *
 * <p>Liste fermée, et c'est délibéré. Un fournisseur peut proposer un appareil parlant n'importe
 * quoi ; la plateforme, elle, ne sait décoder que ce qu'elle déclare savoir décoder. Ajouter un
 * protocole est donc une décision explicite, assortie d'un décodeur et de ses tests — plutôt qu'une
 * chaîne de caractères libre qui laisserait croire à une compatibilité qu'aucun code ne soutient.
 *
 * <p>Chaque protocole déclare s'il exige une <strong>passerelle</strong>. La distinction commande la
 * logistique : un appareil Bluetooth suppose un téléphone ou une passerelle cellulaire au domicile,
 * un appareil cellulaire n'en suppose aucune. L'avis pose explicitement la question de l'usager sans
 * téléphone intelligent ni connexion Internet.
 */
public enum ProtocoleTransport {

    /**
     * Bluetooth Low Energy, profils de santé du Bluetooth SIG. Le plus répandu sur les appareils
     * de mesure grand public : thermomètre (service 0x1809), balance (0x181D), oxymètre (0x1822),
     * glucomètre (0x1808), tensiomètre (0x1810).
     */
    BLE_GATT("Bluetooth Low Energy — profils de santé GATT", true),

    /**
     * ISO/IEEE 11073-20601 et ses spécialisations d'appareil — 10404 oxymètre, 10408 thermomètre,
     * 10415 balance, 10417 glucomètre. C'est le socle d'interopérabilité retenu par Continua, et
     * ce qu'un appareil homologué en milieu clinique parle le plus souvent.
     */
    IEEE_11073_PHD("ISO/IEEE 11073 — appareil de santé personnel", true),

    /** LoRaWAN, pour les capteurs d'ambiance à très longue autonomie. */
    LORAWAN("LoRaWAN — réseau longue portée basse consommation", true),

    /** Zigbee, pour les capteurs de mouvement et d'ouverture d'un domicile équipé. */
    ZIGBEE("Zigbee — réseau maillé domestique", true),

    /**
     * MQTT sur cellulaire LTE-M ou NB-IoT. L'appareil parle directement au serveur : aucune
     * passerelle, aucun téléphone, aucun Wi-Fi à configurer chez l'usager.
     */
    MQTT_CELLULAIRE("MQTT sur LTE-M ou NB-IoT", false),

    /** Appel HTTPS sortant du fabricant vers la plateforme — le plus courant pour les alertes. */
    HTTPS_WEBHOOK("Rappel HTTPS du fabricant", false),

    /**
     * Saisie humaine relayée : interface conversationnelle, appel téléphonique, carnet papier.
     * Ce n'est pas un protocole d'appareil, et c'est précisément pourquoi il figure ici — la
     * section 9 demande ce qui est offert à l'usager sans téléphone ni Internet.
     */
    RELAIS_HUMAIN("Relais humain ou vocal", false);

    private final String libelle;
    private final boolean exigeUnePasserelle;

    ProtocoleTransport(String libelle, boolean exigeUnePasserelle) {
        this.libelle = libelle;
        this.exigeUnePasserelle = exigeUnePasserelle;
    }

    public String libelle() {
        return libelle;
    }

    /** L'appareil a-t-il besoin d'un téléphone ou d'une passerelle au domicile ? */
    public boolean exigeUnePasserelle() {
        return exigeUnePasserelle;
    }
}
