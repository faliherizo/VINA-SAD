package ca.vinaitsolution.telesoin.domain.objetconnecte;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Symétrie entre l'encodage simulé et le décodage de production.
 *
 * <p>Ces essais sont ceux qui apprennent quelque chose. Un jeu de trames écrites à la main n'éprouve
 * que le décodeur, et se contente donc d'énoncer deux fois la même compréhension du format — juste
 * ou fausse. Encoder puis décoder éprouve la <em>cohérence</em> des deux sens, et c'est là que se
 * logent les erreurs d'exposant, d'ordre des octets et de résolution : celles qui ne se signalent
 * pas et produisent des valeurs plausibles.
 *
 * <p>Le simulateur sert aussi ailleurs : essais avant réception du matériel, démonstration sans
 * appareil, et diagnostic d'un domicile silencieux — où l'on ignore si le défaut vient de
 * l'appareil, du réseau ou de la plateforme.
 */
@DisplayName("Simulation et décodage — aller-retour")
class SimulationAllerRetourTest {

    private static final Instant PRISE_A = Instant.parse("2026-08-18T09:30:00Z");
    private static final Instant RECUE_A = Instant.parse("2026-08-18T12:00:00Z");

    /** Prise à 9 h 30, reçue à midi : le cas d'un domicile temporairement sans réseau. */
    private static final SimulateurDAppareil.Horodatage HORODATAGE =
            new SimulateurDAppareil.Horodatage(PRISE_A, RECUE_A);

    private static ModeleAppareil modele(String code) {
        return CatalogueDesModeles.parCode(code).orElseThrow();
    }

    /** Chaque famille, avec une valeur physiologiquement plausible et le paramètre attendu. */
    static Stream<Arguments> appareils() {
        return Stream.of(
                Arguments.of("BLE-THERMO-GENERIQUE", new BigDecimal("38.4"), Parametre.TEMPERATURE),
                Arguments.of("BLE-BALANCE-GENERIQUE", new BigDecimal("81.35"), Parametre.POIDS),
                Arguments.of("BLE-OXYMETRE-GENERIQUE", new BigDecimal("94"),
                        Parametre.SATURATION_OXYGENE),
                Arguments.of("BLE-GLUCOMETRE-GENERIQUE", new BigDecimal("8.1"), Parametre.GLYCEMIE),
                Arguments.of("BLE-TENSIOMETRE-GENERIQUE", new BigDecimal("148"),
                        Parametre.TENSION_SYSTOLIQUE),
                Arguments.of("LORA-MOUVEMENT-LPP", BigDecimal.ONE, Parametre.ACTIVITE),
                Arguments.of("ZIGBEE-CHUTE-IAS", BigDecimal.ONE, Parametre.CHUTE_DETECTEE),
                Arguments.of("CELL-PILULIER-JSON", BigDecimal.ONE, Parametre.PRISE_MEDICAMENT),
                Arguments.of("CELL-CHUTE-WEBHOOK", BigDecimal.ONE, Parametre.CHUTE_DETECTEE),
                Arguments.of("RELAIS-VOCAL", new BigDecimal("36.8"), Parametre.TEMPERATURE));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("appareils")
    @DisplayName("la trame simulée se décode et rend le paramètre attendu")
    void allerRetour(String code, BigDecimal valeur, Parametre attendu) {
        ModeleAppareil modele = modele(code);

        TrameRecue trame = SimulateurDAppareil.simuler(modele, "SN-SIMULE", valeur, HORODATAGE);
        List<LectureDecodee> lectures = DecodeurDeTrames.decoder(modele, trame);

        assertThat(lectures).isNotEmpty();
        assertThat(lectures).extracting(LectureDecodee::parametre).contains(attendu);
        assertThat(trame.numeroDeSerieAppareil()).isEqualTo("SN-SIMULE");
        assertThat(trame.codeModele()).isEqualTo(modele.code());
    }

    @Nested
    @DisplayName("Fidélité de la valeur")
    class Fidelite {

        @Test
        @DisplayName("une température traverse l'encodage sans perte")
        void temperature() {
            ModeleAppareil thermometre = modele("BLE-THERMO-GENERIQUE");

            TrameRecue trame = SimulateurDAppareil.simuler(thermometre, "SN-T",
                    new BigDecimal("38.4"), HORODATAGE);
            LectureDecodee lecture = DecodeurDeTrames.decoder(thermometre, trame).getFirst();

            assertThat(lecture.valeur()).isEqualByComparingTo(new BigDecimal("38.4"));
            assertThat(lecture.horodatageDeLAppareil()).contains(PRISE_A);
        }

        @Test
        @DisplayName("un poids traverse l'encodage au pas de cinq grammes")
        void poids() {
            ModeleAppareil balance = modele("BLE-BALANCE-GENERIQUE");

            TrameRecue trame = SimulateurDAppareil.simuler(balance, "SN-B",
                    new BigDecimal("81.35"), HORODATAGE);
            LectureDecodee lecture = DecodeurDeTrames.decoder(balance, trame).getFirst();

            assertThat(lecture.valeur()).isEqualByComparingTo(new BigDecimal("81.35"));
        }

        @Test
        @DisplayName("une glycémie traverse la conversion mol/L ↔ mmol/L sans dérive")
        void glycemie() {
            ModeleAppareil glucometre = modele("BLE-GLUCOMETRE-GENERIQUE");

            for (String valeur : List.of("4.2", "8.1", "15.7", "22.4")) {
                TrameRecue trame = SimulateurDAppareil.simuler(glucometre, "SN-G",
                        new BigDecimal(valeur), HORODATAGE);

                assertThat(DecodeurDeTrames.decoder(glucometre, trame).getFirst().valeur())
                        .as("glycémie de %s mmol/L", valeur)
                        .isEqualByComparingTo(new BigDecimal(valeur));
            }
        }

        @Test
        @DisplayName("un oxymètre rend saturation et pouls, cohérents entre eux")
        void oxymetre() {
            ModeleAppareil oxymetre = modele("BLE-OXYMETRE-GENERIQUE");

            TrameRecue desaturation = SimulateurDAppareil.simuler(oxymetre, "SN-O",
                    new BigDecimal("88"), HORODATAGE);
            List<LectureDecodee> lectures = DecodeurDeTrames.decoder(oxymetre, desaturation);

            assertThat(lectures).hasSize(2);
            assertThat(lectures.get(0).valeur()).isEqualByComparingTo(new BigDecimal("88"));
            assertThat(lectures.get(1).valeur())
                    .as("une désaturation s'accompagne d'une tachycardie — une trame simulée qui "
                            + "l'ignorerait n'éprouverait pas les règles de conjonction")
                    .isGreaterThan(new BigDecimal("100"));
        }

        @Test
        @DisplayName("une tension rend une diastolique inférieure à la systolique")
        void tension() {
            ModeleAppareil tensiometre = modele("BLE-TENSIOMETRE-GENERIQUE");

            TrameRecue trame = SimulateurDAppareil.simuler(tensiometre, "SN-TA",
                    new BigDecimal("148"), HORODATAGE);
            List<LectureDecodee> lectures = DecodeurDeTrames.decoder(tensiometre, trame);

            assertThat(lectures.get(0).valeur()).isEqualByComparingTo(new BigDecimal("148"));
            assertThat(lectures.get(1).valeur()).isLessThan(lectures.get(0).valeur());
        }

        @Test
        @DisplayName("un capteur de mouvement distingue la détection du repos")
        void mouvement() {
            ModeleAppareil capteur = modele("LORA-MOUVEMENT-LPP");

            assertThat(DecodeurDeTrames.decoder(capteur,
                    SimulateurDAppareil.simuler(capteur, "SN-M", BigDecimal.ONE, HORODATAGE))
                    .getFirst().valeur()).isEqualByComparingTo(BigDecimal.ONE);

            assertThat(DecodeurDeTrames.decoder(capteur,
                    SimulateurDAppareil.simuler(capteur, "SN-M", BigDecimal.ZERO, HORODATAGE))
                    .getFirst().valeur()).isEqualByComparingTo(BigDecimal.ZERO);
        }
    }

    @Nested
    @DisplayName("Limites assumées")
    class Limites {

        @Test
        @DisplayName("refuse d'encoder une valeur qui déborderait le SFLOAT")
        void debordementSflout() {
            ModeleAppareil oxymetre = modele("BLE-OXYMETRE-GENERIQUE");

            // Un encodage silencieusement tronqué produirait exactement l'erreur que ce simulateur
            // doit servir à détecter.
            assertThatThrownBy(() -> SimulateurDAppareil.simuler(oxymetre, "SN-O",
                    new BigDecimal("99999"), HORODATAGE))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("hors de portée");
        }

        @Test
        @DisplayName("refuse une famille sans caractéristique GATT connue")
        void familleSansCaracteristique() {
            assertThatThrownBy(() -> SimulateurDAppareil.simuler(
                    new ModeleAppareil("ESSAI", "F", "M",
                            ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil.PILULIER,
                            ModeleAppareil.StatutCommercial.COMMERCIALISE, "sans objet",
                            List.of(Parametre.PRISE_MEDICAMENT), "—", java.time.Duration.ofHours(1),
                            ProtocoleTransport.BLE_GATT, FormatMessage.GATT_BINAIRE, "BLE",
                            false, 0, java.time.Duration.ofDays(1), "—", "—", "—", "—", "—",
                            java.time.Duration.ofDays(1), "—", "—", "—"),
                    "SN", BigDecimal.ONE, HORODATAGE))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("Aucune caractéristique GATT connue");
        }

        @Test
        @DisplayName("exige un modèle")
        void modeleObligatoire() {
            assertThatThrownBy(() -> SimulateurDAppareil.simuler(null, "SN", BigDecimal.ONE, HORODATAGE))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Catalogue des modèles")
    class Catalogue {

        @Test
        @DisplayName("couvre les huit familles d'objets énumérées à la section 9 de l'avis")
        void couvertureDeLAvis() {
            List<ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil> couvertes =
                    CatalogueDesModeles.tous().stream().map(ModeleAppareil::famille).distinct()
                            .toList();

            assertThat(couvertes).contains(
                    ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil.THERMOMETRE,
                    ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil.BALANCE,
                    ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil.OXYMETRE,
                    ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil.GLUCOMETRE,
                    ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil.PILULIER,
                    ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil.DETECTEUR_DE_CHUTE,
                    ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil.CAPTEUR_DE_MOUVEMENT);
        }

        @Test
        @DisplayName("renseigne les vingt-trois rubriques exigées pour chaque modèle")
        void ficheComplete() {
            assertThat(CatalogueDesModeles.tous()).allSatisfy(modele -> {
                assertThat(modele.fabricant()).isNotBlank();
                assertThat(modele.modele()).isNotBlank();
                assertThat(modele.statutCommercial()).isNotNull();
                assertThat(modele.homologationSanteCanada()).isNotBlank();
                assertThat(modele.parametresRecueillis()).isNotEmpty();
                assertThat(modele.precision()).isNotBlank();
                assertThat(modele.frequenceDeCollecte()).isNotNull();
                assertThat(modele.connectivite()).isNotBlank();
                assertThat(modele.autonomie()).isNotNull();
                assertThat(modele.appariement()).isNotBlank();
                assertThat(modele.installation()).isNotBlank();
                assertThat(modele.entretien()).isNotBlank();
                assertThat(modele.desinfection()).isNotBlank();
                assertThat(modele.dureeDeVie()).isNotNull();
                assertThat(modele.miseAJourMicrologiciel()).isNotBlank();
                assertThat(modele.cybersecurite()).isNotBlank();
                assertThat(modele.optionSansTelephone()).isNotBlank();
            });
        }

        @Test
        @DisplayName("offre au moins un appareil par famille à l'usager sans téléphone ni Internet")
        void sansTelephoneNiInternet() {
            List<ModeleAppareil> autonomes = CatalogueDesModeles.sansTelephoneNiInternet();

            assertThat(autonomes)
                    .as("l'avis pose explicitement la question de l'usager sans téléphone "
                            + "intelligent, sans tablette et sans Wi-Fi")
                    .isNotEmpty();
            assertThat(autonomes).allSatisfy(modele ->
                    assertThat(modele.protocole().exigeUnePasserelle()).isFalse());
        }

        @Test
        @DisplayName("n'affirme aucune homologation qui n'ait été vérifiée")
        void homologationHonnete() {
            assertThat(CatalogueDesModeles.tous()).allSatisfy(modele ->
                    assertThat(modele.homologationSanteCanada())
                            .as("un champ affirmant « homologué » sans référence vérifiable "
                                    + "dispenserait de poser la question avant un déploiement")
                            .doesNotContainIgnoringCase("homologué par Santé Canada"));
        }

        @Test
        @DisplayName("retrouve un modèle sans égard à la casse, et rend vide sur un code inconnu")
        void recherche() {
            assertThat(CatalogueDesModeles.parCode("ble-thermo-generique")).isPresent();
            assertThat(CatalogueDesModeles.parCode("INEXISTANT")).isEmpty();
            assertThat(CatalogueDesModeles.parCode(null)).isEmpty();
        }

        @Test
        @DisplayName("refuse un modèle annonçant le hors-ligne sans mémoire de retransmission")
        void horsLigneSansMemoire() {
            assertThatThrownBy(() -> new ModeleAppareil("X", "F", "M",
                    ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil.BALANCE,
                    ModeleAppareil.StatutCommercial.COMMERCIALISE, "—",
                    List.of(Parametre.POIDS), "—", java.time.Duration.ofHours(1),
                    ProtocoleTransport.BLE_GATT, FormatMessage.GATT_BINAIRE, "BLE",
                    true, 0, java.time.Duration.ofDays(1), "—", "—", "—", "—", "—",
                    java.time.Duration.ofDays(1), "—", "—", "—"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("combien de mesures il mémorise");
        }
    }
}
