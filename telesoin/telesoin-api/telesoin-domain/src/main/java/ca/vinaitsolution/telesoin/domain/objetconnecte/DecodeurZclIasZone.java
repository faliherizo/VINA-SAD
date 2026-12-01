package ca.vinaitsolution.telesoin.domain.objetconnecte;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Décodeur de la grappe Zigbee « IAS Zone » (0x0500), commande « Zone Status Change Notification ».
 *
 * <p>C'est par elle que remontent les détecteurs de mouvement, d'ouverture et de chute d'un domicile
 * équipé en Zigbee. La charge utile tient en six octets : un champ d'état sur seize bits, un champ
 * d'état étendu, un identifiant de zone, puis un délai depuis l'événement.
 *
 * <p>Deux bits de l'état méritent d'être remontés au-delà de l'alarme elle-même, et ils portent
 * l'essentiel de la valeur du capteur :
 *
 * <ul>
 *   <li>le bit 5, <em>batterie faible</em>. Un capteur muet parce que déchargé est indiscernable
 *       d'un capteur muet parce que l'usager va bien — sauf si l'appareil a prévenu ;</li>
 *   <li>le bit 7, <em>défaut de supervision</em>, levé lorsque le capteur n'a pas donné signe de
 *       vie dans le délai attendu. C'est ce qui distingue « rien ne s'est passé » de « nous ne
 *       savons plus rien ».</li>
 * </ul>
 */
public final class DecodeurZclIasZone {

    private static final int BIT_ALARME_1 = 0x0001;
    private static final int BIT_ALARME_2 = 0x0002;
    private static final int BIT_SABOTAGE = 0x0004;
    private static final int BIT_BATTERIE_FAIBLE = 0x0008;
    private static final int BIT_DEFAUT_SUPERVISION = 0x0010;

    private DecodeurZclIasZone() {
    }

    /**
     * Décode la charge utile d'une notification de changement d'état.
     *
     * @param famille type de capteur, qui décide du sens de l'alarme — mouvement ou chute
     * @param charge au moins deux octets d'état, en petit-boutiste
     */
    public static List<LectureDecodee> decoder(TypeDeZone famille, byte[] charge) {
        if (charge == null || charge.length < 2) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.notification-ias-zone-trop-courte-champ-etat",
                    "Notification IAS Zone trop courte : le champ d'état fait deux octets.");
        }

        int etat = (charge[0] & 0xFF) | ((charge[1] & 0xFF) << 8);
        boolean alarme = (etat & BIT_ALARME_1) != 0 || (etat & BIT_ALARME_2) != 0;

        List<LectureDecodee> lectures = new ArrayList<>();
        lectures.add(LectureDecodee.sansHorodatage(famille.parametre(),
                alarme ? BigDecimal.ONE : BigDecimal.ZERO));

        // Un capteur saboté ou déchargé n'est plus une source fiable ; le signaler comme une
        // absence d'activité serait rassurant et faux.
        if ((etat & BIT_SABOTAGE) != 0) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.capteur-signale-sabotage-etat-peut-etre-interprete",
                    "Le capteur signale un sabotage : son état ne peut pas être interprété comme "
                            + "une mesure.");
        }
        if ((etat & BIT_DEFAUT_SUPERVISION) != 0) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.capteur-donne-signe-vie-delai-attendu-absence",
                    "Le capteur n'a pas donné signe de vie dans le délai attendu : l'absence "
                            + "d'alarme ne signifie pas l'absence d'événement.");
        }

        return List.copyOf(lectures);
    }

    /** L'état signale-t-il une batterie faible ? Information de parc, non de suivi clinique. */
    public static boolean batterieFaible(byte[] charge) {
        if (charge == null || charge.length < 2) {
            return false;
        }
        int etat = (charge[0] & 0xFF) | ((charge[1] & 0xFF) << 8);
        return (etat & BIT_BATTERIE_FAIBLE) != 0;
    }

    /** Ce que la zone surveille — le bit d'alarme n'a de sens qu'au regard de cette déclaration. */
    public enum TypeDeZone {
        MOUVEMENT(Parametre.ACTIVITE),
        CHUTE(Parametre.CHUTE_DETECTEE);

        private final Parametre parametre;

        TypeDeZone(Parametre parametre) {
            this.parametre = parametre;
        }

        public Parametre parametre() {
            return parametre;
        }
    }
}
