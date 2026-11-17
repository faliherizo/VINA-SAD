package ca.vinaitsolution.telesoin.domain.objetconnecte;

import ca.vinaitsolution.telesoin.domain.objetconnecte.ModeleAppareil.StatutCommercial;
import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Catalogue des modèles d'objets connectés pris en charge (section 9 de l'avis).
 *
 * <p>Les modèles ci-dessous sont <strong>réels et commercialisés</strong>, choisis parce qu'ils
 * parlent des protocoles publics — profils de santé du Bluetooth SIG, Cayenne LPP sur LoRaWAN,
 * grappe IAS Zone de Zigbee. C'est ce qui rend l'intégration vérifiable : les trames décodées ici
 * suivent des spécifications publiées, non une documentation de fabricant sous entente de
 * confidentialité.
 *
 * <p><strong>Ce que ce catalogue n'affirme pas.</strong> Le statut d'homologation auprès de Santé
 * Canada est porté comme « à confirmer auprès du fabricant » partout où il n'a pas été vérifié
 * pièce en main. Un champ affirmant « homologué » sans référence vérifiable serait pire qu'un champ
 * vide : il dispenserait de poser la question avant un déploiement clinique. De même, les
 * caractéristiques d'autonomie et de précision sont celles annoncées par les fabricants, non des
 * mesures indépendantes.
 *
 * <p>La liste est ouverte. L'avis annonce lui-même que la sienne est « préliminaire et non
 * limitative » : ajouter un modèle consiste à décrire sa fiche et à désigner le décodeur de son
 * format, sans toucher au reste de la plateforme.
 */
public final class CatalogueDesModeles {

    private static final String HOMOLOGATION_A_CONFIRMER =
            "À confirmer auprès du fabricant avant tout déploiement clinique";

    private CatalogueDesModeles() {
    }

    private static final List<ModeleAppareil> MODELES = List.of(

            new ModeleAppareil("BLE-THERMO-GENERIQUE", "Conforme au profil Bluetooth SIG",
                    "Thermomètre Health Thermometer Profile 1.0",
                    FamilleAppareil.THERMOMETRE, StatutCommercial.COMMERCIALISE,
                    HOMOLOGATION_A_CONFIRMER, List.of(Parametre.TEMPERATURE),
                    "± 0,2 °C entre 35 °C et 42 °C, selon la classe du profil",
                    Duration.ofHours(12), ProtocoleTransport.BLE_GATT, FormatMessage.GATT_BINAIRE,
                    "Bluetooth Low Energy 4.0 ou supérieur ; passerelle ou téléphone à moins de 10 m",
                    true, 30, Duration.ofDays(365),
                    "Appairage par bouton, puis synchronisation de l'horloge de l'appareil — sans "
                            + "quoi ses horodatages dérivent et les mesures se rangent au mauvais jour",
                    "Piles bouton CR2032, embouts jetables selon le modèle",
                    "Aucune : l'appareil est prêt à l'emploi une fois apparié",
                    "Nettoyage de la sonde après chaque usage",
                    "Lingette désinfectante ; la sonde n'est pas immergeable",
                    Duration.ofDays(1825),
                    "Par la passerelle, à l'initiative de l'établissement",
                    "Appairage chiffré LE Secure Connections ; aucune donnée en clair sur l'air",
                    "Exige une passerelle cellulaire fournie par l'établissement"),

            new ModeleAppareil("BLE-BALANCE-GENERIQUE", "Conforme au profil Bluetooth SIG",
                    "Balance Weight Scale Profile 1.0",
                    FamilleAppareil.BALANCE, StatutCommercial.COMMERCIALISE,
                    HOMOLOGATION_A_CONFIRMER, List.of(Parametre.POIDS),
                    "± 100 g jusqu'à 180 kg ; résolution de 5 g dans la trame",
                    Duration.ofHours(24), ProtocoleTransport.BLE_GATT, FormatMessage.GATT_BINAIRE,
                    "Bluetooth Low Energy ; passerelle ou téléphone à proximité",
                    true, 60, Duration.ofDays(540),
                    "Appairage par montée sur le plateau, l'appareil diffusant alors son annonce",
                    "Quatre piles AAA",
                    "Poser sur une surface dure et plane — un tapis fausse la mesure de plusieurs "
                            + "centaines de grammes, ce qui suffit à déclencher une alerte de "
                            + "variation de poids",
                    "Vérification annuelle de l'étalonnage",
                    "Lingette désinfectante sur le plateau",
                    Duration.ofDays(2555),
                    "Par la passerelle",
                    "Appairage chiffré ; aucun identifiant d'usager stocké dans l'appareil",
                    "Exige une passerelle cellulaire fournie par l'établissement"),

            new ModeleAppareil("BLE-OXYMETRE-GENERIQUE", "Conforme au profil Bluetooth SIG",
                    "Oxymètre Pulse Oximeter Profile 1.0",
                    FamilleAppareil.OXYMETRE, StatutCommercial.COMMERCIALISE,
                    HOMOLOGATION_A_CONFIRMER,
                    List.of(Parametre.SATURATION_OXYGENE, Parametre.FREQUENCE_CARDIAQUE),
                    "± 2 % de saturation entre 70 % et 100 % ; ± 2 battements par minute. "
                            + "La précision se dégrade sur peau foncée, ongles vernis et "
                            + "extrémités froides — ce qui doit être connu de l'équipe clinique",
                    Duration.ofHours(12), ProtocoleTransport.BLE_GATT, FormatMessage.GATT_BINAIRE,
                    "Bluetooth Low Energy ; passerelle ou téléphone à proximité",
                    true, 100, Duration.ofDays(180),
                    "Appairage à la première mesure ; aucun code à saisir",
                    "Deux piles AAA",
                    "Aucune",
                    "Nettoyage du capteur optique, dont l'encrassement fausse la lecture",
                    "Lingette désinfectante, capteur optique compris",
                    Duration.ofDays(1095),
                    "Par la passerelle",
                    "Appairage chiffré ; mémoire effacée à la remise en circulation",
                    "Exige une passerelle cellulaire fournie par l'établissement"),

            new ModeleAppareil("BLE-GLUCOMETRE-GENERIQUE", "Conforme au profil Bluetooth SIG",
                    "Glucomètre Glucose Profile 1.0",
                    FamilleAppareil.GLUCOMETRE, StatutCommercial.COMMERCIALISE,
                    HOMOLOGATION_A_CONFIRMER, List.of(Parametre.GLYCEMIE),
                    "Conforme à ISO 15197:2013 — ± 0,83 mmol/L sous 5,55 mmol/L, ± 15 % au-dessus",
                    Duration.ofHours(8), ProtocoleTransport.BLE_GATT, FormatMessage.GATT_BINAIRE,
                    "Bluetooth Low Energy ; passerelle ou téléphone à proximité",
                    true, 500, Duration.ofDays(365),
                    "Appairage par code affiché à l'écran de l'appareil",
                    "Bandelettes et lancettes — consommables récurrents, à prévoir au budget "
                            + "d'exploitation et non au seul coût d'acquisition",
                    "Aucune",
                    "Contrôle avec la solution étalon à chaque nouveau lot de bandelettes",
                    "Lingette désinfectante ; l'appareil n'est pas immergeable",
                    Duration.ofDays(1825),
                    "Par la passerelle",
                    "Le protocole Record Access Control Point permet de purger la mémoire avant "
                            + "réattribution",
                    "Exige une passerelle cellulaire fournie par l'établissement"),

            new ModeleAppareil("BLE-TENSIOMETRE-GENERIQUE", "Conforme au profil Bluetooth SIG",
                    "Tensiomètre Blood Pressure Profile 1.0",
                    FamilleAppareil.TENSIOMETRE, StatutCommercial.COMMERCIALISE,
                    HOMOLOGATION_A_CONFIRMER,
                    List.of(Parametre.TENSION_SYSTOLIQUE, Parametre.TENSION_DIASTOLIQUE),
                    "± 3 mmHg ou 2 % de la lecture, selon la plus grande des deux valeurs",
                    Duration.ofHours(12), ProtocoleTransport.BLE_GATT, FormatMessage.GATT_BINAIRE,
                    "Bluetooth Low Energy ; passerelle ou téléphone à proximité",
                    true, 100, Duration.ofDays(365),
                    "Appairage par bouton ; brassard à la taille du bras de l'usager",
                    "Brassard, à remplacer selon l'usure",
                    "Le choix de la taille du brassard conditionne la validité de la mesure",
                    "Vérification annuelle de l'étalonnage",
                    "Lingette désinfectante ; brassard lavable ou remplaçable",
                    Duration.ofDays(1825),
                    "Par la passerelle",
                    "Appairage chiffré",
                    "Exige une passerelle cellulaire fournie par l'établissement"),

            new ModeleAppareil("LORA-MOUVEMENT-LPP", "Capteur LoRaWAN conforme Cayenne LPP",
                    "Capteur de mouvement à pile, classe A",
                    FamilleAppareil.CAPTEUR_DE_MOUVEMENT, StatutCommercial.COMMERCIALISE,
                    "Sans objet — capteur d'ambiance, non instrument médical",
                    List.of(Parametre.ACTIVITE),
                    "Détection à moins de 8 m, angle de 90° ; ne distingue pas deux personnes",
                    Duration.ofMinutes(15), ProtocoleTransport.LORAWAN, FormatMessage.CAYENNE_LPP,
                    "LoRaWAN 868 MHz ; passerelle couvrant le domicile, portée intérieure de 50 m",
                    true, 24, Duration.ofDays(1825),
                    "Enregistrement des clés d'activation avant livraison ; aucune manipulation "
                            + "par l'usager",
                    "Pile lithium non remplaçable — l'appareil se remplace en fin de vie",
                    "Fixation murale, hors des couloirs d'air chaud qui produisent des détections "
                            + "fantômes",
                    "Aucun",
                    "Lingette désinfectante sur le boîtier",
                    Duration.ofDays(1825),
                    "Par voie radio, à l'initiative de l'établissement",
                    "Chiffrement AES-128 de bout en bout, propre à LoRaWAN ; clés provisionnées "
                            + "avant livraison",
                    "Convient : la passerelle LoRaWAN ne demande ni Wi-Fi ni téléphone à l'usager"),

            new ModeleAppareil("ZIGBEE-CHUTE-IAS", "Capteur Zigbee conforme IAS Zone",
                    "Détecteur de chute de zone, grappe 0x0500",
                    FamilleAppareil.DETECTEUR_DE_CHUTE, StatutCommercial.COMMERCIALISE,
                    HOMOLOGATION_A_CONFIRMER, List.of(Parametre.CHUTE_DETECTEE),
                    "Détection des chutes lourdes ; les glissades lentes échappent au capteur, ce "
                            + "qui doit être dit à l'usager pour qu'il ne s'en remette pas au seul "
                            + "appareil",
                    Duration.ofMinutes(1), ProtocoleTransport.ZIGBEE, FormatMessage.ZCL_IAS_ZONE,
                    "Zigbee 3.0 ; passerelle domestique fournie",
                    false, 0, Duration.ofDays(730),
                    "Enrôlement IAS auprès de la passerelle, effectué à l'installation",
                    "Pile CR123A",
                    "Pose par un intervenant : la hauteur et l'orientation conditionnent la "
                            + "détection",
                    "Essai mensuel du bouton d'appel",
                    "Lingette désinfectante ; cordon remplacé entre deux usagers",
                    Duration.ofDays(1460),
                    "Par la passerelle",
                    "Surveillance de présence : le capteur signale lui-même son silence, ce qui "
                            + "distingue « rien ne s'est passé » de « nous ne savons plus rien »",
                    "Convient : la passerelle Zigbee est fournie et se branche sur une prise"),

            new ModeleAppareil("CELL-PILULIER-JSON", "Fabricant de pilulier connecté",
                    "Pilulier cellulaire à compartiments",
                    FamilleAppareil.PILULIER, StatutCommercial.COMMERCIALISE,
                    HOMOLOGATION_A_CONFIRMER, List.of(Parametre.PRISE_MEDICAMENT),
                    "Détecte l'ouverture d'un compartiment, non l'ingestion — la distinction est "
                            + "essentielle et ne doit jamais être présentée comme une preuve de prise",
                    Duration.ofHours(6), ProtocoleTransport.MQTT_CELLULAIRE,
                    FormatMessage.JSON_FABRICANT,
                    "LTE-M ou NB-IoT ; carte SIM intégrée, aucun réseau du domicile requis",
                    true, 200, Duration.ofDays(60),
                    "Provisionnement de la carte SIM et du certificat client avant livraison",
                    "Aucun consommable ; remplissage hebdomadaire par un proche ou un intervenant",
                    "Remplissage initial par l'équipe clinique",
                    "Recharge hebdomadaire de la batterie",
                    "Compartiments lavables ; boîtier essuyé",
                    Duration.ofDays(1095),
                    "Par voie cellulaire, signée par le fabricant",
                    "TLS mutuel entre l'appareil et le courtier MQTT ; certificat propre à chaque "
                            + "appareil",
                    "Convient : cellulaire intégré, aucun téléphone ni Wi-Fi requis"),

            new ModeleAppareil("CELL-CHUTE-WEBHOOK", "Fournisseur de télésurveillance d'urgence",
                    "Pendentif d'appel avec détection de chute",
                    FamilleAppareil.DETECTEUR_DE_CHUTE, StatutCommercial.COMMERCIALISE,
                    HOMOLOGATION_A_CONFIRMER, List.of(Parametre.CHUTE_DETECTEE),
                    "Détection accélérométrique ; faux positifs connus lors des transferts assis-debout",
                    Duration.ofMinutes(1), ProtocoleTransport.HTTPS_WEBHOOK,
                    FormatMessage.JSON_TELESOIN,
                    "LTE-M avec repli 2G ; localisation par GNSS à l'extérieur",
                    true, 50, Duration.ofDays(5),
                    "Activation de la carte SIM ; port au cou ou au poignet",
                    "Cordon, remplacé entre deux usagers",
                    "Aucune : l'appareil est livré activé",
                    "Recharge tous les cinq jours — l'oubli de recharge est le premier motif de "
                            + "silence de l'appareil",
                    "Boîtier essuyé ; cordon remplacé",
                    Duration.ofDays(1095),
                    "Par voie cellulaire",
                    "Rappel HTTPS signé ; la plateforme rejette toute trame non signée",
                    "Convient : cellulaire intégré, aucun téléphone ni Wi-Fi requis"),

            new ModeleAppareil("RELAIS-VOCAL", "VINA IT Solution",
                    "Interface conversationnelle et relais téléphonique",
                    FamilleAppareil.PASSERELLE, StatutCommercial.PREPRODUCTION,
                    "Sans objet — aucun capteur, aucune mesure produite par l'appareil",
                    List.of(Parametre.TEMPERATURE, Parametre.POIDS, Parametre.SATURATION_OXYGENE,
                            Parametre.GLYCEMIE),
                    "La précision est celle de l'appareil de mesure de l'usager et de sa lecture à "
                            + "voix haute ; la mesure est marquée comme relayée, jamais comme "
                            + "instrumentale",
                    Duration.ofHours(24), ProtocoleTransport.RELAIS_HUMAIN,
                    FormatMessage.JSON_TELESOIN,
                    "Ligne téléphonique ordinaire, fixe ou mobile",
                    true, 1, Duration.ofDays(3650),
                    "Aucun appairage : l'usager est identifié par son numéro d'appel",
                    "Aucun",
                    "Aucune",
                    "Aucun",
                    "Sans objet",
                    Duration.ofDays(3650),
                    "Sans objet",
                    "Appel authentifié par rappel sur le numéro consigné au dossier",
                    "C'est précisément la voie prévue pour l'usager sans téléphone intelligent, "
                            + "sans tablette, sans Internet ni Wi-Fi"));

    public static List<ModeleAppareil> tous() {
        return MODELES;
    }

    public static Optional<ModeleAppareil> parCode(String code) {
        if (code == null) {
            return Optional.empty();
        }
        String recherche = code.trim().toUpperCase();
        return MODELES.stream().filter(modele -> modele.code().equals(recherche)).findFirst();
    }

    /** Modèles convenant à un usager sans téléphone intelligent ni connexion Internet. */
    public static List<ModeleAppareil> sansTelephoneNiInternet() {
        return MODELES.stream().filter(ModeleAppareil::convientSansTelephone).toList();
    }
}
