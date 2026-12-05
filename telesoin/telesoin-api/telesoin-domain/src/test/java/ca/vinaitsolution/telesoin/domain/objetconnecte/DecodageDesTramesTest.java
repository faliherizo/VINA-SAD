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
 * Décodage des trames d'objets connectés, sur des trames réelles.
 *
 * <p>Ces tests portent la partie la plus subtile de l'intégration. Une erreur de décodage ne se
 * signale pas : elle produit une valeur plausible. Une saturation lue 3,7 % au lieu de 97 % saute
 * aux yeux ; une glycémie lue 6,4 au lieu de 12,8 parce qu'un exposant a été mal interprété passe
 * toutes les vérifications suivantes, déclenche ou n'annule aucune alerte, et se découvre — au
 * mieux — en confrontant le dossier au carnet papier de l'usager.
 *
 * <p>Les trames sont donc écrites en hexadécimal, octet par octet, avec le calcul attendu en
 * commentaire. C'est volontairement fastidieux : c'est le seul moyen de vérifier le décodeur contre
 * la spécification plutôt que contre lui-même.
 */
@DisplayName("Décodage des trames d'objets connectés")
class DecodageDesTramesTest {

    private static final Instant MAINTENANT = Instant.parse("2026-08-18T12:00:00Z");
    private static final HexFormat HEX = HexFormat.of();

    private static byte[] octets(String hexadecimal) {
        return HEX.parseHex(hexadecimal.replace(" ", ""));
    }

    private static TrameRecue trameBinaire(String modele, String hexadecimal,
                                           Map<String, String> champs) {
        return new TrameRecue("SN-0001", modele, octets(hexadecimal), champs, MAINTENANT);
    }

    @Nested
    @DisplayName("Bluetooth SIG — trames GATT")
    class Gatt {

        @Test
        @DisplayName("décode une température en Celsius, FLOAT 32 bits")
        void temperatureCelsius() {
            // Indicateurs 0x00 : Celsius, sans horodatage.
            // FLOAT little-endian : mantisse 0x0000F1 = 241, exposant 0xFF = -1 → 24,1 °C.
            List<LectureDecodee> lectures =
                    DecodeurGattBinaire.decoder(0x2A1C, octets("00 F1 00 00 FF"));

            assertThat(lectures).singleElement().satisfies(lecture -> {
                assertThat(lecture.parametre()).isEqualTo(Parametre.TEMPERATURE);
                assertThat(lecture.valeur()).isEqualByComparingTo(new BigDecimal("24.10"));
                assertThat(lecture.horodatageDeLAppareil()).isEmpty();
            });
        }

        @Test
        @DisplayName("convertit une température transmise en Fahrenheit")
        void temperatureFahrenheit() {
            // Indicateurs 0x01 : Fahrenheit. Mantisse 986, exposant -1 → 98,6 °F → 37,00 °C.
            List<LectureDecodee> lectures =
                    DecodeurGattBinaire.decoder(0x2A1C, octets("01 DA 03 00 FF"));

            assertThat(lectures.getFirst().valeur()).isEqualByComparingTo(new BigDecimal("37.00"));
        }

        @Test
        @DisplayName("lit l'horodatage de l'appareil lorsqu'il l'a joint")
        void temperatureHorodatee() {
            // Indicateurs 0x02 : horodatage présent. 2026-08-18 09:30:00, année en petit-boutiste.
            List<LectureDecodee> lectures =
                    DecodeurGattBinaire.decoder(0x2A1C, octets("02 71 01 00 FF EA 07 08 12 09 1E 00"));

            assertThat(lectures.getFirst().valeur()).isEqualByComparingTo(new BigDecimal("36.90"));
            assertThat(lectures.getFirst().horodatageDeLAppareil())
                    .as("l'écart entre prise et réception mesure la connectivité du domicile")
                    .contains(Instant.parse("2026-08-18T09:30:00Z"));
        }

        @Test
        @DisplayName("décode un poids en kilogrammes, au pas de 5 grammes")
        void poidsKilogrammes() {
            // Indicateurs 0x00 : kilogrammes. 0x3F48 = 16200 → 16200 × 0,005 = 81,00 kg.
            List<LectureDecodee> lectures =
                    DecodeurGattBinaire.decoder(0x2A9D, octets("00 48 3F"));

            assertThat(lectures).singleElement().satisfies(lecture -> {
                assertThat(lecture.parametre()).isEqualTo(Parametre.POIDS);
                assertThat(lecture.valeur()).isEqualByComparingTo(new BigDecimal("81.00"));
            });
        }

        @Test
        @DisplayName("convertit un poids transmis en livres")
        void poidsLivres() {
            // Indicateurs 0x01 : livres. 0x4E20 = 20000 → 200,00 lb → 90,718474 kg, lu au gramme.
            List<LectureDecodee> lectures =
                    DecodeurGattBinaire.decoder(0x2A9D, octets("01 20 4E"));

            assertThat(lectures.getFirst().valeur()).isEqualTo(new BigDecimal("90.718"));
        }

        @Test
        @DisplayName("garde le pas de 5 grammes : 77,925 kg ne devient pas 77,93 (relevé par VINA Banc d'objets)")
        void poidsAuPasDeCinqGrammes() {
            // 0x3CE1 = 15585 → 15585 × 0,005 = 77,925 kg. Arrondie au centième, la pesée était majorée de 5 g.
            List<LectureDecodee> lectures =
                    DecodeurGattBinaire.decoder(0x2A9D, octets("00 E1 3C"));

            assertThat(lectures.getFirst().valeur()).isEqualTo(new BigDecimal("77.925"));
        }

        @Test
        @DisplayName("décode saturation et pouls d'un oxymètre, deux SFLOAT")
        void oxymetre() {
            // Indicateurs 0x00. SFLOAT 0x0061 : exposant 0, mantisse 97 → 97 %.
            // SFLOAT 0x0048 : exposant 0, mantisse 72 → 72 battements par minute.
            List<LectureDecodee> lectures =
                    DecodeurGattBinaire.decoder(0x2A5E, octets("00 61 00 48 00"));

            assertThat(lectures).hasSize(2);
            assertThat(lectures.get(0).parametre()).isEqualTo(Parametre.SATURATION_OXYGENE);
            assertThat(lectures.get(0).valeur()).isEqualByComparingTo(new BigDecimal("97"));
            assertThat(lectures.get(1).parametre()).isEqualTo(Parametre.FREQUENCE_CARDIAQUE);
            assertThat(lectures.get(1).valeur()).isEqualByComparingTo(new BigDecimal("72"));
        }

        @Test
        @DisplayName("refuse une valeur que l'appareil déclare non mesurable")
        void valeurNonMesurable() {
            // SFLOAT 0x07FF : « non disponible ». Le prendre pour un nombre donnerait 2047 %.
            assertThatThrownBy(() -> DecodeurGattBinaire.decoder(0x2A5E, octets("00 FF 07 48 00")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("non mesurable");
        }

        @Test
        @DisplayName("décode une glycémie et la ramène en millimoles par litre")
        void glycemie() {
            // Indicateurs 0x06 : concentration présente, unité mol/L. Séquence 1, horodatage.
            // SFLOAT 0xC051, petit-boutiste : exposant 0xC = -4, mantisse 0x051 = 81
            // → 81 × 10⁻⁴ = 0,0081 mol/L → 8,1 mmol/L.
            List<LectureDecodee> lectures = DecodeurGattBinaire.decoder(0x2A18,
                    octets("06 01 00 EA 07 08 12 09 1E 00 51 C0"));

            assertThat(lectures).singleElement().satisfies(lecture -> {
                assertThat(lecture.parametre()).isEqualTo(Parametre.GLYCEMIE);
                assertThat(lecture.valeur()).isEqualByComparingTo(new BigDecimal("8.1"));
                assertThat(lecture.horodatageDeLAppareil())
                        .contains(Instant.parse("2026-08-18T09:30:00Z"));
            });
        }

        @Test
        @DisplayName("refuse une trame de glycémie ne portant qu'un contexte")
        void glycemieSansConcentration() {
            assertThatThrownBy(() -> DecodeurGattBinaire.decoder(0x2A18,
                    octets("00 01 00 EA 07 08 12 09 1E 00")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("sans concentration");
        }

        @Test
        @DisplayName("décode une tension artérielle en millimètres de mercure")
        void tension() {
            // Indicateurs 0x00 : mmHg, sans horodatage.
            // 0x0084 = 132 systolique, 0x0055 = 85 diastolique, 0x0066 = 102 moyenne.
            List<LectureDecodee> lectures =
                    DecodeurGattBinaire.decoder(0x2A35, octets("00 84 00 55 00 66 00"));

            assertThat(lectures).hasSize(2);
            assertThat(lectures.get(0).valeur()).isEqualByComparingTo(new BigDecimal("132"));
            assertThat(lectures.get(1).valeur()).isEqualByComparingTo(new BigDecimal("85"));
        }

        @Test
        @DisplayName("refuse une trame tronquée plutôt que de lire au-delà")
        void trameTronquee() {
            // Les indicateurs annoncent un horodatage que la trame ne porte pas.
            assertThatThrownBy(() -> DecodeurGattBinaire.decoder(0x2A1C, octets("02 71 01 00 FF")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("tronquée");

            assertThatThrownBy(() -> DecodeurGattBinaire.decoder(0x2A1C, octets("00")))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse une caractéristique qu'aucun décodeur ne couvre")
        void caracteristiqueInconnue() {
            assertThatThrownBy(() -> DecodeurGattBinaire.decoder(0x2A37, octets("00 48")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("0x2A37");
        }

        @Test
        @DisplayName("traite une année nulle comme une horloge non réglée, non comme l'an zéro")
        void horlogeNonReglee() {
            List<LectureDecodee> lectures =
                    DecodeurGattBinaire.decoder(0x2A1C, octets("02 71 01 00 FF 00 00 01 01 00 00 00"));

            assertThat(lectures.getFirst().horodatageDeLAppareil()).isEmpty();
        }
    }

    @Nested
    @DisplayName("LoRaWAN — Cayenne LPP")
    class CayenneLpp {

        @Test
        @DisplayName("décode une détection de présence")
        void presence() {
            // Canal 1, type 0x66 (présence), valeur 1.
            List<LectureDecodee> lectures = DecodeurCayenneLpp.decoder(octets("01 66 01"));

            assertThat(lectures).singleElement().satisfies(lecture -> {
                assertThat(lecture.parametre()).isEqualTo(Parametre.ACTIVITE);
                assertThat(lecture.valeur()).isEqualByComparingTo(BigDecimal.ONE);
            });
        }

        @Test
        @DisplayName("décode une température au dixième de degré, signée")
        void temperature() {
            // Canal 3, type 0x67, 0x0116 = 278 → 27,8 °C. Gros-boutiste, contrairement à GATT.
            assertThat(DecodeurCayenneLpp.decoder(octets("03 67 01 16")).getFirst().valeur())
                    .isEqualByComparingTo(new BigDecimal("27.8"));

            // 0xFF38 = -200 → -20,0 °C.
            assertThat(DecodeurCayenneLpp.decoder(octets("03 67 FF 38")).getFirst().valeur())
                    .isEqualByComparingTo(new BigDecimal("-20.0"));
        }

        @Test
        @DisplayName("ramène l'accéléromètre à la norme du vecteur")
        void accelerometre() {
            // Canal 5, type 0x71. x = 0, y = 0, z = 1000 milli-g → norme 1,000 g.
            List<LectureDecodee> lectures =
                    DecodeurCayenneLpp.decoder(octets("05 71 00 00 00 00 03 E8"));

            assertThat(lectures.getFirst().parametre()).isEqualTo(Parametre.CHUTE_DETECTEE);
            assertThat(lectures.getFirst().valeur()).isEqualByComparingTo(new BigDecimal("1.000"));
        }

        @Test
        @DisplayName("lit plusieurs capteurs dans une même trame")
        void trameMultiple() {
            // Présence sur le canal 1, température sur le canal 3.
            List<LectureDecodee> lectures =
                    DecodeurCayenneLpp.decoder(octets("01 66 01 03 67 01 16"));

            assertThat(lectures).hasSize(2);
            assertThat(lectures).extracting(LectureDecodee::parametre)
                    .containsExactly(Parametre.ACTIVITE, Parametre.TEMPERATURE);
        }

        @Test
        @DisplayName("saute les mesures d'ambiance sans usage clinique, sans perdre le reste")
        void champsIgnores() {
            // Humidité (0x68) puis présence : l'humidité ne doit pas faire perdre la présence.
            List<LectureDecodee> lectures =
                    DecodeurCayenneLpp.decoder(octets("02 68 64 01 66 01"));

            assertThat(lectures).singleElement()
                    .extracting(LectureDecodee::parametre).isEqualTo(Parametre.ACTIVITE);
        }

        @Test
        @DisplayName("refuse un type inconnu, dont la taille du champ l'est aussi")
        void typeInconnu() {
            // Poursuivre repartirait au mauvais octet et produirait des valeurs plausibles et fausses.
            assertThatThrownBy(() -> DecodeurCayenneLpp.decoder(octets("01 FE 00 01 66 01")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("0xFE");
        }

        @Test
        @DisplayName("refuse une trame tronquée")
        void trameTronquee() {
            assertThatThrownBy(() -> DecodeurCayenneLpp.decoder(octets("03 67 01")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("tronquée");
            assertThatThrownBy(() -> DecodeurCayenneLpp.decoder(octets("01")))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse une trame lisible mais sans donnée exploitable")
        void trameSansDonneeUtile() {
            assertThatThrownBy(() -> DecodeurCayenneLpp.decoder(octets("02 68 64")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("sans aucune donnée exploitable");
        }
    }

    @Nested
    @DisplayName("Zigbee — grappe IAS Zone")
    class IasZone {

        @Test
        @DisplayName("décode une alarme de mouvement")
        void alarmeMouvement() {
            // État 0x0001 : bit 0 levé — alarme 1.
            List<LectureDecodee> lectures = DecodeurZclIasZone.decoder(
                    DecodeurZclIasZone.TypeDeZone.MOUVEMENT, octets("01 00"));

            assertThat(lectures).singleElement().satisfies(lecture -> {
                assertThat(lecture.parametre()).isEqualTo(Parametre.ACTIVITE);
                assertThat(lecture.valeur()).isEqualByComparingTo(BigDecimal.ONE);
            });
        }

        @Test
        @DisplayName("décode un retour au repos")
        void retourAuRepos() {
            assertThat(DecodeurZclIasZone.decoder(DecodeurZclIasZone.TypeDeZone.MOUVEMENT,
                    octets("00 00")).getFirst().valeur()).isEqualByComparingTo(BigDecimal.ZERO);
        }

        @Test
        @DisplayName("rapporte une chute selon le type de zone déclaré")
        void chute() {
            assertThat(DecodeurZclIasZone.decoder(DecodeurZclIasZone.TypeDeZone.CHUTE,
                    octets("02 00")).getFirst().parametre()).isEqualTo(Parametre.CHUTE_DETECTEE);
        }

        @Test
        @DisplayName("refuse d'interpréter l'état d'un capteur saboté")
        void sabotage() {
            // Bit 2 : sabotage. Lire « pas d'alarme » serait rassurant et faux.
            assertThatThrownBy(() -> DecodeurZclIasZone.decoder(
                    DecodeurZclIasZone.TypeDeZone.MOUVEMENT, octets("04 00")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("sabotage");
        }

        @Test
        @DisplayName("distingue « rien ne s'est passé » de « nous ne savons plus rien »")
        void defautDeSupervision() {
            // Bit 4 : le capteur n'a pas donné signe de vie dans le délai attendu.
            assertThatThrownBy(() -> DecodeurZclIasZone.decoder(
                    DecodeurZclIasZone.TypeDeZone.MOUVEMENT, octets("10 00")))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("n'a pas donné signe de vie");
        }

        @Test
        @DisplayName("signale une batterie faible sans en faire une mesure clinique")
        void batterieFaible() {
            assertThat(DecodeurZclIasZone.batterieFaible(octets("08 00"))).isTrue();
            assertThat(DecodeurZclIasZone.batterieFaible(octets("00 00"))).isFalse();
            assertThat(DecodeurZclIasZone.batterieFaible(null)).isFalse();
        }

        @Test
        @DisplayName("refuse une notification trop courte")
        void trameTropCourte() {
            assertThatThrownBy(() -> DecodeurZclIasZone.decoder(
                    DecodeurZclIasZone.TypeDeZone.MOUVEMENT, octets("01")))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Aiguillage vers le décodeur du modèle")
    class Aiguillage {

        private ModeleAppareil modele(String code) {
            return CatalogueDesModeles.parCode(code).orElseThrow();
        }

        @Test
        @DisplayName("choisit le décodeur GATT pour un appareil Bluetooth")
        void appareilBluetooth() {
            TrameRecue trame = trameBinaire("BLE-OXYMETRE-GENERIQUE", "00 61 00 48 00",
                    Map.of("caracteristiqueGatt", "0x2A5E"));

            assertThat(DecodeurDeTrames.decoder(modele("BLE-OXYMETRE-GENERIQUE"), trame))
                    .hasSize(2);
        }

        @Test
        @DisplayName("accepte la caractéristique en hexadécimal comme en décimal")
        void notationDeLaCaracteristique() {
            ModeleAppareil oxymetre = modele("BLE-OXYMETRE-GENERIQUE");

            assertThat(DecodeurDeTrames.decoder(oxymetre,
                    trameBinaire("BLE-OXYMETRE-GENERIQUE", "00 61 00 48 00",
                            Map.of("caracteristiqueGatt", "10846"))))
                    .hasSize(2);
        }

        @Test
        @DisplayName("exige de savoir de quelle caractéristique GATT vient la trame")
        void caracteristiqueManquante() {
            TrameRecue trame =
                    trameBinaire("BLE-OXYMETRE-GENERIQUE", "00 61 00 48 00", Map.of());

            assertThatThrownBy(() -> DecodeurDeTrames.decoder(modele("BLE-OXYMETRE-GENERIQUE"), trame))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("se lit autrement selon la caractéristique");
        }

        @Test
        @DisplayName("refuse une mesure que le modèle ne recueille pas")
        void parametreEtranger() {
            // Une trame de température présentée comme venant d'un oxymètre : appareil mal apparié
            // ou trame mal formée. Dans les deux cas la mesure ne doit pas atteindre le dossier.
            //
            // Le refus porte désormais sur l'absence de *tout* paramètre déclaré : un paramètre
            // supplémentaire à côté de ceux qu'on attend est ignoré, ce qui évite de faire taire
            // un appareil dont le micrologiciel ajoute une voie. Ici, aucun ne concorde.
            TrameRecue trame = trameBinaire("BLE-OXYMETRE-GENERIQUE", "00 F1 00 00 FF",
                    Map.of("caracteristiqueGatt", "0x2A1C"));

            assertThatThrownBy(() -> DecodeurDeTrames.decoder(modele("BLE-OXYMETRE-GENERIQUE"), trame))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("aucun des paramètres");
        }

        @Test
        @DisplayName("refuse un décodage demandé pour un autre modèle que celui de la trame")
        void modeleDiscordant() {
            TrameRecue trame = trameBinaire("BLE-BALANCE-GENERIQUE", "00 48 3F", Map.of());

            assertThatThrownBy(() -> DecodeurDeTrames.decoder(modele("BLE-OXYMETRE-GENERIQUE"), trame))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("annonce le modèle");
        }

        @Test
        @DisplayName("décode le JSON normalisé de la plateforme")
        void jsonNormalise() {
            TrameRecue trame = new TrameRecue("SN-JSON", "RELAIS-VOCAL", null,
                    Map.of("parametre", "POIDS", "valeur", "81,4",
                            "priseA", "2026-08-18T09:30:00Z"),
                    MAINTENANT);

            List<LectureDecodee> lectures = DecodeurDeTrames.decoder(modele("RELAIS-VOCAL"), trame);

            assertThat(lectures).singleElement().satisfies(lecture -> {
                assertThat(lecture.parametre()).isEqualTo(Parametre.POIDS);
                assertThat(lecture.valeur())
                        .as("la virgule décimale française est acceptée")
                        .isEqualByComparingTo(new BigDecimal("81.4"));
                assertThat(lecture.horodatageDeLAppareil())
                        .contains(Instant.parse("2026-08-18T09:30:00Z"));
            });
        }

        @Test
        @DisplayName("décode un événement plutôt qu'une valeur numérique")
        void evenementJson() {
            TrameRecue trame = new TrameRecue("SN-PENDENTIF", "CELL-CHUTE-WEBHOOK", null,
                    Map.of("evenement", "CHUTE_DETECTEE", "priseA", "2026-08-18T11:58:00Z"),
                    MAINTENANT);

            assertThat(DecodeurDeTrames.decoder(modele("CELL-CHUTE-WEBHOOK"), trame))
                    .singleElement()
                    .extracting(LectureDecodee::parametre).isEqualTo(Parametre.CHUTE_DETECTEE);
        }

        @Test
        @DisplayName("décode le JSON d'un fabricant de pilulier par table de correspondance")
        void jsonFabricant() {
            TrameRecue trame = new TrameRecue("SN-PILULIER", "CELL-PILULIER-JSON", null,
                    Map.of("event_type", "compartment_opened", "timestamp", "2026-08-18T08:05:00Z"),
                    MAINTENANT);

            assertThat(DecodeurDeTrames.decoder(modele("CELL-PILULIER-JSON"), trame))
                    .singleElement().satisfies(lecture -> {
                        assertThat(lecture.parametre()).isEqualTo(Parametre.PRISE_MEDICAMENT);
                        assertThat(lecture.horodatageDeLAppareil())
                                .contains(Instant.parse("2026-08-18T08:05:00Z"));
                    });
        }

        @Test
        @DisplayName("refuse un événement de fabricant non reconnu")
        void evenementFabricantInconnu() {
            TrameRecue trame = new TrameRecue("SN-PILULIER", "CELL-PILULIER-JSON", null,
                    Map.of("event_type", "device_shaken"), MAINTENANT);

            assertThatThrownBy(() -> DecodeurDeTrames.decoder(modele("CELL-PILULIER-JSON"), trame))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("device_shaken");
        }

        @Test
        @DisplayName("refuse un horodatage illisible plutôt que de retomber sur la réception")
        void horodatageIllisible() {
            TrameRecue trame = new TrameRecue("SN-JSON", "RELAIS-VOCAL", null,
                    Map.of("parametre", "POIDS", "valeur", "81", "priseA", "hier matin"),
                    MAINTENANT);

            assertThatThrownBy(() -> DecodeurDeTrames.decoder(modele("RELAIS-VOCAL"), trame))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ISO 8601");
        }

        @Test
        @DisplayName("refuse un paramètre et une valeur illisibles")
        void jsonMalForme() {
            ModeleAppareil relais = modele("RELAIS-VOCAL");

            assertThatThrownBy(() -> DecodeurDeTrames.decoder(relais,
                    new TrameRecue("SN", "RELAIS-VOCAL", null, Map.of("parametre", "POIDS"),
                            MAINTENANT)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("valeur");

            assertThatThrownBy(() -> DecodeurDeTrames.decoder(relais,
                    new TrameRecue("SN", "RELAIS-VOCAL", null,
                            Map.of("parametre", "TAILLE", "valeur", "170"), MAINTENANT)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("TAILLE");

            assertThatThrownBy(() -> DecodeurDeTrames.decoder(relais,
                    new TrameRecue("SN", "RELAIS-VOCAL", null,
                            Map.of("parametre", "POIDS", "valeur", "beaucoup"), MAINTENANT)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("illisible");
        }

        @Test
        @DisplayName("refuse un type de zone IAS inconnu")
        void zoneInconnue() {
            TrameRecue trame = trameBinaire("ZIGBEE-CHUTE-IAS", "01 00",
                    Map.of("typeDeZone", "OUVERTURE"));

            assertThatThrownBy(() -> DecodeurDeTrames.decoder(modele("ZIGBEE-CHUTE-IAS"), trame))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("OUVERTURE");
        }

        @Test
        @DisplayName("exige un modèle et une trame")
        void argumentsObligatoires() {
            assertThatThrownBy(() -> DecodeurDeTrames.decoder(null, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Trame reçue")
    class Trames {

        @Test
        @DisplayName("refuse une trame sans appareil, sans modèle ou vide")
        void champsObligatoires() {
            assertThatThrownBy(() -> new TrameRecue(" ", "MODELE", new byte[] {1}, null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("numéro de série");
            assertThatThrownBy(() -> new TrameRecue("SN", " ", new byte[] {1}, null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("modèle");
            assertThatThrownBy(() -> new TrameRecue("SN", "MODELE", new byte[0], Map.of(), MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("vide");
            assertThatThrownBy(() -> new TrameRecue("SN", "MODELE", new byte[] {1}, null, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("recopie sa charge pour qu'aucun appelant ne la modifie après coup")
        void chargeImmuable() {
            byte[] origine = {1, 2, 3};
            TrameRecue trame = new TrameRecue("SN", "MODELE", origine, null, MAINTENANT);

            origine[0] = 99;
            trame.charge()[1] = 99;

            assertThat(trame.charge()).containsExactly(1, 2, 3);
        }

        @Test
        @DisplayName("compare deux trames par le contenu de leur charge, non par référence")
        void egaliteParContenu() {
            TrameRecue premiere = new TrameRecue("SN", "MODELE", new byte[] {1, 2}, null, MAINTENANT);
            TrameRecue seconde = new TrameRecue("SN", "MODELE", new byte[] {1, 2}, null, MAINTENANT);
            TrameRecue autre = new TrameRecue("SN", "MODELE", new byte[] {1, 3}, null, MAINTENANT);

            assertThat(premiere).isEqualTo(seconde).hasSameHashCodeAs(seconde);
            assertThat(premiere).isNotEqualTo(autre);
            assertThat(premiere.toString()).contains("MODELE").contains("2 octets");
            assertThat(premiere.estBinaire()).isTrue();
        }
    }

    @Nested
    @DisplayName("Ce que le simulateur d'objets a révélé")
    class ToleranceEprouveeParLeSimulateur {

        @Test
        @DisplayName("un paramètre supplémentaire est ignoré, non rejeté avec toute la trame")
        void parametreSupplementaireIgnore() {
            // Un capteur de mouvement LoRaWAN transmet la température ambiante dans la même trame
            // que la présence. Rejeter l'ensemble ferait taire un appareil qui fonctionne —
            // souvent après une mise à jour de micrologiciel qui ajoute une voie.
            List<LectureDecodee> lectures = DecodeurDeTrames.decoder(
                    CatalogueDesModeles.parCode("LORA-MOUVEMENT-LPP").orElseThrow(),
                    trameBinaire("LORA-MOUVEMENT-LPP", "0166010267 00D7", Map.of()));

            assertThat(lectures).extracting(LectureDecodee::parametre)
                    .containsExactly(Parametre.ACTIVITE);
        }

        @Test
        @DisplayName("une trame dont aucun paramètre n'est déclaré reste refusée")
        void aucunParametreDeclare() {
            // La protection demeure là où elle compte : une glycémie attribuée à un thermomètre
            // passerait ensuite toutes les vérifications suivantes.
            assertThatThrownBy(() -> DecodeurDeTrames.decoder(
                    CatalogueDesModeles.parCode("LORA-MOUVEMENT-LPP").orElseThrow(),
                    trameBinaire("LORA-MOUVEMENT-LPP", "026700D7", Map.of())))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("aucun des paramètres");
        }

        @Test
        @DisplayName("le type de zone se déduit du modèle quand le capteur ne le déclare pas")
        void typeDeZoneDeduitDuModele() {
            // Sans cette déduction, un détecteur de chute qui omet le champ voyait son alarme
            // interprétée comme un mouvement : la trame était refusée, ou pire, comptée comme une
            // activité normale un jour où la personne était tombée.
            List<LectureDecodee> lectures = DecodeurDeTrames.decoder(
                    CatalogueDesModeles.parCode("ZIGBEE-CHUTE-IAS").orElseThrow(),
                    trameBinaire("ZIGBEE-CHUTE-IAS", "0100", Map.of()));

            assertThat(lectures).extracting(LectureDecodee::parametre)
                    .containsExactly(Parametre.CHUTE_DETECTEE);
        }

        @Test
        @DisplayName("le champ déclaré par le capteur l'emporte sur la déduction")
        void typeDeZoneDeclareLEmporte() {
            // La zone déclarée contredit la déduction (un modèle de chute) : si le champ était ignoré,
            // l'alarme serait lue comme une chute. Lue comme un mouvement, elle donne une activité,
            // que ce modèle ne recueille pas — le refus nomme ACTIVITE, preuve que la déclaration a
            // décidé. Constat 1 de vina-banc-objets : l'essai envoyait « typeZone », champ inconnu,
            // et passait par la seule déduction.
            ModeleAppareil chute = CatalogueDesModeles.parCode("ZIGBEE-CHUTE-IAS").orElseThrow();

            assertThatThrownBy(() -> DecodeurDeTrames.decoder(chute,
                    trameBinaire("ZIGBEE-CHUTE-IAS", "0100", Map.of("typeDeZone", "MOUVEMENT"))))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("aucun des paramètres décodés (ACTIVITE)");
            assertThat(DecodeurDeTrames.decoder(chute,
                    trameBinaire("ZIGBEE-CHUTE-IAS", "0100", Map.of("typeDeZone", " chute "))))
                    .as("la déclaration se lit sans égard à la casse ni aux espaces")
                    .extracting(LectureDecodee::parametre).containsExactly(Parametre.CHUTE_DETECTEE);
        }

        @Test
        @DisplayName("un champ au nom approchant n'est pas une déclaration : la déduction s'applique")
        void champApprochantIgnore() {
            List<LectureDecodee> lectures = DecodeurDeTrames.decoder(
                    CatalogueDesModeles.parCode("ZIGBEE-CHUTE-IAS").orElseThrow(),
                    trameBinaire("ZIGBEE-CHUTE-IAS", "0100", Map.of("typeZone", "MOUVEMENT")));

            assertThat(lectures).extracting(LectureDecodee::parametre)
                    .containsExactly(Parametre.CHUTE_DETECTEE);
        }
    }
}
