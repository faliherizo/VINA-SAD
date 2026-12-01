package ca.vinaitsolution.telesoin.domain.objetconnecte;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Décodeur du format Cayenne Low Power Payload, employé sur LoRaWAN.
 *
 * <p>Une trame est une suite de triplets : un octet de <strong>canal</strong> qui identifie le
 * capteur au sein de l'appareil, un octet de <strong>type</strong> repris des objets intelligents
 * de l'IPSO Alliance, puis la valeur — de un à neuf octets selon le type.
 *
 * <p>Le format existe pour une raison : au facteur d'étalement le plus lent, une trame LoRaWAN ne
 * porte que onze octets utiles. C'est ce qui explique les résolutions grossières — 0,1 °C sur deux
 * octets — et pourquoi il ne faut pas y chercher une précision qu'il n'a jamais prétendu offrir.
 *
 * <p>Ce décodeur ne traite que les types utiles au télésuivi à domicile : présence, température,
 * entrée numérique et accéléromètre. Les autres sont <strong>ignorés, non refusés</strong> : un
 * capteur qui joint sa tension de batterie ne doit pas faire perdre la détection de mouvement qui
 * l'accompagne dans la même trame.
 */
public final class DecodeurCayenneLpp {

    private static final int TYPE_ENTREE_NUMERIQUE = 0x00;
    private static final int TYPE_PRESENCE = 0x66;
    private static final int TYPE_TEMPERATURE = 0x67;
    private static final int TYPE_HUMIDITE = 0x68;
    private static final int TYPE_ACCELEROMETRE = 0x71;
    private static final int TYPE_BAROMETRE = 0x73;
    private static final int TYPE_ENTREE_ANALOGIQUE = 0x02;
    private static final int TYPE_LOCALISATION = 0x88;

    private DecodeurCayenneLpp() {
    }

    public static List<LectureDecodee> decoder(byte[] trame) {
        if (trame == null || trame.length < 3) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.trame-cayenne-lpp-trop-courte-triplet-canal",
                    "Trame Cayenne LPP trop courte : un triplet canal/type/valeur au minimum.");
        }

        List<LectureDecodee> lectures = new ArrayList<>();
        int position = 0;

        while (position < trame.length) {
            if (position + 2 > trame.length) {
                throw new RegleMetierViolee("refus.domaine.objetconnecte.trame-cayenne-lpp-tronquee-octet-canal-type",
                        "Trame Cayenne LPP tronquée à l'octet {{position}} : canal ou type manquant.",
                        ParametreDeRefus.texte("position", String.valueOf(position)));
            }
            int type = trame[position + 1] & 0xFF;
            int taille = tailleDe(type);

            if (position + 2 + taille > trame.length) {
                throw new RegleMetierViolee("refus.domaine.objetconnecte.cayenne-trame-tronquee-type",
                        "Trame Cayenne LPP tronquée : le type 0x{{type}} annonce {{taille}} octets de valeur, la trame "
                                + "n'en porte pas autant.", ParametreDeRefus.texte("type", "%02X".formatted(type)),
                        ParametreDeRefus.texte("taille", String.valueOf(taille)));
            }

            int valeur = position + 2;
            switch (type) {
                // Le capteur de mouvement remonte sa détection en présence ou en entrée numérique
                // selon le fabricant. Les deux voies sont acceptées : refuser l'une reviendrait à
                // rendre la moitié du marché inutilisable.
                case TYPE_PRESENCE, TYPE_ENTREE_NUMERIQUE -> lectures.add(
                        LectureDecodee.sansHorodatage(Parametre.ACTIVITE,
                                BigDecimal.valueOf(trame[valeur] & 0xFF)));

                case TYPE_TEMPERATURE -> lectures.add(
                        LectureDecodee.sansHorodatage(Parametre.TEMPERATURE,
                                BigDecimal.valueOf(entier16Signe(trame, valeur), 1)));

                // L'accéléromètre d'un pendentif sert à la détection de chute : la norme du vecteur
                // est ce qui compte, et l'axe pris isolément ne dit rien.
                case TYPE_ACCELEROMETRE -> lectures.add(
                        LectureDecodee.sansHorodatage(Parametre.CHUTE_DETECTEE,
                                normeAcceleration(trame, valeur)));

                case TYPE_HUMIDITE, TYPE_BAROMETRE, TYPE_ENTREE_ANALOGIQUE, TYPE_LOCALISATION -> {
                    // Mesurés par le capteur, sans usage clinique dans ce projet. Ils sont sautés
                    // afin que la trame reste lisible jusqu'au bout.
                }

                default -> throw new RegleMetierViolee("refus.domaine.objetconnecte.cayenne-type-inconnu-parcours",
                        "Type Cayenne LPP inconnu : 0x{{type}}. La trame ne peut pas être parcourue au-delà, la taille "
                                + "du champ étant elle-même inconnue.", ParametreDeRefus.texte("type", "%02X".formatted(type)));
            }

            position += 2 + taille;
        }

        if (lectures.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.trame-cayenne-lpp-lisible-mais-sans-aucune",
                    "Trame Cayenne LPP lisible mais sans aucune donnée exploitable pour le suivi.");
        }
        return List.copyOf(lectures);
    }

    /**
     * Taille du champ de valeur, par type.
     *
     * <p>Elle est indispensable au parcours : sans elle, un type inconnu rend le reste de la trame
     * indéchiffrable — d'où le refus explicite plus haut, préférable à un décodage qui repartirait
     * au mauvais octet et produirait des valeurs plausibles et fausses.
     */
    private static int tailleDe(int type) {
        return switch (type) {
            case TYPE_ENTREE_NUMERIQUE, 0x01, TYPE_PRESENCE, TYPE_HUMIDITE -> 1;
            case TYPE_ENTREE_ANALOGIQUE, 0x03, TYPE_TEMPERATURE, TYPE_BAROMETRE -> 2;
            case TYPE_ACCELEROMETRE, 0x86 -> 6;
            case TYPE_LOCALISATION -> 9;
            default -> throw new RegleMetierViolee("refus.domaine.objetconnecte.cayenne-type-inconnu",
                    "Type Cayenne LPP inconnu : 0x{{type}}.", ParametreDeRefus.texte("type", "%02X".formatted(type)));
        };
    }

    /** Norme du vecteur d'accélération, en g. Chaque axe est signé, au millième de g. */
    private static BigDecimal normeAcceleration(byte[] trame, int decalage) {
        double x = entier16Signe(trame, decalage) / 1000.0;
        double y = entier16Signe(trame, decalage + 2) / 1000.0;
        double z = entier16Signe(trame, decalage + 4) / 1000.0;
        return BigDecimal.valueOf(Math.sqrt(x * x + y * y + z * z))
                .setScale(3, java.math.RoundingMode.HALF_UP);
    }

    /** Entier signé sur 16 bits, gros-boutiste — l'ordre retenu par Cayenne LPP. */
    private static int entier16Signe(byte[] trame, int decalage) {
        return (short) (((trame[decalage] & 0xFF) << 8) | (trame[decalage + 1] & 0xFF));
    }
}
