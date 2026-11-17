package ca.vinaitsolution.telesoin.domain.objetconnecte;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Invariantes de l'appairage et de la fiche d'un modèle.
 *
 * <p>L'appairage porte la règle la plus lourde de conséquence de tout le contexte : c'est lui qui
 * décide au dossier de quel usager va une mesure. Une erreur ici ne produit pas une valeur fausse,
 * elle produit une valeur juste attribuée à la mauvaise personne — un incident de confidentialité
 * qui ne se découvre qu'en relisant les dossiers.
 */
@DisplayName("Appairage et fiche de modèle")
class AppairageEtFicheTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement SQ_CN =
            IdentifiantEtablissement.capitaleNationale();
    private static final Instant APPAIRE_A = Instant.parse("2026-08-18T09:00:00Z");
    private static final ModeleAppareil OXYMETRE =
            CatalogueDesModeles.parCode("BLE-OXYMETRE-GENERIQUE").orElseThrow();

    private static AppairageAppareil appairer() {
        return AppairageAppareil.appairer("oxy-1", OXYMETRE, USAGER, SQ_CN, "inf.tremblay",
                APPAIRE_A);
    }

    @Nested
    @DisplayName("Appairage")
    class Appairages {

        @Test
        @DisplayName("normalise le numéro de série et retient le modèle")
        void appairageNominal() {
            AppairageAppareil appairage = appairer();

            assertThat(appairage.numeroDeSerie())
                    .as("« oxy-1 » et « OXY-1 » désignent le même appareil physique")
                    .isEqualTo("OXY-1");
            assertThat(appairage.codeModele()).isEqualTo("BLE-OXYMETRE-GENERIQUE");
            assertThat(appairage.usager()).isEqualTo(USAGER);
            assertThat(appairage.etablissement()).isEqualTo(SQ_CN);
            assertThat(appairage.appairePar()).isEqualTo("inf.tremblay");
            assertThat(appairage.appairéA()).isEqualTo(APPAIRE_A);
            assertThat(appairage.termineA()).isEmpty();
            assertThat(appairage.motifDeFin()).isEmpty();
        }

        @Test
        @DisplayName("refuse un appairage sans appareil, sans modèle, sans usager ou sans auteur")
        void champsObligatoires() {
            assertThatThrownBy(() -> AppairageAppareil.appairer(" ", OXYMETRE, USAGER, SQ_CN, "a",
                    APPAIRE_A)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("numéro de série");
            assertThatThrownBy(() -> AppairageAppareil.appairer("SN", null, USAGER, SQ_CN, "a",
                    APPAIRE_A)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("modèle");
            assertThatThrownBy(() -> AppairageAppareil.appairer("SN", OXYMETRE, null, SQ_CN, "a",
                    APPAIRE_A)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> AppairageAppareil.appairer("SN", OXYMETRE, USAGER, null, "a",
                    APPAIRE_A)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> AppairageAppareil.appairer("SN", OXYMETRE, USAGER, SQ_CN, " ",
                    APPAIRE_A)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("imputable");
        }

        @Test
        @DisplayName("se clôt avec un motif, jamais sans")
        void cloture() {
            AppairageAppareil appairage = appairer();
            Instant fin = APPAIRE_A.plus(Duration.ofDays(30));

            assertThatThrownBy(() -> appairage.terminer("  ", fin))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("n'appellent pas la même suite");
            assertThatThrownBy(() -> appairage.terminer(null, fin))
                    .isInstanceOf(RegleMetierViolee.class);

            appairage.terminer("  Récupération de fin de suivi  ", fin);

            assertThat(appairage.termineA()).contains(fin);
            assertThat(appairage.motifDeFin()).contains("Récupération de fin de suivi");
        }

        @Test
        @DisplayName("ne se clôt pas deux fois")
        void doubleCloture() {
            AppairageAppareil appairage = appairer();
            appairage.terminer("Récupéré", APPAIRE_A.plus(Duration.ofDays(1)));

            assertThatThrownBy(() -> appairage.terminer("Encore",
                    APPAIRE_A.plus(Duration.ofDays(2))))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà terminé");
        }

        @Test
        @DisplayName("délimite précisément la période où il est actif")
        void periodeDActivite() {
            AppairageAppareil appairage = appairer();

            assertThat(appairage.estActifA(APPAIRE_A.minus(Duration.ofMinutes(1))))
                    .as("une trame antérieure à l'appairage ne lui appartient pas")
                    .isFalse();
            assertThat(appairage.estActifA(APPAIRE_A)).isTrue();
            assertThat(appairage.estActifA(APPAIRE_A.plus(Duration.ofDays(365)))).isTrue();

            Instant fin = APPAIRE_A.plus(Duration.ofDays(30));
            appairage.terminer("Récupéré", fin);

            assertThat(appairage.estActifA(fin.minus(Duration.ofSeconds(1)))).isTrue();
            assertThat(appairage.estActifA(fin))
                    .as("une trame reçue à l'instant de la clôture ne s'y range plus")
                    .isFalse();
        }

        @Test
        @DisplayName("se reconstitue depuis la persistance dans son état exact")
        void reconstitution() {
            Instant fin = APPAIRE_A.plus(Duration.ofDays(10));

            AppairageAppareil appairage = AppairageAppareil.reconstituer("OXY-9",
                    "BLE-OXYMETRE-GENERIQUE", USAGER, SQ_CN, "inf.lavoie", APPAIRE_A, fin, "Panne");

            assertThat(appairage.termineA()).contains(fin);
            assertThat(appairage.motifDeFin()).contains("Panne");
            assertThat(appairage.estActifA(fin.plus(Duration.ofDays(1)))).isFalse();
        }
    }

    @Nested
    @DisplayName("Fiche de modèle")
    class Fiches {

        private ModeleAppareil fiche(String code, List<Parametre> parametres, boolean horsConnexion,
                                     int memorisees) {
            return new ModeleAppareil(code, "Fabricant", "Modèle", FamilleAppareil.BALANCE,
                    ModeleAppareil.StatutCommercial.COMMERCIALISE, "à confirmer", parametres,
                    "± 100 g", Duration.ofHours(24), ProtocoleTransport.BLE_GATT,
                    FormatMessage.GATT_BINAIRE, "BLE", horsConnexion, memorisees,
                    Duration.ofDays(365), "bouton", "piles", "aucune", "aucun", "lingette",
                    Duration.ofDays(1825), "par passerelle", "chiffré", "passerelle fournie");
        }

        @Test
        @DisplayName("normalise son code et répond sur les paramètres qu'elle recueille")
        void ficheNominale() {
            ModeleAppareil modele = fiche("ble-essai", List.of(Parametre.POIDS), true, 30);

            assertThat(modele.code()).isEqualTo("BLE-ESSAI");
            assertThat(modele.recueille(Parametre.POIDS)).isTrue();
            assertThat(modele.recueille(Parametre.GLYCEMIE)).isFalse();
        }

        @Test
        @DisplayName("refuse une fiche sans code, sans fabricant, sans modèle ou sans famille")
        void champsObligatoires() {
            assertThatThrownBy(() -> fiche(" ", List.of(Parametre.POIDS), false, 0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("code");

            assertThatThrownBy(() -> new ModeleAppareil("X", " ", "M", FamilleAppareil.BALANCE,
                    ModeleAppareil.StatutCommercial.COMMERCIALISE, "—", List.of(Parametre.POIDS),
                    "—", Duration.ofHours(1), ProtocoleTransport.BLE_GATT,
                    FormatMessage.GATT_BINAIRE, "—", false, 0, Duration.ofDays(1), "—", "—", "—",
                    "—", "—", Duration.ofDays(1), "—", "—", "—"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("section 9");

            assertThatThrownBy(() -> new ModeleAppareil("X", "F", "M", null,
                    ModeleAppareil.StatutCommercial.COMMERCIALISE, "—", List.of(Parametre.POIDS),
                    "—", Duration.ofHours(1), ProtocoleTransport.BLE_GATT,
                    FormatMessage.GATT_BINAIRE, "—", false, 0, Duration.ofDays(1), "—", "—", "—",
                    "—", "—", Duration.ofDays(1), "—", "—", "—"))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("famille");
        }

        @Test
        @DisplayName("refuse un appareil qui ne recueillerait aucun paramètre")
        void aucunParametre() {
            assertThatThrownBy(() -> fiche("X", List.of(), false, 0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("rien à transmettre");
            assertThatThrownBy(() -> fiche("X", null, false, 0))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("dit si l'appareil convient à un usager sans téléphone ni Internet")
        void sansTelephone() {
            assertThat(fiche("X", List.of(Parametre.POIDS), false, 0).convientSansTelephone())
                    .as("le Bluetooth exige une passerelle ou un téléphone au domicile")
                    .isFalse();

            assertThat(CatalogueDesModeles.parCode("CELL-PILULIER-JSON").orElseThrow()
                    .convientSansTelephone())
                    .as("le cellulaire intégré n'exige rien du domicile")
                    .isTrue();
        }

        @Test
        @DisplayName("chaque protocole et chaque format porte un libellé lisible")
        void libelles() {
            for (ProtocoleTransport protocole : ProtocoleTransport.values()) {
                assertThat(protocole.libelle()).isNotBlank();
            }
            for (FormatMessage format : FormatMessage.values()) {
                assertThat(format.libelle()).isNotBlank();
            }
            for (ModeleAppareil.StatutCommercial statut
                    : ModeleAppareil.StatutCommercial.values()) {
                assertThat(statut.libelle()).isNotBlank();
            }
        }

        @Test
        @DisplayName("distingue les protocoles exigeant une passerelle de ceux qui s'en passent")
        void passerelleRequise() {
            assertThat(ProtocoleTransport.BLE_GATT.exigeUnePasserelle()).isTrue();
            assertThat(ProtocoleTransport.LORAWAN.exigeUnePasserelle()).isTrue();
            assertThat(ProtocoleTransport.MQTT_CELLULAIRE.exigeUnePasserelle()).isFalse();
            assertThat(ProtocoleTransport.RELAIS_HUMAIN.exigeUnePasserelle()).isFalse();
        }
    }

    @Nested
    @DisplayName("Lecture décodée")
    class Lectures {

        @Test
        @DisplayName("refuse une lecture sans paramètre ou sans valeur")
        void champsObligatoires() {
            assertThatThrownBy(() -> new LectureDecodee(null, java.math.BigDecimal.ONE, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("paramètre");
            assertThatThrownBy(() -> new LectureDecodee(Parametre.POIDS, null, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("valeur");
        }

        @Test
        @DisplayName("distingue une lecture horodatée par l'appareil d'une lecture qui ne l'est pas")
        void horodatageFacultatif() {
            assertThat(LectureDecodee.sansHorodatage(Parametre.POIDS, java.math.BigDecimal.TEN)
                    .horodatageDeLAppareil()).isEmpty();
            assertThat(new LectureDecodee(Parametre.POIDS, java.math.BigDecimal.TEN, APPAIRE_A)
                    .horodatageDeLAppareil()).contains(APPAIRE_A);
        }
    }

    @Nested
    @DisplayName("Horodatage de simulation")
    class Horodatages {

        @Test
        @DisplayName("exige un instant de réception, afin que les trames restent reproductibles")
        void receptionObligatoire() {
            assertThatThrownBy(() -> new SimulateurDAppareil.Horodatage(APPAIRE_A, null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("n'appelle pas l'horloge");
        }

        @Test
        @DisplayName("offre un raccourci pour le domicile connecté, où prise et réception coïncident")
        void instantane() {
            SimulateurDAppareil.Horodatage horodatage =
                    SimulateurDAppareil.Horodatage.instantane(APPAIRE_A);

            assertThat(horodatage.priseA()).isEqualTo(APPAIRE_A);
            assertThat(horodatage.recueA()).isEqualTo(APPAIRE_A);
        }
    }

    @org.junit.jupiter.api.Nested
    @DisplayName("Mise en service")
    class MiseEnService {

        @Test
        @DisplayName("chaque modèle porte une marche à suivre ordonnée et complète")
        void procedureCompletePourChaqueModele() {
            for (ModeleAppareil modele : CatalogueDesModeles.tous()) {
                var etapes = modele.miseEnService();

                assertThat(etapes).as("modèle %s", modele.code()).isNotEmpty();
                assertThat(etapes).allSatisfy(etape -> {
                    assertThat(etape.intitule()).isNotBlank();
                    assertThat(etape.detail()).isNotBlank();
                });

                // Numérotées sans trou : une marche à suivre où l'on passe de 2 à 4 laisse croire
                // qu'une étape a été oubliée à l'écran.
                assertThat(etapes).extracting(ModeleAppareil.EtapeDeMiseEnService::rang)
                        .as("numérotation de %s", modele.code())
                        .containsExactlyElementsOf(
                                java.util.stream.IntStream.rangeClosed(1, etapes.size())
                                        .boxed().toList());

                // La vérification au domicile est la dernière chose qu'on oublie, et la plus
                // coûteuse : elle figure dans chaque procédure.
                assertThat(etapes).anySatisfy(etape ->
                        assertThat(etape.intitule()).containsIgnoringCase("vérifier"));

                // Et la clôture de l'appairage : sans elle, les mesures suivantes iraient au
                // dossier de la personne précédente.
                assertThat(etapes).anySatisfy(etape ->
                        assertThat(etape.intitule()).containsIgnoringCase("clôturer"));
            }
        }

        @Test
        @DisplayName("l'étape de passerelle n'apparaît que si le modèle en exige une")
        void passerelleSeulementSiNecessaire() {
            for (ModeleAppareil modele : CatalogueDesModeles.tous()) {
                boolean mentionnee = modele.miseEnService().stream()
                        .anyMatch(etape -> etape.intitule().toLowerCase().contains("passerelle"));

                // Déduite, non recopiée : un modèle qui cesse d'exiger une passerelle perd
                // l'étape le jour même, plutôt que de garder une instruction devenue fausse.
                assertThat(mentionnee)
                        .as("passerelle mentionnée pour %s", modele.code())
                        .isEqualTo(!modele.convientSansTelephone());
            }
        }

        @Test
        @DisplayName("le contrat de données nomme le transport et la lecture de la charge")
        void contratDeDonnees() {
            for (ModeleAppareil modele : CatalogueDesModeles.tous()) {
                assertThat(modele.contratDeDonnees())
                        .as("contrat de %s", modele.code())
                        .contains(modele.protocole().libelle())
                        .contains(modele.format().libelle());
            }
        }
    }
}
