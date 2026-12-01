package ca.vinaitsolution.telesoin.domain.objetconnecte;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Simulateur d'objets connectés : produit de vraies trames, au format du modèle visé.
 *
 * <p>Il ne s'agit pas d'un double de test. Le simulateur <strong>encode</strong> réellement une
 * valeur dans le format déclaré par le modèle — un SFLOAT IEEE-11073 pour un oxymètre Bluetooth, un
 * triplet Cayenne LPP pour un capteur LoRaWAN — et la trame ainsi produite traverse ensuite le
 * décodeur de production, sans chemin réservé.
 *
 * <p>Cet aller-retour est ce qui donne sa valeur à l'exercice. Un jeu de trames écrites à la main
 * n'éprouve que le décodeur ; un simulateur qui encode éprouve la <em>symétrie</em> des deux, et
 * c'est là que se logent les erreurs d'exposant, d'ordre des octets et de résolution — celles qui
 * produisent des valeurs plausibles et fausses.
 *
 * <p>Il sert trois usages : les essais avant la réception physique des appareils, la démonstration à
 * l'Établissement sans matériel, et le diagnostic d'un domicile où l'on ignore si le silence vient
 * de l'appareil, du réseau ou de la plateforme.
 */
public final class SimulateurDAppareil {

    private SimulateurDAppareil() {
    }

    /**
     * Instants d'une simulation : quand l'appareil a mesuré, quand la plateforme reçoit.
     *
     * <p>Les deux sont distincts à dessein. Simuler une mesure prise à 8 h et reçue à 14 h est
     * exactement ce qu'il faut pour éprouver la bascule « prise mais non transmise » — le cas où
     * un domicile sans réseau ressemble à s'y méprendre à un usager qui ne mesure plus.
     */
    public record Horodatage(Instant priseA, Instant recueA) {

        public Horodatage {
            if (recueA == null) {
                throw new RegleMetierViolee("refus.domaine.objetconnecte.instant-reception-obligatoire-simulateur-appelle-horloge-lui",
                        "L'instant de réception est obligatoire : le simulateur n'appelle pas "
                                + "l'horloge lui-même, afin que ses trames restent reproductibles.");
            }
        }

        /** Prise et réception au même instant — le cas d'un domicile connecté. */
        public static Horodatage instantane(Instant maintenant) {
            return new Horodatage(maintenant, maintenant);
        }
    }

    /**
     * Fabrique la trame qu'émettrait l'appareil pour la valeur demandée.
     *
     * @param modele modèle à simuler, dont le format décide de l'encodage
     * @param numeroDeSerie numéro de série à faire figurer dans la trame
     * @param valeur valeur mesurée, dans l'unité du domaine
     * @param horodatage instants de prise et de réception
     */
    public static TrameRecue simuler(ModeleAppareil modele, String numeroDeSerie,
                                     BigDecimal valeur, Horodatage horodatage) {
        if (modele == null) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.modele-simuler-obligatoire",
                    "Le modèle à simuler est obligatoire.");
        }
        if (horodatage == null) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.instants-simulation-obligatoires",
                    "Les instants de la simulation sont obligatoires.");
        }
        return switch (modele.format()) {
            case GATT_BINAIRE -> gatt(modele, numeroDeSerie, valeur, horodatage);
            case CAYENNE_LPP -> cayenne(modele, numeroDeSerie, valeur, horodatage);
            case ZCL_IAS_ZONE -> iasZone(modele, numeroDeSerie, valeur, horodatage);
            case JSON_TELESOIN -> jsonNormalise(modele, numeroDeSerie, valeur, horodatage);
            case JSON_FABRICANT -> jsonFabricant(modele, numeroDeSerie, horodatage);
        };
    }

    // ------------------------------------------------------------------ Bluetooth SIG

    private static TrameRecue gatt(ModeleAppareil modele, String numeroDeSerie, BigDecimal valeur,
                                   Horodatage horodatage) {
        Instant priseA = horodatage.priseA();
        return switch (modele.famille()) {
            case THERMOMETRE -> trame(numeroDeSerie, modele, horodatage,
                    concatener(new byte[] {0x02}, flot32(valeur, 2), horodatage(priseA)),
                    Map.of("caracteristiqueGatt", "0x2A1C"));

            case BALANCE -> trame(numeroDeSerie, modele, horodatage,
                    concatener(new byte[] {0x02},
                            entier16(valeur.divide(new BigDecimal("0.005"), 0, RoundingMode.HALF_UP)
                                    .intValueExact()),
                            horodatage(priseA)),
                    Map.of("caracteristiqueGatt", "0x2A9D"));

            // L'oxymètre transmet toujours saturation et pouls : simuler l'un sans l'autre
            // produirait une trame qu'aucun appareil réel n'émet.
            case OXYMETRE -> trame(numeroDeSerie, modele, horodatage,
                    concatener(new byte[] {0x01}, flot16(valeur, 0),
                            flot16(poulsPlausible(valeur), 0), horodatage(priseA)),
                    Map.of("caracteristiqueGatt", "0x2A5E"));

            case GLUCOMETRE -> trame(numeroDeSerie, modele, horodatage,
                    concatener(new byte[] {0x06}, entier16(1), horodatage(priseA),
                            // mmol/L du domaine → mol/L de la trame.
                            flot16(valeur.divide(new BigDecimal("1000"), 6, RoundingMode.HALF_UP), 4)),
                    Map.of("caracteristiqueGatt", "0x2A18"));

            case TENSIOMETRE -> trame(numeroDeSerie, modele, horodatage,
                    concatener(new byte[] {0x02}, flot16(valeur, 0),
                            flot16(diastoliquePlausible(valeur), 0),
                            flot16(valeur, 0), horodatage(priseA)),
                    Map.of("caracteristiqueGatt", "0x2A35"));

            default -> throw new RegleMetierViolee("refus.domaine.objetconnecte.aucune-caracteristique-gatt-connue-famille",
                    "Aucune caractéristique GATT connue pour la famille {{modele}}.",
                    ParametreDeRefus.texte("modele", String.valueOf(modele.famille())));
        };
    }

    /**
     * SFLOAT sur 16 bits : quatre bits d'exposant signé, douze bits de mantisse signée.
     *
     * <p>La mantisse est bornée à douze bits ; au-delà, l'encodage silencieux tronquerait la valeur,
     * ce qui produirait exactement la classe d'erreur que ce simulateur doit servir à détecter.
     */
    static byte[] flot16(BigDecimal valeur, int decimales) {
        int mantisse = valeur.movePointRight(decimales).setScale(0, RoundingMode.HALF_UP)
                .intValueExact();
        if (mantisse < -2048 || mantisse > 2047) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.valeur-hors-portee-sfloat-decimale",
                    "Valeur {{valeur}} hors de portée d'un SFLOAT à {{decimales}} décimale(s).",
                    ParametreDeRefus.texte("valeur", String.valueOf(valeur)),
                    ParametreDeRefus.texte("decimales", String.valueOf(decimales)));
        }
        int exposant = (-decimales) & 0x0F;
        int brut = (exposant << 12) | (mantisse & 0x0FFF);
        return new byte[] {(byte) (brut & 0xFF), (byte) ((brut >> 8) & 0xFF)};
    }

    /** FLOAT sur 32 bits : huit bits d'exposant signé, vingt-quatre bits de mantisse signée. */
    static byte[] flot32(BigDecimal valeur, int decimales) {
        int mantisse = valeur.movePointRight(decimales).setScale(0, RoundingMode.HALF_UP)
                .intValueExact();
        int exposant = (-decimales) & 0xFF;
        long brut = ((long) exposant << 24) | (mantisse & 0x00FFFFFFL);
        return new byte[] {
                (byte) (brut & 0xFF), (byte) ((brut >> 8) & 0xFF),
                (byte) ((brut >> 16) & 0xFF), (byte) ((brut >> 24) & 0xFF)};
    }

    /** Horodatage GATT sur sept octets, en temps universel. */
    static byte[] horodatage(Instant instant) {
        LocalDateTime date = LocalDateTime.ofInstant(
                instant == null ? Instant.EPOCH : instant, ZoneOffset.UTC);
        return new byte[] {
                (byte) (date.getYear() & 0xFF), (byte) ((date.getYear() >> 8) & 0xFF),
                (byte) date.getMonthValue(), (byte) date.getDayOfMonth(),
                (byte) date.getHour(), (byte) date.getMinute(), (byte) date.getSecond()};
    }

    private static byte[] entier16(int valeur) {
        return new byte[] {(byte) (valeur & 0xFF), (byte) ((valeur >> 8) & 0xFF)};
    }

    // ------------------------------------------------------------------ LoRaWAN et Zigbee

    private static TrameRecue cayenne(ModeleAppareil modele, String numeroDeSerie,
                                      BigDecimal valeur, Horodatage horodatage) {
        // Canal 1, type 0x66 (présence) : un capteur de mouvement rapporte 1 ou 0.
        byte presence = valeur.signum() > 0 ? (byte) 1 : (byte) 0;
        return trame(numeroDeSerie, modele, horodatage, new byte[] {0x01, 0x66, presence}, Map.of());
    }

    private static TrameRecue iasZone(ModeleAppareil modele, String numeroDeSerie,
                                      BigDecimal valeur, Horodatage horodatage) {
        int etat = valeur.signum() > 0 ? 0x0001 : 0x0000;
        String zone = modele.famille() == ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil
                .DETECTEUR_DE_CHUTE ? "CHUTE" : "MOUVEMENT";
        return trame(numeroDeSerie, modele, horodatage,
                new byte[] {(byte) (etat & 0xFF), (byte) ((etat >> 8) & 0xFF)},
                Map.of("typeDeZone", zone));
    }

    // ------------------------------------------------------------------ JSON

    private static TrameRecue jsonNormalise(ModeleAppareil modele, String numeroDeSerie,
                                            BigDecimal valeur, Horodatage horodatage) {
        Instant priseA = horodatage.priseA();
        Map<String, String> champs = new LinkedHashMap<>();
        if (modele.recueille(ca.vinaitsolution.telesoin.domain.protocole.Parametre.CHUTE_DETECTEE)) {
            champs.put("evenement", "CHUTE_DETECTEE");
        } else {
            champs.put("parametre", modele.parametresRecueillis().getFirst().name());
            champs.put("valeur", valeur.toPlainString());
        }
        if (priseA != null) {
            champs.put("priseA", priseA.toString());
        }
        return trame(numeroDeSerie, modele, horodatage, null, champs);
    }

    private static TrameRecue jsonFabricant(ModeleAppareil modele, String numeroDeSerie,
                                            Horodatage horodatage) {
        Instant priseA = horodatage.priseA();
        Map<String, String> champs = new LinkedHashMap<>();
        champs.put("event_type", "compartment_opened");
        champs.put("device_id", numeroDeSerie);
        if (priseA != null) {
            champs.put("timestamp", priseA.toString());
        }
        return trame(numeroDeSerie, modele, horodatage, null, champs);
    }

    // ------------------------------------------------------------------ Outils

    private static TrameRecue trame(String numeroDeSerie, ModeleAppareil modele,
                                    Horodatage horodatage, byte[] charge,
                                    Map<String, String> champs) {
        return new TrameRecue(numeroDeSerie, modele.code(), charge, champs, horodatage.recueA());
    }

    private static byte[] concatener(byte[]... morceaux) {
        int longueur = 0;
        for (byte[] morceau : morceaux) {
            longueur += morceau.length;
        }
        byte[] resultat = new byte[longueur];
        int position = 0;
        for (byte[] morceau : morceaux) {
            System.arraycopy(morceau, 0, resultat, position, morceau.length);
            position += morceau.length;
        }
        return resultat;
    }

    /** Pouls cohérent avec la saturation simulée : une désaturation s'accompagne d'une tachycardie. */
    private static BigDecimal poulsPlausible(BigDecimal saturation) {
        return saturation.compareTo(new BigDecimal("92")) < 0
                ? new BigDecimal("104")
                : new BigDecimal("72");
    }

    private static BigDecimal diastoliquePlausible(BigDecimal systolique) {
        return systolique.multiply(new BigDecimal("0.64")).setScale(0, RoundingMode.HALF_UP);
    }
}
