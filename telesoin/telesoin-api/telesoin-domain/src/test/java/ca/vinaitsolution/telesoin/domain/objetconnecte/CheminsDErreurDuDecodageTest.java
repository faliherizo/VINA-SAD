package ca.vinaitsolution.telesoin.domain.objetconnecte;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Ce que le décodage refuse, et les conversions qu'on ne voit pas passer.
 *
 * <p>Un appareil réel envoie des trames tronquées, des types inconnus, des valeurs illisibles. Ce
 * qui compte alors n'est pas que la plateforme survive — c'est qu'elle refuse <strong>en le
 * disant</strong>. Une trame silencieusement ignorée devient une mesure manquante, indiscernable
 * d'un usager qui n'a pas pris sa tension ; et le rappel automatique partira chez quelqu'un qui a
 * fait ce qu'on lui demandait.
 *
 * <p>Les conversions d'unité relèvent du même risque, en pire : une tension transmise en kilopascals
 * et lue en millimètres de mercure donne 12 au lieu de 90 — une valeur qui déclenche une alerte
 * critique sur une personne en parfaite santé.
 */
@DisplayName("Chemins d'erreur et conversions du décodage")
class CheminsDErreurDuDecodageTest {

    private static final Instant MAINTENANT = Instant.parse("2026-08-18T12:00:00Z");
    private static final HexFormat HEX = HexFormat.of();

    private static byte[] octets(String hexadecimal) {
        return HEX.parseHex(hexadecimal.replace(" ", ""));
    }

    private static ModeleAppareil modele(String code) {
        return CatalogueDesModeles.parCode(code).orElseThrow();
    }

    private static TrameRecue trame(String code, String hexadecimal, Map<String, String> champs) {
        return new TrameRecue("SN-0001", code, octets(hexadecimal), champs, MAINTENANT);
    }

    /**
     * Un détecteur de chute qui parle le JSON de son fabricant.
     *
     * <p>Aucun modèle du catalogue ne combine encore ces deux traits — les détecteurs livrés
     * parlent le JSON normalisé de la plateforme. Le décodeur sait pourtant le faire, et un modèle
     * ajouté depuis la console d'administration peut l'exiger dès demain : la branche est donc
     * vérifiée sur un modèle construit ici, plutôt que laissée sans épreuve jusqu'au jour où un
     * fournisseur l'empruntera.
     */
    private static ModeleAppareil detecteurDeChuteEnJsonFabricant() {
        return new ModeleAppareil("ESSAI-CHUTE-FABRICANT", "Fournisseur d'essai",
                "Détecteur de chute au format du fabricant",
                ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil.DETECTEUR_DE_CHUTE,
                ModeleAppareil.StatutCommercial.COMMERCIALISE, "À confirmer",
                List.of(Parametre.CHUTE_DETECTEE), "Accéléromètre triaxial",
                java.time.Duration.ofMinutes(5), ProtocoleTransport.MQTT_CELLULAIRE,
                FormatMessage.JSON_FABRICANT, "LTE-M, carte SIM intégrée",
                true, 50, java.time.Duration.ofDays(180),
                "Provisionnement du certificat avant livraison", "Aucun consommable",
                "Port à la ceinture", "Recharge hebdomadaire", "Boîtier essuyé",
                java.time.Duration.ofDays(1095), "Par voie cellulaire, signée",
                "TLS mutuel avec le courtier", "Convient : cellulaire intégré");
    }

    @Nested
    @DisplayName("Trames GATT refusées ou converties")
    class Gatt {

        @Test
        @DisplayName("une trame absente est refusée comme une trame tronquée")
        void trameAbsente() {
            assertThatThrownBy(() -> DecodeurGattBinaire.decoder(0x2A5E, null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("trop courte");
            assertThatThrownBy(() -> DecodeurGattBinaire.decoder(0x2A5E, octets("00")))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une caractéristique non prise en charge est nommée dans le refus")
        void caracteristiqueInconnue() {
            // Nommer la caractéristique évite d'avoir à ouvrir un analyseur de trames pour savoir
            // ce que l'appareil a envoyé.
            assertThatThrownBy(() -> DecodeurGattBinaire.decoder(0x2A37, octets("00 00 00")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("0x2A37");
        }

        @Test
        @DisplayName("les quatre valeurs SFLOAT réservées sont refusées, aucune n'est un nombre")
        void valeursReservees() {
            /*
             * 0x07FF « non disponible », 0x0800 « non résoluble », 0x07FE et 0x0802 les infinis.
             * Converties, elles donneraient 2047, 2048, 2046 et -2046 : des saturations impossibles
             * que rien, en aval, ne saurait distinguer d'une mesure.
             */
            for (String reserve : List.of("FF07", "0008", "FE07", "0208")) {
                assertThatThrownBy(() -> DecodeurGattBinaire.decoder(0x2A5E,
                        octets("00 " + reserve + " 4800")))
                        .as("SFLOAT réservé %s", reserve)
                        .isInstanceOf(RegleMetierViolee.class)
                        .hasMessageContaining("non mesurable");
            }
        }

        @Test
        @DisplayName("une mantisse SFLOAT négative reste négative")
        void mantisseNegative() {
            // 0x0FFF : mantisse 4095 ≥ 0x800 → 4095 − 4096 = −1, exposant 0. Sans le repli du
            // complément à deux, une variation de −1 se lirait +4095.
            assertThat(DecodeurGattBinaire.flot16(octets("FF0F"), 0))
                    .isEqualByComparingTo(new BigDecimal("-1"));
        }

        @Test
        @DisplayName("un exposant SFLOAT négatif divise au lieu de multiplier")
        void exposantNegatif() {
            // 0xF063 : exposant 0xF = −1, mantisse 0x063 = 99 → 9,9.
            assertThat(DecodeurGattBinaire.flot16(octets("63F0"), 0))
                    .isEqualByComparingTo(new BigDecimal("9.9"));
        }

        @Test
        @DisplayName("une mantisse FLOAT 32 négative reste négative")
        void mantisse32Negative() {
            // 0x00FFFFFF : mantisse 16777215 ≥ 0x800000 → −1 ; exposant 0.
            assertThat(DecodeurGattBinaire.flot32(octets("FFFFFF00"), 0))
                    .isEqualByComparingTo(new BigDecimal("-1"));
        }

        @Test
        @DisplayName("un exposant FLOAT 32 négatif divise au lieu de multiplier")
        void exposant32Negatif() {
            // Mantisse 241, exposant 0xFE = −2 → 2,41.
            assertThat(DecodeurGattBinaire.flot32(octets("F10000FE"), 0))
                    .isEqualByComparingTo(new BigDecimal("2.41"));
        }

        @Test
        @DisplayName("une tension transmise en kilopascals est convertie en millimètres de mercure")
        void tensionEnKilopascals() {
            /*
             * Indicateurs 0x01 : kPa. Systolique SFLOAT 0xF078 → 12,0 kPa ; diastolique 0xF050 →
             * 8,0 kPa. Lues telles quelles, elles donneraient 12/8 — des valeurs qui, prises pour
             * des mmHg, déclenchent une alerte critique sur une personne en parfaite santé.
             */
            List<LectureDecodee> lectures =
                    DecodeurGattBinaire.decoder(0x2A35, octets("01 78F0 50F0 0000"));

            assertThat(lectures).extracting(LectureDecodee::parametre)
                    .containsExactly(Parametre.TENSION_SYSTOLIQUE, Parametre.TENSION_DIASTOLIQUE);
            assertThat(lectures.get(0).valeur()).isEqualByComparingTo(new BigDecimal("90"));
            assertThat(lectures.get(1).valeur()).isEqualByComparingTo(new BigDecimal("60"));
        }

        @Test
        @DisplayName("une glycémie transmise en moles par litre est ramenée en millimoles")
        void glycemieEnMolesParLitre() {
            /*
             * Indicateurs 0x06 : bit 1 « concentration présente », bit 2 « mol/L ». SFLOAT 0xD05A
             * → 90 × 10⁻³ = 0,090 mol/L, soit 90 mmol/L… non : 0x D = −3, mantisse 0x05A = 90 →
             * 0,09 mol/L → 90 mmol/L. Sans la conversion, le dossier afficherait 0,1.
             */
            List<LectureDecodee> lectures = DecodeurGattBinaire.decoder(0x2A18,
                    octets("06 0000 EA07 08 12 0C 00 00 5AD0"));

            assertThat(lectures).singleElement().satisfies(lecture -> {
                assertThat(lecture.parametre()).isEqualTo(Parametre.GLYCEMIE);
                assertThat(lecture.valeur()).isEqualByComparingTo(new BigDecimal("90.0"));
            });
        }

        @Test
        @DisplayName("une trame de glycémie sans concentration est refusée, pas ignorée")
        void glycemieSansConcentration() {
            assertThatThrownBy(() -> DecodeurGattBinaire.decoder(0x2A18,
                    octets("00 0000 EA07 08 12 0C 00 00")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("sans concentration");
        }
    }

    @Nested
    @DisplayName("Trames Cayenne LPP refusées")
    class CayenneLpp {

        @Test
        @DisplayName("une trame absente ou trop courte est refusée")
        void trameTropCourte() {
            assertThatThrownBy(() -> DecodeurCayenneLpp.decoder(null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> DecodeurCayenneLpp.decoder(octets("0167")))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un type de canal inconnu est nommé plutôt qu'ignoré")
        void typeInconnu() {
            // Ignorer le canal ferait disparaître une mesure sans trace : l'usager passerait pour
            // ne pas avoir mesuré.
            assertThatThrownBy(() -> DecodeurCayenneLpp.decoder(octets("01 EE 00 00")))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un canal tronqué en fin de trame est refusé, sans lecture partielle")
        void canalTronque() {
            // 0x67 = température, deux octets attendus, un seul fourni.
            assertThatThrownBy(() -> DecodeurCayenneLpp.decoder(octets("01 67 D2")))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Trames Zigbee IAS Zone refusées")
    class IasZone {

        @Test
        @DisplayName("une charge absente est refusée comme une charge trop courte")
        void chargeAbsente() {
            assertThatThrownBy(() -> DecodeurZclIasZone.decoder(
                    DecodeurZclIasZone.TypeDeZone.CHUTE, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> DecodeurZclIasZone.decoder(
                    DecodeurZclIasZone.TypeDeZone.MOUVEMENT, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Aiguillage et JSON")
    class AiguillageEtJson {

        @Test
        @DisplayName("un modèle ou une trame absents sont refusés")
        void modeleOuTrameAbsents() {
            ModeleAppareil oxymetre = modele("BLE-OXYMETRE-GENERIQUE");

            assertThatThrownBy(() -> DecodeurDeTrames.decoder(null,
                    trame("BLE-OXYMETRE-GENERIQUE", "0061004800", Map.of())))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> DecodeurDeTrames.decoder(oxymetre, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une caractéristique GATT illisible est refusée en la citant")
        void caracteristiqueIllisible() {
            ModeleAppareil oxymetre = modele("BLE-OXYMETRE-GENERIQUE");

            assertThatThrownBy(() -> DecodeurDeTrames.decoder(oxymetre,
                    trame("BLE-OXYMETRE-GENERIQUE", "0061004800",
                            Map.of("caracteristiqueGatt", "0xZZZZ"))))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("illisible");
        }

        @Test
        @DisplayName("un JSON normalisé sans paramètre ni valeur est refusé")
        void jsonNormaliseIncomplet() {
            ModeleAppareil enJsonNormalise = modele("CELL-CHUTE-WEBHOOK");

            assertThatThrownBy(() -> DecodeurDeTrames.decoder(enJsonNormalise,
                    trame("CELL-CHUTE-WEBHOOK", "", Map.of("valeur", "1"))))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("parametre");
            assertThatThrownBy(() -> DecodeurDeTrames.decoder(enJsonNormalise,
                    trame("CELL-CHUTE-WEBHOOK", "",
                            Map.of("parametre", "CHUTE_DETECTEE"))))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un événement de pilulier non reconnu est refusé, pas compté comme une prise")
        void evenementDePilulierInconnu() {
            /*
             * Compter un événement inconnu comme une prise de médicament transformerait un défaut
             * de micrologiciel en observance parfaite — exactement l'inverse de ce que le suivi
             * doit détecter.
             */
            ModeleAppareil pilulier = modele("CELL-PILULIER-JSON");

            assertThatThrownBy(() -> DecodeurDeTrames.decoder(pilulier,
                    trame("CELL-PILULIER-JSON", "", Map.of("event_type", "battery_low"))))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("non reconnu");
        }

        @Test
        @DisplayName("un pilulier sans champ d'événement est refusé faute de lecture")
        void pilulierSansEvenement() {
            ModeleAppareil pilulier = modele("CELL-PILULIER-JSON");

            assertThatThrownBy(() -> DecodeurDeTrames.decoder(pilulier,
                    trame("CELL-PILULIER-JSON", "", Map.of("autre", "1"))))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("Aucun champ connu");
        }

        @Test
        @DisplayName("un pilulier reconnaît l'ouverture d'un compartiment, sous ses deux graphies")
        void ouvertureDeCompartiment() {
            ModeleAppareil pilulier = modele("CELL-PILULIER-JSON");

            for (Map<String, String> champs : List.of(
                    Map.of("event_type", "compartment_opened"),
                    Map.of("eventType", "dose_taken"))) {
                assertThat(DecodeurDeTrames.decoder(pilulier,
                        trame("CELL-PILULIER-JSON", "", champs)))
                        .extracting(LectureDecodee::parametre)
                        .containsExactly(Parametre.PRISE_MEDICAMENT);
            }
        }

        @Test
        @DisplayName("un détecteur de chute du fabricant reconnaît ses deux libellés d'alarme")
        void alarmeDeChuteDuFabricant() {
            ModeleAppareil detecteur = detecteurDeChuteEnJsonFabricant();

            for (Map<String, String> champs : List.of(
                    Map.of("alarm_type", "fall"),
                    Map.of("alarmType", "fall_detected"))) {
                assertThat(DecodeurDeTrames.decoder(detecteur,
                        trame(detecteur.code(), "", champs)))
                        .extracting(LectureDecodee::parametre)
                        .containsExactly(Parametre.CHUTE_DETECTEE);
            }
        }

        @Test
        @DisplayName("une alarme du fabricant non reconnue ne produit aucune lecture, et se dit")
        void alarmeNonReconnue() {
            ModeleAppareil detecteur = detecteurDeChuteEnJsonFabricant();

            assertThatThrownBy(() -> DecodeurDeTrames.decoder(detecteur,
                    trame(detecteur.code(), "", Map.of("alarm_type", "tamper"))))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("Aucun champ connu");
        }
    }
}
