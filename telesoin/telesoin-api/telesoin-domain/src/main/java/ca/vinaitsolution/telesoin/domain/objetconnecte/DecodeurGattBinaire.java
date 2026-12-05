package ca.vinaitsolution.telesoin.domain.objetconnecte;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/**
 * Décodeur des trames binaires des profils de santé du Bluetooth SIG.
 *
 * <p>Chaque caractéristique de mesure suit la même charpente : un octet d'<strong>indicateurs</strong>
 * qui dit quels champs suivent, puis les champs eux-mêmes, en petit-boutiste. Cette structure
 * variable est la difficulté du format : deux thermomètres du même modèle n'émettent pas la même
 * longueur de trame selon qu'ils joignent ou non l'horodatage.
 *
 * <p>Les valeurs sont en <strong>IEEE-11073 SFLOAT</strong> (16 bits) ou <strong>FLOAT</strong>
 * (32 bits) — un exposant décimal signé et une mantisse signée, et non un flottant IEEE-754. Les
 * confondre produit des mesures plausibles et fausses, ce qu'aucune relecture ne rattrape : une
 * saturation lue comme 3,7 % au lieu de 97 % se remarque, mais 96 % au lieu de 97 % ne se remarque
 * pas.
 *
 * <p>Sources : services Health Thermometer (0x1809), Weight Scale (0x181D), Pulse Oximeter (0x1822),
 * Glucose (0x1808) et Blood Pressure (0x1810) du Bluetooth SIG.
 */
public final class DecodeurGattBinaire {

    /** Valeur spéciale SFLOAT signalant « non disponible » — jamais une mesure. */
    private static final int SFLOAT_NAN = 0x07FF;
    private static final int SFLOAT_NRES = 0x0800;
    private static final int SFLOAT_INFINI_POSITIF = 0x07FE;
    private static final int SFLOAT_INFINI_NEGATIF = 0x0802;

    private DecodeurGattBinaire() {
    }

    /**
     * Décode une trame selon la caractéristique GATT annoncée.
     *
     * @param caracteristique UUID 16 bits de la caractéristique, par exemple {@code 0x2A1C}
     * @param trame octets de la caractéristique, tels que reçus
     */
    public static List<LectureDecodee> decoder(int caracteristique, byte[] trame) {
        if (trame == null || trame.length < 2) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.trame-gatt-trop-courte-moins-octet-indicateurs",
                    "Trame GATT trop courte : au moins un octet d'indicateurs et une valeur sont "
                            + "attendus.");
        }
        return switch (caracteristique) {
            case 0x2A1C -> temperature(trame);
            case 0x2A9D -> poids(trame);
            case 0x2A5E -> saturation(trame);
            case 0x2A18 -> glycemie(trame);
            case 0x2A35 -> tension(trame);
            default -> throw new RegleMetierViolee("refus.domaine.objetconnecte.gatt-caracteristique-non-prise-en-charge",
                    "Caractéristique GATT non prise en charge : 0x{{caracteristique}}.",
                    ParametreDeRefus.texte("caracteristique", "%04X".formatted(caracteristique)));
        };
    }

    /**
     * Temperature Measurement (0x2A1C).
     *
     * <p>Indicateurs : bit 0 — unité (0 Celsius, 1 Fahrenheit) ; bit 1 — horodatage présent ;
     * bit 2 — type de site présent. Valeur en FLOAT 32 bits.
     */
    private static List<LectureDecodee> temperature(byte[] trame) {
        int indicateurs = octet(trame, 0);
        BigDecimal valeur = flot32(trame, 1);

        // Le protocole autorise les degrés Fahrenheit ; le domaine ne connaît que Celsius. Convertir
        // ici plutôt que de refuser évite qu'un appareil mal configuré fasse perdre la mesure.
        if ((indicateurs & 0x01) != 0) {
            valeur = valeur.subtract(new BigDecimal("32"))
                    .multiply(new BigDecimal("5"))
                    .divide(new BigDecimal("9"), 2, RoundingMode.HALF_UP);
        }

        Instant priseA = (indicateurs & 0x02) != 0 ? horodatage(trame, 5) : null;
        return List.of(new LectureDecodee(Parametre.TEMPERATURE, arrondir(valeur, 2), priseA));
    }

    /**
     * Weight Measurement (0x2A9D).
     *
     * <p>Indicateurs : bit 0 — unité (0 kilogramme, 1 livre) ; bit 1 — horodatage présent. La valeur
     * est un entier non signé sur 16 bits, avec une résolution de 5 grammes en kilogrammes.
     *
     * <p>Arrondi au gramme (trois décimales, l'échelle de la colonne {@code mesure.valeur}) : arrondie au centième,
     * une pesée de 77,925 kg se lisait 77,93 — une sur deux majorée de 5 g, biais relevé par VINA Banc d'objets
     * connectés (document 16, C2). Au gramme, le pas de 5 g reste exact, et le pas de 0,01 lb (4,5 g) n'est pas
     * appauvri.
     */
    private static List<LectureDecodee> poids(byte[] trame) {
        int indicateurs = octet(trame, 0);
        int brut = entier16(trame, 1);

        BigDecimal valeur = (indicateurs & 0x01) == 0
                ? BigDecimal.valueOf(brut).multiply(new BigDecimal("0.005"))
                : BigDecimal.valueOf(brut).multiply(new BigDecimal("0.01"))
                        .multiply(new BigDecimal("0.45359237"));

        Instant priseA = (indicateurs & 0x02) != 0 ? horodatage(trame, 3) : null;
        return List.of(new LectureDecodee(Parametre.POIDS, arrondir(valeur, 3), priseA));
    }

    /**
     * PLX Spot-Check Measurement (0x2A5E).
     *
     * <p>Indicateurs, puis saturation et fréquence de pouls, toutes deux en SFLOAT 16 bits. Le
     * bit 0 des indicateurs signale la présence d'un horodatage.
     */
    private static List<LectureDecodee> saturation(byte[] trame) {
        int indicateurs = octet(trame, 0);
        BigDecimal spo2 = flot16(trame, 1);
        BigDecimal pouls = flot16(trame, 3);

        Instant priseA = (indicateurs & 0x01) != 0 ? horodatage(trame, 5) : null;

        List<LectureDecodee> lectures = new ArrayList<>();
        lectures.add(new LectureDecodee(Parametre.SATURATION_OXYGENE, arrondir(spo2, 0), priseA));
        lectures.add(new LectureDecodee(Parametre.FREQUENCE_CARDIAQUE, arrondir(pouls, 0), priseA));
        return List.copyOf(lectures);
    }

    /**
     * Glucose Measurement (0x2A18).
     *
     * <p>Indicateurs, numéro de séquence sur 16 bits, horodatage de base sur sept octets, puis, si
     * le bit 1 est levé, la concentration en SFLOAT. Le bit 2 donne l'unité : 0 pour kg/L, 1 pour
     * mol/L. Le domaine attend des millimoles par litre.
     */
    private static List<LectureDecodee> glycemie(byte[] trame) {
        int indicateurs = octet(trame, 0);
        Instant priseA = horodatage(trame, 3);

        if ((indicateurs & 0x02) == 0) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.trame-glycemie-sans-concentration-appareil-transmis-contexte",
                    "Trame de glycémie sans concentration : l'appareil n'a transmis qu'un contexte.");
        }

        int decalage = (indicateurs & 0x01) != 0 ? 12 : 10;
        BigDecimal brut = flot16(trame, decalage);

        // mol/L dans la trame, millimoles par litre dans le domaine.
        BigDecimal valeur = (indicateurs & 0x04) != 0
                ? brut.multiply(new BigDecimal("1000"))
                : brut;

        return List.of(new LectureDecodee(Parametre.GLYCEMIE, arrondir(valeur, 1), priseA));
    }

    /**
     * Blood Pressure Measurement (0x2A35).
     *
     * <p>Indicateurs, puis systolique, diastolique et pression moyenne, toutes trois en SFLOAT.
     * Le bit 0 donne l'unité — 0 pour mmHg, 1 pour kPa —, le bit 1 la présence d'un horodatage.
     */
    private static List<LectureDecodee> tension(byte[] trame) {
        int indicateurs = octet(trame, 0);
        BigDecimal systolique = flot16(trame, 1);
        BigDecimal diastolique = flot16(trame, 3);

        if ((indicateurs & 0x01) != 0) {
            BigDecimal facteur = new BigDecimal("7.50062");
            systolique = systolique.multiply(facteur);
            diastolique = diastolique.multiply(facteur);
        }

        Instant priseA = (indicateurs & 0x02) != 0 ? horodatage(trame, 7) : null;

        return List.of(
                new LectureDecodee(Parametre.TENSION_SYSTOLIQUE, arrondir(systolique, 0), priseA),
                new LectureDecodee(Parametre.TENSION_DIASTOLIQUE, arrondir(diastolique, 0), priseA));
    }

    // ------------------------------------------------------------------ Primitives du format

    /**
     * SFLOAT sur 16 bits : quatre bits d'exposant signé, douze bits de mantisse signée.
     *
     * <p>Ce n'est pas un flottant IEEE-754. Les valeurs réservées — non disponible, non résoluble,
     * infinis — sont refusées plutôt que converties : une valeur spéciale prise pour un nombre
     * produirait une mesure de 2047 sans que rien ne le signale.
     */
    static BigDecimal flot16(byte[] trame, int decalage) {
        int brut = entier16(trame, decalage);
        int mantisse = brut & 0x0FFF;
        int exposant = (brut >> 12) & 0x0F;

        if (mantisse == SFLOAT_NAN || mantisse == SFLOAT_NRES
                || mantisse == SFLOAT_INFINI_POSITIF || mantisse == SFLOAT_INFINI_NEGATIF) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.appareil-signale-valeur-non-mesurable-plutot-nombre",
                    "L'appareil signale une valeur non mesurable plutôt qu'un nombre.");
        }

        if (mantisse >= 0x0800) {
            mantisse -= 0x1000;
        }
        if (exposant >= 0x08) {
            exposant -= 0x10;
        }
        return BigDecimal.valueOf(mantisse).scaleByPowerOfTen(exposant);
    }

    /** FLOAT sur 32 bits : huit bits d'exposant signé, vingt-quatre bits de mantisse signée. */
    static BigDecimal flot32(byte[] trame, int decalage) {
        long brut = entier32(trame, decalage);
        long mantisse = brut & 0x00FFFFFFL;
        int exposant = (int) ((brut >> 24) & 0xFF);

        if (mantisse >= 0x800000L) {
            mantisse -= 0x1000000L;
        }
        if (exposant >= 0x80) {
            exposant -= 0x100;
        }
        return BigDecimal.valueOf(mantisse).scaleByPowerOfTen(exposant);
    }

    /**
     * Horodatage GATT sur sept octets : année sur 16 bits, puis mois, jour, heure, minute, seconde.
     *
     * <p>L'appareil ne transmet aucun fuseau. Le temps universel est retenu, faute de mieux, et
     * c'est une approximation assumée : un appareil réglé sur l'heure locale décalera ses mesures
     * de quatre à cinq heures au Québec. C'est pourquoi la fiche de chaque modèle précise ses
     * exigences d'appariement — dont la synchronisation de l'horloge.
     */
    static Instant horodatage(byte[] trame, int decalage) {
        int annee = entier16(trame, decalage);
        if (annee == 0) {
            // Année nulle : l'appareil déclare explicitement ne pas connaître la date.
            return null;
        }
        return LocalDateTime.of(annee, octet(trame, decalage + 2), octet(trame, decalage + 3),
                octet(trame, decalage + 4), octet(trame, decalage + 5), octet(trame, decalage + 6))
                .toInstant(ZoneOffset.UTC);
    }

    private static int octet(byte[] trame, int decalage) {
        exigerLaLongueur(trame, decalage + 1);
        return trame[decalage] & 0xFF;
    }

    /** Entier non signé sur 16 bits, petit-boutiste — l'ordre des octets du Bluetooth. */
    private static int entier16(byte[] trame, int decalage) {
        exigerLaLongueur(trame, decalage + 2);
        return (trame[decalage] & 0xFF) | ((trame[decalage + 1] & 0xFF) << 8);
    }

    private static long entier32(byte[] trame, int decalage) {
        exigerLaLongueur(trame, decalage + 4);
        return (trame[decalage] & 0xFFL)
                | ((trame[decalage + 1] & 0xFFL) << 8)
                | ((trame[decalage + 2] & 0xFFL) << 16)
                | ((trame[decalage + 3] & 0xFFL) << 24);
    }

    private static void exigerLaLongueur(byte[] trame, int longueurMinimale) {
        if (trame.length < longueurMinimale) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.trame-gatt-tronquee-octets-recus-attendus-indicateurs",
                    "Trame GATT tronquée : {{length}} octets reçus, {{longueurMinimale}} attendus. Les indicateurs annoncent des champs que la trame ne porte pas.",
                    ParametreDeRefus.texte("length", String.valueOf(trame.length)),
                    ParametreDeRefus.texte("longueurMinimale", String.valueOf(longueurMinimale)));
        }
    }

    private static BigDecimal arrondir(BigDecimal valeur, int decimales) {
        return valeur.setScale(decimales, RoundingMode.HALF_UP);
    }
}
