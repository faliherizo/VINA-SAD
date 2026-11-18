package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Profil médicamenteux et consultations — invariants du domaine.
 *
 * <p>Trois refus valent d'être soulignés, parce qu'ils correspondent à des erreurs qui se saisissent
 * sans effort : une <strong>température sans voie de mesure</strong> (38,2 axillaire et rectal ne
 * décrivent pas le même état), un <strong>prescripteur sur une ligne déclarée par l'usager</strong>
 * (qui lui donnerait l'apparence d'une ordonnance) et un <strong>traitement arrêté sans motif</strong>
 * (« pourquoi a-t-elle cessé son diurétique ? » est la question qui suit toute décompensation).
 */
@DisplayName("Médication et consultations")
class MedicationEtConsultationTest {

    /** Valeurs des référentiels de l'établissement (ex-énumérations), désignées par leur identifiant. */
    private static final IdentifiantValeur APPEL_DE_SUIVI = new IdentifiantValeur(new java.util.UUID(0xC, 1));
    private static final IdentifiantValeur AXILLAIRE = new IdentifiantValeur(new java.util.UUID(0xC, 2));
    private static final IdentifiantValeur BUCCALE = new IdentifiantValeur(new java.util.UUID(0xC, 3));
    private static final IdentifiantValeur RECTALE = new IdentifiantValeur(new java.util.UUID(0xC, 4));
    private static final IdentifiantValeur TELECONSULTATION = new IdentifiantValeur(new java.util.UUID(0xC, 5));
    private static final java.util.Map<IdentifiantValeur, String> LIBELLES_DES_VOIES = java.util.Map.of(
            AXILLAIRE, "Axillaire", BUCCALE, "Buccale", RECTALE, "Rectale");

    /** Voies du référentiel de l'établissement (ex-énumération), désignées par leur identifiant. */
    private static final IdentifiantValeur ORALE = new IdentifiantValeur(new java.util.UUID(0xB, 1));
    private static final IdentifiantValeur CUTANEE = new IdentifiantValeur(new java.util.UUID(0xB, 2));

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");
    private static final Instant IL_Y_A_UN_MOIS = MAINTENANT.minus(Duration.ofDays(30));

    private static LigneDeMedication.Prescription prescription(IdentifiantValeur source,
                                                                String prescripteur) {
        return new LigneDeMedication.Prescription(USAGER, CAPITALE, "02245678",
                "Metoprolol 50 mg", "1 comprimé deux fois par jour", ORALE,
                source, prescripteur, IL_Y_A_UN_MOIS);
    }

    private static LigneDeMedication ligne() {
        return ListesDEssai.consigner(
                prescription(ListesDEssai.PRESCRIPTION, "Dre Gagnon"), "inf.tremblay",
                MAINTENANT, null);
    }

    @Nested
    @DisplayName("Une ligne de médication")
    class Medication {

        @Test
        @DisplayName("cite le produit et conserve la dénomination saisie (M1)")
        void produitEtDenomination() {
            LigneDeMedication consignee = ligne();

            assertThat(consignee.codeProduit()).contains("02245678");
            assertThat(consignee.denominationSaisie()).isEqualTo("Metoprolol 50 mg");
            assertThat(consignee.posologie()).isEqualTo("1 comprimé deux fois par jour");
            assertThat(consignee.voie()).isEqualTo(ORALE);
            assertThat(consignee.source()).isEqualTo(ListesDEssai.PRESCRIPTION);
            assertThat(consignee.prescripteur()).contains("Dre Gagnon");
            assertThat(consignee.estActive()).isTrue();
            assertThat(consignee.estDerogee()).isFalse();
            assertThat(consignee.consigneePar()).isEqualTo("inf.tremblay");
            assertThat(consignee.consigneeA()).isEqualTo(MAINTENANT);
            assertThat(consignee.usager()).isEqualTo(USAGER);
            assertThat(consignee.etablissement()).isEqualTo(CAPITALE);
            assertThat(consignee.identifiant()).isNotNull();
            assertThat(consignee.debutA()).isEqualTo(IL_Y_A_UN_MOIS);
        }

        @Test
        @DisplayName("se saisit librement quand le produit n'est pas au répertoire (M1)")
        void saisieLibre() {
            LigneDeMedication magistrale = ListesDEssai.consigner(
                    new LigneDeMedication.Prescription(USAGER, CAPITALE, null,
                            "Préparation magistrale — crème 2 %", "application matin et soir",
                            CUTANEE, ListesDEssai.PRESCRIPTION,
                            "Dre Gagnon", IL_Y_A_UN_MOIS), "inf.tremblay", MAINTENANT, null);

            assertThat(magistrale.codeProduit()).isEmpty();
            assertThat(magistrale.cleDeDoublon()).startsWith("nom:");
        }

        @Test
        @DisplayName("exige le prescripteur d'une prescription et le refuse ailleurs (M2)")
        void prescripteurSelonLaSource() {
            assertThatThrownBy(() -> ListesDEssai.consigner(
                    prescription(ListesDEssai.PRESCRIPTION, null), "inf.tremblay",
                    MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("nomme son prescripteur");

            assertThatThrownBy(() -> ListesDEssai.consigner(
                    prescription(ListesDEssai.DECLARATION_USAGER, "Dre Gagnon"),
                    "inf.tremblay", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("apparence d'une ordonnance");

            assertThatCode(() -> ListesDEssai.consigner(
                    prescription(ListesDEssai.RELEVE_PHARMACIE, null), "inf.tremblay",
                    MAINTENANT, null)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("refuse une saisie incomplète, démesurée ou datée du futur")
        void saisiesRefusees() {
            assertThatThrownBy(() -> ListesDEssai.consigner(
                    new LigneDeMedication.Prescription(null, CAPITALE, null, "M", "P",
                            ORALE, ListesDEssai.RELEVE_PHARMACIE, null,
                            IL_Y_A_UN_MOIS), "inf.tremblay", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ListesDEssai.consigner(
                    new LigneDeMedication.Prescription(USAGER, CAPITALE, null, " ", "P",
                            ORALE, ListesDEssai.RELEVE_PHARMACIE, null,
                            IL_Y_A_UN_MOIS), "inf.tremblay", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ListesDEssai.consigner(
                    new LigneDeMedication.Prescription(USAGER, CAPITALE, null,
                            "m".repeat(LigneDeMedication.LONGUEUR_MAXIMALE_DE_LA_DENOMINATION + 1),
                            "P", ORALE, ListesDEssai.RELEVE_PHARMACIE,
                            null, IL_Y_A_UN_MOIS), "inf.tremblay", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ListesDEssai.consigner(
                    new LigneDeMedication.Prescription(USAGER, CAPITALE, null, "M", " ",
                            ORALE, ListesDEssai.RELEVE_PHARMACIE, null,
                            IL_Y_A_UN_MOIS), "inf.tremblay", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("sans dose");
            assertThatThrownBy(() -> ListesDEssai.consigner(
                    new LigneDeMedication.Prescription(USAGER, CAPITALE, null, "M",
                            "p".repeat(LigneDeMedication.LONGUEUR_MAXIMALE_DE_LA_POSOLOGIE + 1),
                            ORALE, ListesDEssai.RELEVE_PHARMACIE, null,
                            IL_Y_A_UN_MOIS), "inf.tremblay", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ListesDEssai.consigner(
                    new LigneDeMedication.Prescription(USAGER, CAPITALE, null, "M", "P", null,
                            ListesDEssai.RELEVE_PHARMACIE, null, IL_Y_A_UN_MOIS),
                    "inf.tremblay", MAINTENANT, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ListesDEssai.consigner(
                    new LigneDeMedication.Prescription(USAGER, CAPITALE, null, "M", "P",
                            ORALE, ListesDEssai.RELEVE_PHARMACIE, null,
                            null), "inf.tremblay", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ListesDEssai.consigner(
                    prescription(ListesDEssai.RELEVE_PHARMACIE, null), " ", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ListesDEssai.consigner(
                    prescription(ListesDEssai.RELEVE_PHARMACIE, null), "inf.tremblay", null,
                    null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ListesDEssai.consigner(null, "inf.tremblay", MAINTENANT,
                    null)).isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> ListesDEssai.consigner(
                    new LigneDeMedication.Prescription(USAGER, CAPITALE, null, "M", "P",
                            ORALE, ListesDEssai.RELEVE_PHARMACIE, null,
                            MAINTENANT.plusSeconds(1)), "inf.tremblay", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("futur");
        }

        @Test
        @DisplayName("s'arrête avec une date et un motif (M3, M4)")
        void arret() {
            LigneDeMedication consignee = ligne();
            Instant fin = MAINTENANT.minus(Duration.ofDays(2));

            consignee.arreter(fin, "Bradycardie", "dr.gagnon", MAINTENANT);

            assertThat(consignee.estActive()).isFalse();
            assertThat(consignee.finA()).contains(fin);
            assertThat(consignee.motifDArret()).contains("Bradycardie");
            assertThat(consignee.arreteePar()).contains("dr.gagnon");
        }

        @Test
        @DisplayName("refuse les arrêts impossibles, et ne se réactive jamais (M3, M4)")
        void arretsRefuses() {
            assertThatThrownBy(() -> ligne().arreter(null, "Motif", "dr.gagnon", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ligne().arreter(IL_Y_A_UN_MOIS.minusSeconds(1), "Motif",
                    "dr.gagnon", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("avant d'avoir commencé");
            assertThatThrownBy(() -> ligne().arreter(MAINTENANT.plusSeconds(1), "Motif", "dr.gagnon",
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ligne().arreter(MAINTENANT, " ", "dr.gagnon", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("dire pourquoi");
            assertThatThrownBy(() -> ligne().arreter(MAINTENANT, "Motif", " ", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);

            LigneDeMedication arretee = ligne();
            arretee.arreter(MAINTENANT, "Bradycardie", "dr.gagnon", MAINTENANT);
            assertThatThrownBy(() -> arretee.arreter(MAINTENANT, "Encore", "dr.gagnon", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("nouvelle ligne");
        }

        @Test
        @DisplayName("conserve la dérogation d'allergie, motivée, et la signale (M6)")
        void derogation() {
            LigneDeMedication derogee = ListesDEssai.consigner(
                    prescription(ListesDEssai.PRESCRIPTION, "Dre Gagnon"), "inf.tremblay",
                    MAINTENANT, "Désensibilisation supervisée en allergologie");

            assertThat(derogee.estDerogee()).isTrue();
            assertThat(derogee.derogationAllergie())
                    .contains("Désensibilisation supervisée en allergologie");
        }

        @Test
        @DisplayName("se dédoublonne sur le code, à défaut sur la dénomination normalisée (M5)")
        void cleDeDoublon() {
            assertThat(ligne().cleDeDoublon()).isEqualTo("code:02245678");

            LigneDeMedication sansCode = ListesDEssai.consigner(
                    new LigneDeMedication.Prescription(USAGER, CAPITALE, null, "Métoprolol 50 MG",
                            "P", ORALE, ListesDEssai.RELEVE_PHARMACIE,
                            null, IL_Y_A_UN_MOIS), "inf.tremblay", MAINTENANT, null);
            assertThat(sansCode.cleDeDoublon()).isEqualTo("nom:metoprolol 50 mg");
        }

        @Test
        @DisplayName("se reconstitue dans l'état arrêté où elle était")
        void reconstitution() {
            UUID identifiant = UUID.randomUUID();
            LigneDeMedication reconstituee = LigneDeMedication.reconstituer(identifiant,
                    prescription(ListesDEssai.PRESCRIPTION, "Dre Gagnon"),
                    new LigneDeMedication.Consignation("inf.tremblay", MAINTENANT, null),
                    new LigneDeMedication.EtatPersiste(MAINTENANT, "Bradycardie", "dr.gagnon"));

            assertThat(reconstituee.identifiant()).isEqualTo(identifiant);
            assertThat(reconstituee.estActive()).isFalse();
            assertThat(reconstituee.motifDArret()).contains("Bradycardie");
            assertThat(reconstituee.arreteePar()).contains("dr.gagnon");
        }

        @Test
        @DisplayName("décide du prescripteur par l'attribut de la source, même d'une source créée par l'établissement (FONC-T03)")
        void prescripteurSelonLAttribut() {
            var sansPrescripteur = ListesDEssai.nouvelle("AIDANT", "Déclaré par l'aidant",
                    java.util.Map.of(LigneDeMedication.EXIGE_UN_PRESCRIPTEUR, "false"));
            var avecPrescripteur = ListesDEssai.nouvelle("ORDONNANCE_HOSPITALIERE", "Ordonnance de départ",
                    java.util.Map.of(LigneDeMedication.EXIGE_UN_PRESCRIPTEUR, "true"));

            assertThatCode(() -> LigneDeMedication.consigner(prescription(sansPrescripteur.id(), null),
                    sansPrescripteur, new LigneDeMedication.Consignation("inf.tremblay", MAINTENANT, null)))
                    .doesNotThrowAnyException();
            assertThatThrownBy(() -> LigneDeMedication.consigner(prescription(sansPrescripteur.id(), "Dre Gagnon"),
                    sansPrescripteur, new LigneDeMedication.Consignation("inf.tremblay", MAINTENANT, null)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("« déclaré par l'aidant »");
            assertThatThrownBy(() -> LigneDeMedication.consigner(prescription(avecPrescripteur.id(), " "),
                    avecPrescripteur, new LigneDeMedication.Consignation("inf.tremblay", MAINTENANT, null)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("nomme son prescripteur");
            assertThat(LigneDeMedication.consigner(prescription(avecPrescripteur.id(), "Dr Roy"),
                    avecPrescripteur, new LigneDeMedication.Consignation("inf.tremblay", MAINTENANT, null))
                    .prescripteur()).contains("Dr Roy");
        }

        @Test
        @DisplayName("refuse de décider sur une source qui n'est pas celle que la prescription référence")
        void sourceLueDiscordante() {
            assertThatThrownBy(() -> LigneDeMedication.consigner(prescription(ListesDEssai.PRESCRIPTION, "Dre Gagnon"),
                    ListesDEssai.lue(ListesDEssai.DECLARATION_USAGER),
                    new LigneDeMedication.Consignation("inf.tremblay", MAINTENANT, null)))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> LigneDeMedication.consigner(prescription(ListesDEssai.PRESCRIPTION, "Dre Gagnon"),
                    null, new LigneDeMedication.Consignation("inf.tremblay", MAINTENANT, null)))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> LigneDeMedication.consigner(prescription(ListesDEssai.PRESCRIPTION, "Dre Gagnon"),
                    ListesDEssai.lue(ListesDEssai.PRESCRIPTION), null))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("se relit sans être rejugée : une ligne consignée avant un changement d'attribut reste lisible")
        void relueSansEtreRejugee() {
            LigneDeMedication relue = LigneDeMedication.reconstituer(UUID.randomUUID(),
                    prescription(ListesDEssai.DECLARATION_USAGER, "Dre Gagnon"),
                    new LigneDeMedication.Consignation("inf.tremblay", MAINTENANT, null),
                    new LigneDeMedication.EtatPersiste(null, null, null));

            assertThat(relue.prescripteur()).contains("Dre Gagnon");
            assertThat(relue.source()).isEqualTo(ListesDEssai.DECLARATION_USAGER);
        }
    }

    @Nested
    @DisplayName("Le répertoire des produits")
    class Repertoire {

        @Test
        @DisplayName("présente dénomination, teneur et forme réunies")
        void libelleComplet() {
            ProduitDuRepertoire produit = new ProduitDuRepertoire("02245678", "Metoprolol",
                    "Métoprolol tartrate", "comprimé", "50 mg", true);

            assertThat(produit.libelleComplet()).isEqualTo("Metoprolol 50 mg, comprimé");
            assertThat(produit.nomGeneriqueEventuel()).contains("Métoprolol tartrate");

            ProduitDuRepertoire sansDetail =
                    new ProduitDuRepertoire(" 999 ", "  Produit  ", "  ", null, null, false);
            assertThat(sansDetail.code()).isEqualTo("999");
            assertThat(sansDetail.libelleComplet()).isEqualTo("Produit");
            assertThat(sansDetail.nomGeneriqueEventuel()).isEmpty();
            assertThat(sansDetail.actif()).isFalse();
        }

        @Test
        @DisplayName("exige un code et une dénomination")
        void champsObligatoires() {
            assertThatThrownBy(() -> new ProduitDuRepertoire(" ", "Produit", null, null, null, true))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ProduitDuRepertoire("999", " ", null, null, null, true))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Les signes vitaux")
    class Signes {

        @Test
        @DisplayName("exigent la voie de mesure dès qu'une température est relevée (C2)")
        void voieDeTemperature() {
            assertThatThrownBy(() -> new SignesVitaux(new BigDecimal("38.2"), null, null, null,
                    null, null, null, null, null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("voie de mesure");

            assertThatThrownBy(() -> new SignesVitaux(null, AXILLAIRE, null, null,
                    null, null, null, null, null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("ne relève rien");

            assertThatCode(() -> new SignesVitaux(new BigDecimal("38.2"),
                    AXILLAIRE, null, null, null, null, null, null, null))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("refusent les valeurs hors de toute plausibilité, non les valeurs anormales")
        void bornesDePlausibilite() {
            assertThatCode(() -> new SignesVitaux(new BigDecimal("41.5"), RECTALE,
                    200, 120, 190, 40, 78, new BigDecimal("28"), new BigDecimal("38")))
                    .doesNotThrowAnyException();

            assertThatThrownBy(() -> new SignesVitaux(new BigDecimal("3.7"),
                    BUCCALE, null, null, null, null, null, null, null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("plausible");
            assertThatThrownBy(() -> new SignesVitaux(null, null, 400, null, null, null, null, null,
                    null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SignesVitaux(null, null, null, 10, null, null, null, null,
                    null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SignesVitaux(null, null, null, null, 4000, null, null, null,
                    null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SignesVitaux(null, null, null, null, null, 200, null, null,
                    null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SignesVitaux(null, null, null, null, null, null, 120, null,
                    null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SignesVitaux(null, null, null, null, null, null, null,
                    new BigDecimal("100"), null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SignesVitaux(null, null, null, null, null, null, null, null,
                    new BigDecimal("900"))).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refusent une diastolique qui atteint la systolique — valeurs inversées")
        void tensionsCoherentes() {
            assertThatThrownBy(() -> new SignesVitaux(null, null, 80, 120, null, null, null, null,
                    null))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("inversées");
        }

        @Test
        @DisplayName("se rendent lisibles, unités comprises")
        void rendu() {
            SignesVitaux aucun = SignesVitaux.aucun();
            assertThat(aucun.estVide()).isTrue();
            assertThat(aucun.lignesLisibles(LIBELLES_DES_VOIES::get)).isEmpty();
            assertThat(aucun.voieEventuelle()).isEmpty();

            SignesVitaux complets = new SignesVitaux(new BigDecimal("38.2"),
                    AXILLAIRE, 138, 82, 96, 22, 88, new BigDecimal("7.4"),
                    new BigDecimal("74.0"));

            assertThat(complets.estVide()).isFalse();
            assertThat(complets.voieEventuelle()).contains(AXILLAIRE);
            assertThat(complets.lignesLisibles(LIBELLES_DES_VOIES::get))
                    .anyMatch(ligne -> ligne.contains("38.2 °C") && ligne.contains("axillaire"))
                    .anyMatch(ligne -> ligne.contains("138/82 mm Hg"))
                    .anyMatch(ligne -> ligne.contains("96/min"))
                    .anyMatch(ligne -> ligne.contains("88 %"))
                    .anyMatch(ligne -> ligne.contains("7.4 mmol/L"))
                    .anyMatch(ligne -> ligne.contains("74.0 kg"));

            SignesVitaux tensionPartielle =
                    new SignesVitaux(null, null, 138, null, null, null, null, null, null);
            assertThat(tensionPartielle.lignesLisibles(LIBELLES_DES_VOIES::get)).anyMatch(ligne -> ligne.contains("138/—"));
        }
    }

    private static Consultation.Ouverture ouverture(Instant realiseeA, SignesVitaux signes,
                                                     Consultation.ReferentielApplique referentiel) {
        return new Consultation.Ouverture(USAGER, CAPITALE, TELECONSULTATION,
                "Essoufflement depuis trois jours", realiseeA, "inf.tremblay", signes, referentiel,
                null);
    }

    private static Consultation consultation() {
        return Consultation.consigner(ouverture(MAINTENANT.minus(Duration.ofHours(3)),
                new SignesVitaux(new BigDecimal("38.2"), AXILLAIRE, 138, 82, 96,
                        22, 88, null, null),
                new Consultation.ReferentielApplique("MPOC-EXACERB", "Exacerbation de MPOC", 4)),
                MAINTENANT);
    }

    @Nested
    @DisplayName("Une consultation")
    class Consultations {

        @Test
        @DisplayName("porte type, motif, date et auteur (C1)")
        void consignationComplete() {
            Consultation consignee = consultation();

            assertThat(consignee.type()).isEqualTo(TELECONSULTATION);
            assertThat(consignee.motif()).isEqualTo("Essoufflement depuis trois jours");
            assertThat(consignee.auteur()).isEqualTo("inf.tremblay");
            assertThat(consignee.statut()).isEqualTo(StatutConsultation.EN_COURS);
            assertThat(consignee.estClose()).isFalse();
            assertThat(consignee.faitFoi()).isFalse();
            assertThat(consignee.consigneeA()).isEqualTo(MAINTENANT);
            assertThat(consignee.usager()).isEqualTo(USAGER);
            assertThat(consignee.etablissement()).isEqualTo(CAPITALE);
            assertThat(consignee.identifiant()).isNotNull();
            assertThat(consignee.constat()).isEmpty();
            assertThat(consignee.niveauDUrgence()).isEmpty();
            assertThat(consignee.suite()).isEmpty();
            assertThat(consignee.closeA()).isEmpty();
            assertThat(consignee.contexteFige()).isEmpty();
            assertThat(consignee.consultationRectifiee()).isEmpty();
            assertThat(consignee.rectifieePar()).isEmpty();
        }

        @Test
        @DisplayName("cite le référentiel appliqué avec sa version (C3)")
        void referentielVersionne() {
            assertThat(consultation().referentiel())
                    .contains(new Consultation.ReferentielApplique("MPOC-EXACERB",
                            "Exacerbation de MPOC", 4));

            assertThatThrownBy(() -> new Consultation.ReferentielApplique("MPOC", "Titre", 0))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("version");
            assertThatThrownBy(() -> new Consultation.ReferentielApplique(" ", "Titre", 1))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(new Consultation.ReferentielApplique("MPOC", null, 2).titre())
                    .isEqualTo("MPOC");
        }

        @Test
        @DisplayName("refuse une date future, ou trop ancienne pour être une saisie différée (C7)")
        void datesBornees() {
            assertThatThrownBy(() -> Consultation.consigner(
                    ouverture(MAINTENANT.plusSeconds(1), null, null), MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("futur");

            assertThatThrownBy(() -> Consultation.consigner(
                    ouverture(MAINTENANT.minus(Consultation.ANTERIORITE_MAXIMALE)
                            .minusSeconds(1), null, null), MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("vérifiez l'année");

            assertThatCode(() -> Consultation.consigner(
                    ouverture(MAINTENANT.minus(Duration.ofDays(89)), null, null), MAINTENANT))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("refuse une consignation incomplète")
        void consignationsRefusees() {
            assertThatThrownBy(() -> Consultation.consigner(new Consultation.Ouverture(null,
                    CAPITALE, APPEL_DE_SUIVI, "M", MAINTENANT, "a", null, null,
                    null), MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Consultation.consigner(new Consultation.Ouverture(USAGER,
                    CAPITALE, null, "M", MAINTENANT, "a", null, null, null), MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Consultation.consigner(new Consultation.Ouverture(USAGER,
                    CAPITALE, APPEL_DE_SUIVI, " ", MAINTENANT, "a", null, null,
                    null), MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("ne raconte rien");
            assertThatThrownBy(() -> Consultation.consigner(new Consultation.Ouverture(USAGER,
                    CAPITALE, APPEL_DE_SUIVI,
                    "m".repeat(Consultation.LONGUEUR_MAXIMALE_DU_MOTIF + 1), MAINTENANT, "a", null,
                    null, null), MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Consultation.consigner(new Consultation.Ouverture(USAGER,
                    CAPITALE, APPEL_DE_SUIVI, "M", null, "a", null, null, null),
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Consultation.consigner(new Consultation.Ouverture(USAGER,
                    CAPITALE, APPEL_DE_SUIVI, "M", MAINTENANT, " ", null, null,
                    null), MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Consultation.consigner(null, MAINTENANT))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("se clôt en figeant le contexte clinique (C5, AD-34)")
        void clotureEtContexte() {
            Consultation consignee = consultation();
            Consultation.ContexteFige contexte = new Consultation.ContexteFige(
                    List.of("Insuffisance cardiaque"), List.of("Metoprolol 50 mg"),
                    List.of("Pénicilline — potentiellement fatale"));

            consignee.clore(new Consultation.Conclusion("Exacerbation probable",
                    ListesDEssai.CONSULTATION_SOUS_24H, "Visite à domicile demain matin"),
                    contexte, MAINTENANT);

            assertThat(consignee.statut()).isEqualTo(StatutConsultation.CLOSE);
            assertThat(consignee.estClose()).isTrue();
            assertThat(consignee.faitFoi()).isTrue();
            assertThat(consignee.constat()).contains("Exacerbation probable");
            assertThat(consignee.niveauDUrgence()).contains(ListesDEssai.CONSULTATION_SOUS_24H.id());
            assertThat(consignee.suite()).contains("Visite à domicile demain matin");
            assertThat(consignee.closeA()).contains(MAINTENANT);
            assertThat(consignee.contexteFige()).contains(contexte);
        }

        @Test
        @DisplayName("refuse une conclusion incomplète (C5)")
        void conclusionsRefusees() {
            assertThatThrownBy(() -> consultation().clore(new Consultation.Conclusion(" ",
                    ListesDEssai.SURVEILLANCE, null), null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("constat");
            assertThatThrownBy(() -> consultation().clore(new Consultation.Conclusion(
                    "c".repeat(Consultation.LONGUEUR_MAXIMALE_DU_CONSTAT + 1),
                    ListesDEssai.SURVEILLANCE, null), null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> consultation().clore(new Consultation.Conclusion("Constat",
                    null, null), null, MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> consultation().clore(null, null, MAINTENANT))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> consultation().clore(new Consultation.Conclusion("Constat",
                    ListesDEssai.SURVEILLANCE,
                    "s".repeat(Consultation.LONGUEUR_MAXIMALE_DE_LA_SUITE + 1)), null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse un niveau d'urgence élevé sans suite décidée")
        void urgenceSansSuite() {
            assertThatThrownBy(() -> consultation().clore(new Consultation.Conclusion("Constat",
                    ListesDEssai.CONSULTATION_IMMEDIATE, "  "), null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("alarme sans rien engager");

            assertThatCode(() -> consultation().clore(new Consultation.Conclusion("Constat",
                    ListesDEssai.SURVEILLANCE, null), null, MAINTENANT))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("ne se clôt pas deux fois (C6)")
        void clotureUnique() {
            Consultation close = consultation();
            close.clore(new Consultation.Conclusion("Constat", ListesDEssai.AUCUNE_URGENCE, null),
                    null, MAINTENANT);

            assertThatThrownBy(() -> close.clore(new Consultation.Conclusion("Autre",
                    ListesDEssai.AUCUNE_URGENCE, null), null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà close");
        }

        @Test
        @DisplayName("se rectifie une fois, et jamais par elle-même (C6)")
        void rectification() {
            Consultation close = consultation();
            close.clore(new Consultation.Conclusion("Constat", ListesDEssai.AUCUNE_URGENCE, null),
                    null, MAINTENANT);
            UUID rectification = UUID.randomUUID();

            close.marquerRectifieePar(rectification);

            assertThat(close.statut()).isEqualTo(StatutConsultation.RECTIFIEE);
            assertThat(close.estClose()).isTrue();
            assertThat(close.faitFoi()).isFalse();
            assertThat(close.rectifieePar()).contains(rectification);

            assertThatThrownBy(() -> close.marquerRectifieePar(UUID.randomUUID()))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà été rectifiée");
            assertThatThrownBy(() -> consultation().marquerRectifieePar(UUID.randomUUID()))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("encore en cours");
            assertThatThrownBy(() -> consultation().marquerRectifieePar(null))
                    .isInstanceOf(NullPointerException.class);

            Consultation autre = consultation();
            autre.clore(new Consultation.Conclusion("Constat", ListesDEssai.AUCUNE_URGENCE, null),
                    null, MAINTENANT);
            assertThatThrownBy(() -> autre.marquerRectifieePar(autre.identifiant()))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("elle-même");
        }

        @Test
        @DisplayName("se reconstitue dans l'état où elle était, contexte figé compris")
        void reconstitution() {
            UUID identifiant = UUID.randomUUID();
            UUID rectification = UUID.randomUUID();
            Consultation.ContexteFige contexte = new Consultation.ContexteFige(null, null, null);

            Consultation reconstituee = Consultation.reconstituer(identifiant,
                    ouverture(MAINTENANT.minus(Duration.ofHours(3)), null, null), MAINTENANT,
                    new Consultation.EtatPersiste(StatutConsultation.RECTIFIEE, "Constat",
                            ListesDEssai.SURVEILLANCE.id(), "Suite", MAINTENANT, contexte,
                            rectification));

            assertThat(reconstituee.identifiant()).isEqualTo(identifiant);
            assertThat(reconstituee.statut()).isEqualTo(StatutConsultation.RECTIFIEE);
            assertThat(reconstituee.rectifieePar()).contains(rectification);
            assertThat(reconstituee.signesVitaux().estVide()).isTrue();
            assertThat(contexte.problemesActifs()).isEmpty();
            assertThat(contexte.medicationActive()).isEmpty();
            assertThat(contexte.allergies()).isEmpty();

            Consultation sansStatut = Consultation.reconstituer(UUID.randomUUID(),
                    ouverture(MAINTENANT, null, null), MAINTENANT,
                    new Consultation.EtatPersiste(null, null, null, null, null, null, null));
            assertThat(sansStatut.statut()).isEqualTo(StatutConsultation.EN_COURS);
        }

        @Test
        @DisplayName("nomme lisiblement ses types, ses statuts et ses niveaux d'urgence")
        void libelles() {
            for (StatutConsultation statut : StatutConsultation.values()) {
                assertThat(statut.libelle()).isNotBlank();
            }
        }

        @Test
        @DisplayName("exige la suite selon l'attribut du niveau, même d'un niveau créé par l'établissement (FONC-T03)")
        void suiteSelonLAttribut() {
            var aRappeler = ListesDEssai.nouvelle("RAPPEL_SOUS_72H", "Rappel dans les 72 heures",
                    java.util.Map.of(Consultation.EXIGE_UNE_SUITE, "true"));
            var simpleNote = ListesDEssai.nouvelle("NOTE", "Note au dossier",
                    java.util.Map.of(Consultation.EXIGE_UNE_SUITE, "false"));

            assertThatThrownBy(() -> consultation().clore(new Consultation.Conclusion("Constat", aRappeler, null),
                    null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("« Rappel dans les 72 heures » sans suite décidée");
            Consultation close = consultation();
            close.clore(new Consultation.Conclusion("Constat", simpleNote, null), null, MAINTENANT);
            assertThat(close.niveauDUrgence()).contains(simpleNote.id());
            assertThat(close.suite()).isEmpty();
            assertThatCode(() -> consultation().clore(new Consultation.Conclusion("Constat",
                    ListesDEssai.AUCUNE_URGENCE, null), null, MAINTENANT)).doesNotThrowAnyException();
            assertThatThrownBy(() -> consultation().clore(new Consultation.Conclusion("Constat",
                    ListesDEssai.URGENCE_VITALE, null), null, MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Le résumé transmis aux autres contextes")
    class Resume {

        @Test
        @DisplayName("est figé, textuel, et sait dire qu'il est vide (AD-36)")
        void resumeFige() {
            ResumeSante vide = ResumeSante.vide();
            assertThat(vide.estVide()).isTrue();
            assertThat(vide.statutAllergique())
                    .isEqualTo(StatutAllergiqueDuDossier.Etat.NON_DOCUMENTE.libelle());

            ResumeSante garni = new ResumeSante(List.of("Insuffisance cardiaque"),
                    List.of("Pénicilline"), List.of("Metoprolol 50 mg"), "Allergies documentées");
            assertThat(garni.estVide()).isFalse();
            assertThat(garni.problemesActifs()).containsExactly("Insuffisance cardiaque");

            ResumeSante nuls = new ResumeSante(null, null, null, null);
            assertThat(nuls.estVide()).isTrue();
            assertThat(nuls.allergies()).isEmpty();
            assertThat(nuls.medicationActive()).isEmpty();
        }
    }
}
