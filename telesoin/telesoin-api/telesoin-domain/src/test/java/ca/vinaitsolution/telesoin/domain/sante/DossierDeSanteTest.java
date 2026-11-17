package ca.vinaitsolution.telesoin.domain.sante;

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
 * Dossier de santé — invariants du domaine.
 *
 * <p>Chaque essai correspond à une règle de l'analyse métier (P1–P6, A1–A4, C1–C7, M1–M6). Ce qui est
 * éprouvé n'est pas la mécanique des accesseurs mais les formes que le domaine <strong>refuse</strong> :
 * un problème daté de demain, une allergie potentiellement fatale sans réaction décrite, une
 * température sans voie de mesure, un prescripteur sur une ligne déclarée par l'usager, un traitement
 * arrêté sans motif. Chacune de ces formes se saisit sans effort dans un champ de texte libre — c'est
 * précisément ce que le modèle du socle laissait passer.
 */
@DisplayName("Dossier de santé")
class DossierDeSanteTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");
    private static final Instant IL_Y_A_UN_MOIS = MAINTENANT.minus(Duration.ofDays(30));

    // ------------------------------------------------------------------ Problèmes

    private static ProblemeDeSante.Description description(Codification codification,
                                                           Instant constateA) {
        return new ProblemeDeSante.Description(USAGER, CAPITALE, "Insuffisance cardiaque",
                codification, constateA, "Classe NYHA III");
    }

    private static ProblemeDeSante probleme() {
        return ProblemeDeSante.consigner(
                description(new Codification(SystemeDeCodage.CIM_10, "I50"), IL_Y_A_UN_MOIS),
                "inf.tremblay", MAINTENANT);
    }

    @Nested
    @DisplayName("Un problème de santé")
    class Problemes {

        @Test
        @DisplayName("porte un libellé, une date de constatation et un auteur (P1)")
        void consignationComplete() {
            ProblemeDeSante consigne = probleme();

            assertThat(consigne.libelle()).isEqualTo("Insuffisance cardiaque");
            assertThat(consigne.constateA()).isEqualTo(IL_Y_A_UN_MOIS);
            assertThat(consigne.consignePar()).isEqualTo("inf.tremblay");
            assertThat(consigne.consigneA()).isEqualTo(MAINTENANT);
            assertThat(consigne.statut()).isEqualTo(StatutProbleme.ACTIF);
            assertThat(consigne.estActif()).isTrue();
            assertThat(consigne.precision()).contains("Classe NYHA III");
            assertThat(consigne.usager()).isEqualTo(USAGER);
            assertThat(consigne.etablissement()).isEqualTo(CAPITALE);
            assertThat(consigne.identifiant()).isNotNull();
        }

        @Test
        @DisplayName("refuse un libellé absent, trop long, ou une précision démesurée (P1)")
        void libelleBorne() {
            assertThatThrownBy(() -> ProblemeDeSante.consigner(
                    new ProblemeDeSante.Description(USAGER, CAPITALE, "  ", null, IL_Y_A_UN_MOIS, null),
                    "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("de quoi la personne souffre");
            assertThatThrownBy(() -> ProblemeDeSante.consigner(
                    new ProblemeDeSante.Description(USAGER, CAPITALE,
                            "a".repeat(ProblemeDeSante.LONGUEUR_MAXIMALE_DU_LIBELLE + 1), null,
                            IL_Y_A_UN_MOIS, null), "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ProblemeDeSante.consigner(
                    new ProblemeDeSante.Description(USAGER, CAPITALE, "Problème", null,
                            IL_Y_A_UN_MOIS,
                            "p".repeat(ProblemeDeSante.LONGUEUR_MAXIMALE_DE_LA_PRECISION + 1)),
                    "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("exige son rattachement, sa date, son auteur et son identifiant")
        void rattachementsObligatoires() {
            assertThatThrownBy(() -> ProblemeDeSante.consigner(
                    new ProblemeDeSante.Description(null, CAPITALE, "P", null, IL_Y_A_UN_MOIS, null),
                    "inf.tremblay", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ProblemeDeSante.consigner(
                    new ProblemeDeSante.Description(USAGER, null, "P", null, IL_Y_A_UN_MOIS, null),
                    "inf.tremblay", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ProblemeDeSante.consigner(
                    new ProblemeDeSante.Description(USAGER, CAPITALE, "P", null, null, null),
                    "inf.tremblay", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ProblemeDeSante.consigner(
                    description(null, IL_Y_A_UN_MOIS), " ", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ProblemeDeSante.consigner(null, "inf.tremblay", MAINTENANT))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> ProblemeDeSante.reconstituer(null,
                    description(null, IL_Y_A_UN_MOIS),
                    new ProblemeDeSante.Consignation("inf.tremblay", MAINTENANT),
                    new ProblemeDeSante.EtatPersiste(null, null, null, null, null)))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> ProblemeDeSante.reconstituer(UUID.randomUUID(),
                    description(null, IL_Y_A_UN_MOIS),
                    new ProblemeDeSante.Consignation("inf.tremblay", null),
                    new ProblemeDeSante.EtatPersiste(null, null, null, null, null)))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse une constatation dans le futur (P5)")
        void constatationFuture() {
            assertThatThrownBy(() -> ProblemeDeSante.consigner(
                    description(null, MAINTENANT.plusSeconds(1)), "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("futur");
        }

        @Test
        @DisplayName("accepte un codage facultatif, et l'exige entier quand il est fourni (P2)")
        void codageFacultatif() {
            assertThat(ProblemeDeSante.consigner(description(null, IL_Y_A_UN_MOIS), "inf.tremblay",
                    MAINTENANT).codification()).isEmpty();
            assertThat(probleme().codification()).contains(new Codification(SystemeDeCodage.CIM_10, "I50"));

            assertThatThrownBy(() -> new Codification(null, "I50"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Codification(SystemeDeCodage.CIM_10, " "))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("terminologie");
            assertThatThrownBy(() -> new Codification(SystemeDeCodage.CIM_10, "C".repeat(33)))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("normalise et présente son code avec sa terminologie")
        void codeNormalise() {
            Codification codification = new Codification(SystemeDeCodage.CIM_10, "  i50 ");
            assertThat(codification.code()).isEqualTo("I50");
            assertThat(codification.cle()).isEqualTo("CIM_10:I50");
            assertThat(codification).hasToString("CIM-10 I50");
            assertThat(SystemeDeCodage.SNOMED_CT.libelle()).isEqualTo("SNOMED CT");
            assertThat(SystemeDeCodage.CIM_10.description()).isNotBlank();
        }

        @Test
        @DisplayName("ne se dédoublonne que sur le code — un libellé libre n'est pas une identité (P6)")
        void cleDeDoublon() {
            assertThat(probleme().cleDeDoublon()).contains("CIM_10:I50");
            assertThat(ProblemeDeSante.consigner(description(null, IL_Y_A_UN_MOIS), "inf.tremblay",
                    MAINTENANT).cleDeDoublon()).isEmpty();
        }

        @Test
        @DisplayName("se résout avec une date, jamais avant sa constatation ni dans le futur (P3)")
        void resolution() {
            ProblemeDeSante consigne = probleme();
            Instant resolution = MAINTENANT.minus(Duration.ofDays(2));

            consigne.resoudre(resolution, "dr.gagnon", MAINTENANT);

            assertThat(consigne.statut()).isEqualTo(StatutProbleme.RESOLU);
            assertThat(consigne.estActif()).isFalse();
            assertThat(consigne.resoluA()).contains(resolution);
            assertThat(consigne.resoluPar()).contains("dr.gagnon");
        }

        @Test
        @DisplayName("refuse les résolutions impossibles (P3)")
        void resolutionsRefusees() {
            assertThatThrownBy(() -> probleme().resoudre(null, "dr.gagnon", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> probleme().resoudre(IL_Y_A_UN_MOIS.minusSeconds(1),
                    "dr.gagnon", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("avant d'avoir été constaté");
            assertThatThrownBy(() -> probleme().resoudre(MAINTENANT.plusSeconds(1), "dr.gagnon",
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> probleme().resoudre(MAINTENANT, " ", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);

            ProblemeDeSante resolu = probleme();
            resolu.resoudre(MAINTENANT, "dr.gagnon", MAINTENANT);
            assertThatThrownBy(() -> resolu.resoudre(MAINTENANT, "dr.gagnon", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("Seul un problème actif");
        }

        @Test
        @DisplayName("ne s'efface pas : une erreur se signale, avec son motif (P4)")
        void erreurSignalee() {
            ProblemeDeSante consigne = probleme();
            consigne.marquerErrone("Confusion avec le dossier voisin", "inf.tremblay", MAINTENANT);

            assertThat(consigne.statut()).isEqualTo(StatutProbleme.ERRONE);
            assertThat(consigne.estActif()).isFalse();
            assertThat(consigne.motifDErreur()).contains("Confusion avec le dossier voisin");
            assertThat(consigne.marqueErronePar()).contains("inf.tremblay");

            assertThatThrownBy(() -> consigne.marquerErrone("Encore", "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> probleme().marquerErrone(" ", "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("dire laquelle");
            assertThatThrownBy(() -> probleme().marquerErrone("Motif", " ", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> probleme().marquerErrone("Motif", "inf.tremblay", null))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("se reconstitue depuis la persistance dans l'état où il était")
        void reconstitution() {
            UUID identifiant = UUID.randomUUID();
            ProblemeDeSante reconstitue = ProblemeDeSante.reconstituer(identifiant,
                    description(new Codification(SystemeDeCodage.CIM_10, "I50"), IL_Y_A_UN_MOIS),
                    new ProblemeDeSante.Consignation("inf.tremblay", MAINTENANT),
                    new ProblemeDeSante.EtatPersiste(StatutProbleme.RESOLU, MAINTENANT, "dr.gagnon",
                            null, null));

            assertThat(reconstitue.identifiant()).isEqualTo(identifiant);
            assertThat(reconstitue.statut()).isEqualTo(StatutProbleme.RESOLU);
            assertThat(reconstitue.resoluPar()).contains("dr.gagnon");
            assertThat(reconstitue.motifDErreur()).isEmpty();
            assertThat(reconstitue.marqueErronePar()).isEmpty();

            ProblemeDeSante sansStatut = ProblemeDeSante.reconstituer(UUID.randomUUID(),
                    description(null, IL_Y_A_UN_MOIS),
                    new ProblemeDeSante.Consignation("inf.tremblay", MAINTENANT),
                    new ProblemeDeSante.EtatPersiste(null, null, null, null, null));
            assertThat(sansStatut.statut()).isEqualTo(StatutProbleme.ACTIF);
        }

        @Test
        @DisplayName("nomme lisiblement ses états")
        void libellesDesStatuts() {
            for (StatutProbleme statut : StatutProbleme.values()) {
                assertThat(statut.libelle()).isNotBlank();
            }
            assertThat(StatutProbleme.ACTIF.compteDansLaSituationCourante()).isTrue();
            assertThat(StatutProbleme.RESOLU.compteDansLaSituationCourante()).isFalse();
            assertThat(StatutProbleme.ERRONE.compteDansLaSituationCourante()).isFalse();
        }
    }

    // ------------------------------------------------------------------ Allergies

    private static AllergieOuIntolerance.Declaration declaration(Criticite criticite,
                                                                  String reaction) {
        return new AllergieOuIntolerance.Declaration(USAGER, CAPITALE, "Pénicilline",
                CategorieAllergie.MEDICAMENT, criticite, reaction);
    }

    private static AllergieOuIntolerance allergie() {
        return AllergieOuIntolerance.consigner(
                declaration(Criticite.POTENTIELLEMENT_FATALE, "Œdème de Quincke en 2019"),
                "inf.tremblay", MAINTENANT);
    }

    @Nested
    @DisplayName("Une allergie")
    class Allergies {

        @Test
        @DisplayName("porte substance, catégorie et criticité (A1)")
        void declarationComplete() {
            AllergieOuIntolerance consignee = allergie();

            assertThat(consignee.substance()).isEqualTo("Pénicilline");
            assertThat(consignee.categorie()).isEqualTo(CategorieAllergie.MEDICAMENT);
            assertThat(consignee.criticite()).isEqualTo(Criticite.POTENTIELLEMENT_FATALE);
            assertThat(consignee.statut()).isEqualTo(StatutAllergie.CONFIRMEE);
            assertThat(consignee.reaction()).contains("Œdème de Quincke en 2019");
            assertThat(consignee.consigneePar()).isEqualTo("inf.tremblay");
            assertThat(consignee.consigneeA()).isEqualTo(MAINTENANT);
            assertThat(consignee.usager()).isEqualTo(USAGER);
            assertThat(consignee.etablissement()).isEqualTo(CAPITALE);
            assertThat(consignee.identifiant()).isNotNull();
            assertThat(consignee.reviseeA()).isEmpty();
            assertThat(consignee.reviseePar()).isEmpty();
            assertThat(consignee.motifDeRevision()).isEmpty();
        }

        @Test
        @DisplayName("potentiellement fatale, exige la réaction observée (A2)")
        void reactionExigee() {
            assertThatThrownBy(() -> AllergieOuIntolerance.consigner(
                    declaration(Criticite.POTENTIELLEMENT_FATALE, "  "), "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("n'aide personne à juger");

            assertThatCode(() -> AllergieOuIntolerance.consigner(
                    declaration(Criticite.LEGERE, null), "inf.tremblay", MAINTENANT))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("refuse une déclaration incomplète ou démesurée")
        void declarationsRefusees() {
            assertThatThrownBy(() -> AllergieOuIntolerance.consigner(
                    new AllergieOuIntolerance.Declaration(null, CAPITALE, "S",
                            CategorieAllergie.ALIMENT, Criticite.LEGERE, null),
                    "inf.tremblay", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> AllergieOuIntolerance.consigner(
                    new AllergieOuIntolerance.Declaration(USAGER, CAPITALE, " ",
                            CategorieAllergie.ALIMENT, Criticite.LEGERE, null),
                    "inf.tremblay", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> AllergieOuIntolerance.consigner(
                    new AllergieOuIntolerance.Declaration(USAGER, CAPITALE,
                            "s".repeat(AllergieOuIntolerance.LONGUEUR_MAXIMALE_DE_LA_SUBSTANCE + 1),
                            CategorieAllergie.ALIMENT, Criticite.LEGERE, null),
                    "inf.tremblay", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> AllergieOuIntolerance.consigner(
                    new AllergieOuIntolerance.Declaration(USAGER, CAPITALE, "S", null,
                            Criticite.LEGERE, null), "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> AllergieOuIntolerance.consigner(
                    declaration(Criticite.LEGERE,
                            "r".repeat(AllergieOuIntolerance.LONGUEUR_MAXIMALE_DE_LA_REACTION + 1)),
                    "inf.tremblay", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> AllergieOuIntolerance.consigner(
                    declaration(Criticite.LEGERE, null), " ", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> AllergieOuIntolerance.consigner(
                    declaration(Criticite.LEGERE, null), "inf.tremblay", null))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> AllergieOuIntolerance.consigner(null, "inf.tremblay", MAINTENANT))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("se révise avec un motif, une seule fois (A3)")
        void revision() {
            AllergieOuIntolerance consignee = allergie();
            consignee.reviser(StatutAllergie.INFIRMEE, null, null,
                    "Bilan allergologique négatif en 2027", "dr.gagnon", MAINTENANT);

            assertThat(consignee.statut()).isEqualTo(StatutAllergie.INFIRMEE);
            assertThat(consignee.motifDeRevision()).contains("Bilan allergologique négatif en 2027");
            assertThat(consignee.reviseePar()).contains("dr.gagnon");
            assertThat(consignee.reviseeA()).contains(MAINTENANT);

            assertThatThrownBy(() -> consignee.reviser(StatutAllergie.REQUALIFIEE, null, null,
                    "Encore", "dr.gagnon", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà été révisée");
        }

        @Test
        @DisplayName("refuse les révisions qui n'en sont pas")
        void revisionsRefusees() {
            assertThatThrownBy(() -> allergie().reviser(StatutAllergie.CONFIRMEE, null, null,
                    "Motif", "dr.gagnon", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("ne change rien");
            assertThatThrownBy(() -> allergie().reviser(null, null, null, "Motif", "dr.gagnon",
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> allergie().reviser(StatutAllergie.INFIRMEE, null, null, " ",
                    "dr.gagnon", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("sur quoi l'on se fonde");
            assertThatThrownBy(() -> allergie().reviser(StatutAllergie.INFIRMEE, null, null, "Motif",
                    " ", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("requalifiée en potentiellement fatale, exige toujours la réaction")
        void requalificationExigeante() {
            AllergieOuIntolerance legere = AllergieOuIntolerance.consigner(
                    declaration(Criticite.LEGERE, null), "inf.tremblay", MAINTENANT);

            assertThatThrownBy(() -> legere.reviser(StatutAllergie.REQUALIFIEE,
                    Criticite.POTENTIELLEMENT_FATALE, null, "Réaction plus grave qu'annoncée",
                    "dr.gagnon", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("réaction observée");

            legere.reviser(StatutAllergie.REQUALIFIEE, Criticite.POTENTIELLEMENT_FATALE,
                    "Choc anaphylactique", "Réaction plus grave qu'annoncée", "dr.gagnon",
                    MAINTENANT);
            assertThat(legere.criticite()).isEqualTo(Criticite.POTENTIELLEMENT_FATALE);
            assertThat(legere.reaction()).contains("Choc anaphylactique");
        }

        @Test
        @DisplayName("s'oppose à un médicament qui la contient, et à lui seul (M6)")
        void oppositionAuMedicament() {
            AllergieOuIntolerance penicilline = allergie();

            assertThat(penicilline.sOpposeA("Pénicilline V 300 mg")).isTrue();
            assertThat(penicilline.sOpposeA("penicilline")).isTrue();
            assertThat(penicilline.sOpposeA("Metoprolol 50 mg")).isFalse();
            assertThat(penicilline.sOpposeA(null)).isFalse();
            assertThat(penicilline.sOpposeA("  ")).isFalse();
        }

        @Test
        @DisplayName("ne s'oppose plus une fois infirmée, ni si elle n'est pas médicamenteuse")
        void oppositionLeveeOuHorsSujet() {
            AllergieOuIntolerance infirmee = allergie();
            infirmee.reviser(StatutAllergie.INFIRMEE, null, null, "Bilan négatif", "dr.gagnon",
                    MAINTENANT);
            assertThat(infirmee.sOpposeA("Pénicilline V")).isFalse();

            AllergieOuIntolerance arachide = AllergieOuIntolerance.consigner(
                    new AllergieOuIntolerance.Declaration(USAGER, CAPITALE, "Arachide",
                            CategorieAllergie.ALIMENT, Criticite.SEVERE, "Urticaire"),
                    "inf.tremblay", MAINTENANT);
            assertThat(arachide.sOpposeA("Arachide")).isFalse();
        }

        @Test
        @DisplayName("se reconstitue dans l'état révisé où elle était")
        void reconstitution() {
            UUID identifiant = UUID.randomUUID();
            AllergieOuIntolerance reconstituee = AllergieOuIntolerance.reconstituer(identifiant,
                    declaration(Criticite.SEVERE, "Urticaire"), "inf.tremblay", MAINTENANT,
                    new AllergieOuIntolerance.EtatPersiste(Criticite.MODEREE, "Urticaire légère",
                            StatutAllergie.REQUALIFIEE, MAINTENANT, "dr.gagnon", "Réévaluée"));

            assertThat(reconstituee.identifiant()).isEqualTo(identifiant);
            assertThat(reconstituee.criticite()).isEqualTo(Criticite.MODEREE);
            assertThat(reconstituee.statut()).isEqualTo(StatutAllergie.REQUALIFIEE);
            assertThat(reconstituee.motifDeRevision()).contains("Réévaluée");

            AllergieOuIntolerance sansStatut = AllergieOuIntolerance.reconstituer(UUID.randomUUID(),
                    declaration(Criticite.LEGERE, null), "inf.tremblay", MAINTENANT,
                    new AllergieOuIntolerance.EtatPersiste(Criticite.LEGERE, null, null, null, null,
                            null));
            assertThat(sansStatut.statut()).isEqualTo(StatutAllergie.CONFIRMEE);
        }

        @Test
        @DisplayName("classe ses criticités, et les nomme toujours en toutes lettres")
        void criticitesOrdonnees() {
            assertThat(Criticite.POTENTIELLEMENT_FATALE.estPlusGraveQue(Criticite.SEVERE)).isTrue();
            assertThat(Criticite.LEGERE.estPlusGraveQue(Criticite.MODEREE)).isFalse();
            assertThat(Criticite.POTENTIELLEMENT_FATALE.exigeLaDescriptionDeLaReaction()).isTrue();
            assertThat(Criticite.SEVERE.exigeLaDescriptionDeLaReaction()).isFalse();
            for (Criticite criticite : Criticite.values()) {
                assertThat(criticite.libelle()).isNotBlank();
                assertThat(criticite.gravite()).isPositive();
            }
            for (CategorieAllergie categorie : CategorieAllergie.values()) {
                assertThat(categorie.libelle()).isNotBlank();
            }
            for (StatutAllergie statut : StatutAllergie.values()) {
                assertThat(statut.libelle()).isNotBlank();
            }
            assertThat(StatutAllergie.INFIRMEE.estOpposable()).isFalse();
            assertThat(StatutAllergie.REQUALIFIEE.estOpposable()).isTrue();
        }
    }

    @Nested
    @DisplayName("Le statut allergique du dossier")
    class StatutAllergique {

        @Test
        @DisplayName("distingue « aucune connue » de « non documenté » (A4)")
        void troisEtats() {
            StatutAllergiqueDuDossier neuf =
                    StatutAllergiqueDuDossier.nonDocumente(USAGER, CAPITALE);
            assertThat(neuf.etat()).isEqualTo(StatutAllergiqueDuDossier.Etat.NON_DOCUMENTE);
            assertThat(neuf.laQuestionAEtePosee()).isFalse();
            assertThat(neuf.declareEventuellementA()).isEmpty();
            assertThat(neuf.declarePar()).isNull();

            StatutAllergiqueDuDossier aucune = StatutAllergiqueDuDossier.aucuneConnue(USAGER,
                    CAPITALE, "inf.tremblay", MAINTENANT);
            assertThat(aucune.laQuestionAEtePosee()).isTrue();
            assertThat(aucune.declarePar()).isEqualTo("inf.tremblay");
            assertThat(aucune.declareEventuellementA()).contains(MAINTENANT);

            StatutAllergiqueDuDossier documente =
                    aucune.avecUneAllergieConsignee("dr.gagnon", MAINTENANT);
            assertThat(documente.etat()).isEqualTo(StatutAllergiqueDuDossier.Etat.DOCUMENTE);
            assertThat(documente.declarePar()).isEqualTo("dr.gagnon");
        }

        @Test
        @DisplayName("exige date et auteur dès qu'une question a été posée")
        void declarationImputable() {
            assertThatThrownBy(() -> new StatutAllergiqueDuDossier(USAGER, CAPITALE,
                    StatutAllergiqueDuDossier.Etat.AUCUNE_CONNUE, null, "inf.tremblay"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new StatutAllergiqueDuDossier(USAGER, CAPITALE,
                    StatutAllergiqueDuDossier.Etat.DOCUMENTE, MAINTENANT, " "))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new StatutAllergiqueDuDossier(USAGER, CAPITALE, null,
                    MAINTENANT, "inf.tremblay")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new StatutAllergiqueDuDossier(null, CAPITALE,
                    StatutAllergiqueDuDossier.Etat.NON_DOCUMENTE, null, null))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new StatutAllergiqueDuDossier(USAGER, null,
                    StatutAllergiqueDuDossier.Etat.NON_DOCUMENTE, null, null))
                    .isInstanceOf(NullPointerException.class);
            for (StatutAllergiqueDuDossier.Etat etat : StatutAllergiqueDuDossier.Etat.values()) {
                assertThat(etat.libelle()).isNotBlank();
            }
        }
    }
}
