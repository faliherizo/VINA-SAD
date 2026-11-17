package ca.vinaitsolution.telesoin.domain.objetconnecte;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Ce que les objets du raccordement refusent d'être.
 *
 * <p>Une trame sans numéro de série ne trouve pas son usager ; un appairage sans auteur ne
 * s'explique pas ; un modèle sans format ne se décode pas. Chacun de ces refus empêche une donnée
 * d'entrer au dossier de la mauvaise personne — ou d'y entrer sans qu'on sache d'où elle vient.
 */
@DisplayName("Invariantes des objets connectés")
class InvariantesDesObjetsConnectesTest {

    private static final Instant T0 = Instant.parse("2026-08-18T12:00:00Z");
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");

    private static ModeleAppareil oxymetre() {
        return CatalogueDesModeles.parCode("BLE-OXYMETRE-GENERIQUE").orElseThrow();
    }

    @Nested
    @DisplayName("Trame reçue")
    class Trame {

        @Test
        @DisplayName("elle porte toujours un numéro de série : c'est par lui qu'on trouve l'usager")
        void exigeUnNumeroDeSerie() {
            assertThatThrownBy(() -> new TrameRecue(null, "BLE-OXYMETRE-GENERIQUE",
                    new byte[] {1, 2}, Map.of(), T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("numéro de série");
            assertThatThrownBy(() -> new TrameRecue("  ", "BLE-OXYMETRE-GENERIQUE",
                    new byte[] {1, 2}, Map.of(), T0))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("elle porte toujours son modèle : sans lui, aucun décodeur n'est choisi")
        void exigeUnModele() {
            assertThatThrownBy(() -> new TrameRecue("SN-1", null, new byte[] {1, 2}, Map.of(), T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("modèle");
            assertThatThrownBy(() -> new TrameRecue("SN-1", " ", new byte[] {1, 2}, Map.of(), T0))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("elle exige un horodatage de réception et un contenu")
        void exigeHorodatageEtContenu() {
            assertThatThrownBy(() -> new TrameRecue("SN-1", "M", new byte[] {1}, Map.of(), null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("réception");
            assertThatThrownBy(() -> new TrameRecue("SN-1", "M", new byte[0], Map.of(), T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("vide");
            assertThatThrownBy(() -> new TrameRecue("SN-1", "M", null, null, T0))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("le code de modèle est normalisé, la charge recopiée")
        void normalisationEtRecopie() {
            /*
             * Un fabricant note son code en minuscules, un autre en majuscules : sans
             * normalisation, la même trame trouverait ou non son décodeur selon l'humeur du
             * micrologiciel.
             */
            byte[] charge = {1, 2, 3};
            TrameRecue trame = new TrameRecue("SN-1", " ble-oxymetre-generique ", charge,
                    Map.of("a", "1"), T0);

            charge[0] = 99;

            assertThat(trame.codeModele()).isEqualTo("BLE-OXYMETRE-GENERIQUE");
            assertThat(trame.charge()[0]).isEqualTo((byte) 1);
            assertThat(trame.champ("a")).contains("1");
            assertThat(trame.champ("absent")).isEmpty();
        }

        @Test
        @DisplayName("deux trames de même contenu sont la même trame")
        void egalite() {
            // La déduplication d'une retransmission en dépend : un appareil hors ligne renvoie ses
            // mesures mémorisées, et la même mesure ne doit pas entrer deux fois au dossier.
            TrameRecue une = new TrameRecue("SN-1", "M", new byte[] {1, 2}, Map.of("a", "1"), T0);
            TrameRecue identique =
                    new TrameRecue("SN-1", "M", new byte[] {1, 2}, Map.of("a", "1"), T0);
            TrameRecue autreCharge =
                    new TrameRecue("SN-1", "M", new byte[] {1, 3}, Map.of("a", "1"), T0);
            TrameRecue autreChamps =
                    new TrameRecue("SN-1", "M", new byte[] {1, 2}, Map.of("a", "2"), T0);
            TrameRecue autreInstant = new TrameRecue("SN-1", "M", new byte[] {1, 2},
                    Map.of("a", "1"), T0.plusSeconds(1));
            TrameRecue autreSerie =
                    new TrameRecue("SN-2", "M", new byte[] {1, 2}, Map.of("a", "1"), T0);
            TrameRecue autreModele =
                    new TrameRecue("SN-1", "N", new byte[] {1, 2}, Map.of("a", "1"), T0);

            assertThat(une).isEqualTo(une).isEqualTo(identique).hasSameHashCodeAs(identique);
            assertThat(une).isNotEqualTo(autreCharge).isNotEqualTo(autreChamps)
                    .isNotEqualTo(autreInstant).isNotEqualTo(autreSerie).isNotEqualTo(autreModele);
            assertThat(une).isNotEqualTo(null).isNotEqualTo("SN-1");
            assertThat(une.toString()).contains("SN-1");
        }
    }

    @Nested
    @DisplayName("Appairage d'un appareil")
    class Appairage {

        @Test
        @DisplayName("il exige un numéro de série, un modèle, un usager, un établissement, un auteur")
        void exigeSesElements() {
            ModeleAppareil modele = oxymetre();

            assertThatThrownBy(() -> AppairageAppareil.appairer(null, modele, USAGER, CIUSSS,
                    "inf.tremblay", T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("numéro de série");
            assertThatThrownBy(() -> AppairageAppareil.appairer("  ", modele, USAGER, CIUSSS,
                    "inf.tremblay", T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> AppairageAppareil.appairer("SN-1", null, USAGER, CIUSSS,
                    "inf.tremblay", T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("modèle");
            assertThatThrownBy(() -> AppairageAppareil.appairer("SN-1", modele, null, CIUSSS,
                    "inf.tremblay", T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("usager");
            assertThatThrownBy(() -> AppairageAppareil.appairer("SN-1", modele, USAGER, null,
                    "inf.tremblay", T0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> AppairageAppareil.appairer("SN-1", modele, USAGER, CIUSSS,
                    null, T0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("imputable");
            assertThatThrownBy(() -> AppairageAppareil.appairer("SN-1", modele, USAGER, CIUSSS,
                    " ", T0))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("le numéro de série est normalisé en majuscules")
        void numeroNormalise() {
            AppairageAppareil appairage = AppairageAppareil.appairer("  ox-1  ", oxymetre(),
                    USAGER, CIUSSS, "inf.tremblay", T0);

            assertThat(appairage.numeroDeSerie()).isEqualTo("OX-1");
            assertThat(appairage.codeModele()).isEqualTo("BLE-OXYMETRE-GENERIQUE");
        }
    }

    @Nested
    @DisplayName("Modèle d'appareil")
    class Modele {

        private ModeleAppareil avec(String code, String fabricant, String modele,
                FamilleAppareil famille, ProtocoleTransport protocole, FormatMessage format,
                List<Parametre> parametres) {
            return new ModeleAppareil(code, fabricant, modele, famille,
                    ModeleAppareil.StatutCommercial.COMMERCIALISE, "À confirmer", parametres,
                    "Précision", Duration.ofHours(1), protocole, format, "LTE-M",
                    false, 0, Duration.ofDays(30), "Appairage", "", "", "Entretien",
                    "Désinfection", Duration.ofDays(1095), "Mise à jour", "TLS", "Convient");
        }

        @Test
        @DisplayName("il exige un code, un fabricant et un modèle non vides")
        void exigeSonIdentite() {
            List<Parametre> spo2 = List.of(Parametre.SATURATION_OXYGENE);

            assertThatThrownBy(() -> avec(null, "F", "M", FamilleAppareil.OXYMETRE,
                    ProtocoleTransport.BLE_GATT, FormatMessage.GATT_BINAIRE, spo2))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("code");
            assertThatThrownBy(() -> avec(" ", "F", "M", FamilleAppareil.OXYMETRE,
                    ProtocoleTransport.BLE_GATT, FormatMessage.GATT_BINAIRE, spo2))
                    .isInstanceOf(RegleMetierViolee.class);

            for (String[] identite : new String[][] {{null, "M"}, {" ", "M"}, {"F", null}, {"F", " "}}) {
                assertThatThrownBy(() -> avec("C", identite[0], identite[1],
                        FamilleAppareil.OXYMETRE, ProtocoleTransport.BLE_GATT,
                        FormatMessage.GATT_BINAIRE, spo2))
                        .as("fabricant=%s modèle=%s", identite[0], identite[1])
                        .isInstanceOf(RegleMetierViolee.class)
                        .hasMessageContaining("fabricant");
            }
        }

        @Test
        @DisplayName("il déclare toujours sa famille, son protocole et son format")
        void exigeSonRaccordement() {
            List<Parametre> spo2 = List.of(Parametre.SATURATION_OXYGENE);

            assertThatThrownBy(() -> avec("C", "F", "M", null, ProtocoleTransport.BLE_GATT,
                    FormatMessage.GATT_BINAIRE, spo2))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("famille");
            assertThatThrownBy(() -> avec("C", "F", "M", FamilleAppareil.OXYMETRE, null,
                    FormatMessage.GATT_BINAIRE, spo2))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> avec("C", "F", "M", FamilleAppareil.OXYMETRE,
                    ProtocoleTransport.BLE_GATT, null, spo2))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un appareil sans paramètre recueilli n'a rien à transmettre")
        void exigeUnParametre() {
            assertThatThrownBy(() -> avec("C", "F", "M", FamilleAppareil.OXYMETRE,
                    ProtocoleTransport.BLE_GATT, FormatMessage.GATT_BINAIRE, List.of()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("rien à transmettre");
            assertThatThrownBy(() -> avec("C", "F", "M", FamilleAppareil.OXYMETRE,
                    ProtocoleTransport.BLE_GATT, FormatMessage.GATT_BINAIRE, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("la mise en service omet les étapes sans objet et garde une numérotation continue")
        void miseEnServiceSansConsommableNiInstallation() {
            /*
             * Une étape « Préparer l'appareil : » sans contenu, ou une étape d'installation pour un
             * appareil qui n'en demande aucune, envoie l'intervenante chercher un geste qui
             * n'existe pas. Les rangs doivent rester consécutifs, sinon la fiche imprimée saute un
             * numéro et laisse croire à une étape manquée.
             */
            ModeleAppareil sansExtra = avec("C", "F", "M", FamilleAppareil.OXYMETRE,
                    ProtocoleTransport.BLE_GATT, FormatMessage.GATT_BINAIRE,
                    List.of(Parametre.SATURATION_OXYGENE));

            List<ModeleAppareil.EtapeDeMiseEnService> etapes = sansExtra.miseEnService();

            assertThat(etapes).extracting(ModeleAppareil.EtapeDeMiseEnService::intitule)
                    .doesNotContain("Préparer l'appareil", "Installer chez la personne");
            assertThat(etapes).extracting(ModeleAppareil.EtapeDeMiseEnService::rang)
                    .containsExactlyElementsOf(
                            java.util.stream.IntStream.rangeClosed(1, etapes.size()).boxed().toList());
        }

        @Test
        @DisplayName("« Aucune » installation vaut absence d'installation")
        void installationAucune() {
            // Le catalogue écrit « Aucune » là où il n'y a rien à poser ; l'afficher comme une
            // étape ferait chercher un geste inexistant.
            ModeleAppareil avecAucune = new ModeleAppareil("C", "F", "M",
                    FamilleAppareil.OXYMETRE, ModeleAppareil.StatutCommercial.COMMERCIALISE,
                    "À confirmer", List.of(Parametre.SATURATION_OXYGENE), "Précision",
                    Duration.ofHours(1), ProtocoleTransport.BLE_GATT, FormatMessage.GATT_BINAIRE,
                    "LTE-M", false, 0, Duration.ofDays(30), "Appairage", "Piles AAA", " aucune ",
                    "Entretien", "Désinfection", Duration.ofDays(1095), "MàJ", "TLS", "Convient");

            assertThat(avecAucune.miseEnService())
                    .extracting(ModeleAppareil.EtapeDeMiseEnService::intitule)
                    .contains("Préparer l'appareil")
                    .doesNotContain("Installer chez la personne");
        }

        @Test
        @DisplayName("le contrat de données nomme le transport et la lecture")
        void contratDeDonnees() {
            assertThat(oxymetre().contratDeDonnees())
                    .contains(ProtocoleTransport.BLE_GATT.libelle())
                    .contains(FormatMessage.GATT_BINAIRE.libelle());
        }
    }

    @Nested
    @DisplayName("Simulateur d'appareil")
    class Simulateur {

        @Test
        @DisplayName("il exige un modèle et des instants")
        void exigeModeleEtHorodatage() {
            assertThatThrownBy(() -> SimulateurDAppareil.simuler(null, "SN-1",
                    new BigDecimal("97"), new SimulateurDAppareil.Horodatage(T0, T0)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("modèle");
            assertThatThrownBy(() -> SimulateurDAppareil.simuler(oxymetre(), "SN-1",
                    new BigDecimal("97"), null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("instants");
        }

        @Test
        @DisplayName("une valeur hors de portée d'un SFLOAT est refusée plutôt que tronquée")
        void valeurHorsPortee() {
            /*
             * Tronquer silencieusement produirait précisément la classe d'erreur que ce banc
             * d'essai existe pour détecter : une valeur plausible obtenue par débordement.
             */
            assertThatThrownBy(() -> SimulateurDAppareil.flot16(new BigDecimal("3000"), 0))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("hors de portée");
            assertThatThrownBy(() -> SimulateurDAppareil.flot16(new BigDecimal("-3000"), 0))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(SimulateurDAppareil.flot16(new BigDecimal("2047"), 0)).hasSize(2);
            assertThat(SimulateurDAppareil.flot16(new BigDecimal("-2048"), 0)).hasSize(2);
        }

        @Test
        @DisplayName("sans instant de prise, la trame simulée n'en invente pas")
        void sansInstantDePrise() {
            ModeleAppareil pilulier =
                    CatalogueDesModeles.parCode("CELL-PILULIER-JSON").orElseThrow();

            TrameRecue trame = SimulateurDAppareil.simuler(pilulier, "SN-1", BigDecimal.ONE,
                    new SimulateurDAppareil.Horodatage(null, T0));

            assertThat(trame.champ("timestamp")).isEmpty();
            assertThat(trame.champ("event_type")).contains("compartment_opened");
        }

        @Test
        @DisplayName("un modèle en JSON normalisé qui détecte les chutes émet un événement")
        void jsonNormaliseSansInstantDePrise() {
            ModeleAppareil detecteur =
                    CatalogueDesModeles.parCode("CELL-CHUTE-WEBHOOK").orElseThrow();

            TrameRecue avec = SimulateurDAppareil.simuler(detecteur, "SN-1", BigDecimal.ONE,
                    new SimulateurDAppareil.Horodatage(T0, T0));
            TrameRecue sans = SimulateurDAppareil.simuler(detecteur, "SN-1", BigDecimal.ONE,
                    new SimulateurDAppareil.Horodatage(null, T0));

            assertThat(avec.champ("evenement")).contains("CHUTE_DETECTEE");
            assertThat(avec.champ("priseA")).contains(T0.toString());
            assertThat(sans.champ("priseA")).isEmpty();
        }
    }
}
