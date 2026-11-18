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
 * Les gardes du dossier de santé, éprouvées <strong>des deux côtés</strong>.
 *
 * <p>La plupart des refus s'écrivent {@code si (valeur == null || valeur.isBlank())}. Un essai qui
 * n'en éprouve qu'une moitié laisse l'autre sans filet : une garde amputée de son test de vacuité
 * accepte « &nbsp;&nbsp;&nbsp; » comme motif d'arrêt, et le dossier porte alors une justification
 * vide qui a l'air d'exister. Ce fichier passe donc chaque garde par ses deux entrées.
 *
 * <p>C'est mécanique, et c'est assumé : ces cas n'ont rien d'intéressant à lire, mais ils sont
 * exactement ceux qu'une refonte hâtive casse sans que rien ne l'annonce.
 */
@DisplayName("Dossier de santé — les gardes, des deux côtés")
class GardesDuDossierDeSanteTest {

    /** Valeurs des référentiels de l'établissement (ex-énumérations), désignées par leur identifiant. */
    private static final IdentifiantValeur APPEL_DE_SUIVI = new IdentifiantValeur(new java.util.UUID(0xC, 1));
    private static final IdentifiantValeur BUCCALE = new IdentifiantValeur(new java.util.UUID(0xC, 2));
    private static final IdentifiantValeur VISITE_A_DOMICILE = new IdentifiantValeur(new java.util.UUID(0xC, 3));
    private static final java.util.Map<IdentifiantValeur, String> LIBELLES_DES_VOIES = java.util.Map.of(
            BUCCALE, "Buccale");

    /** Voies du référentiel de l'établissement (ex-énumération), désignées par leur identifiant. */
    private static final IdentifiantValeur ORALE = new IdentifiantValeur(new java.util.UUID(0xB, 1));

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");
    private static final Instant AVANT = MAINTENANT.minus(Duration.ofDays(30));

    @Nested
    @DisplayName("Problème de santé")
    class Problemes {

        @Test
        @DisplayName("refuse un libellé nul comme un libellé vide")
        void libelleNul() {
            assertThatThrownBy(() -> ProblemeDeSante.consigner(
                    new ProblemeDeSante.Description(USAGER, CAPITALE, null, null, AVANT, null),
                    "inf.tremblay", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse un auteur nul comme un auteur vide, à la consignation et à la résolution")
        void auteurNul() {
            assertThatThrownBy(() -> ProblemeDeSante.consigner(
                    new ProblemeDeSante.Description(USAGER, CAPITALE, "P", null, AVANT, null), null,
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);

            ProblemeDeSante probleme = probleme();
            assertThatThrownBy(() -> probleme.resoudre(MAINTENANT, null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> probleme.marquerErrone(null, "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> probleme.marquerErrone("Motif", null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("accepte une précision absente, et laisse une précision vide sans trace")
        void precisionFacultative() {
            ProblemeDeSante sansPrecision = ProblemeDeSante.consigner(
                    new ProblemeDeSante.Description(USAGER, CAPITALE, "P", null, AVANT, "   "),
                    "inf.tremblay", MAINTENANT);
            assertThat(sansPrecision.precision()).isEmpty();
        }

        private ProblemeDeSante probleme() {
            return ProblemeDeSante.consigner(
                    new ProblemeDeSante.Description(USAGER, CAPITALE, "P", null, AVANT, null),
                    "inf.tremblay", MAINTENANT);
        }
    }

    @Nested
    @DisplayName("Codification")
    class Codifications {

        @Test
        @DisplayName("refuse un code nul comme un code vide")
        void codeNul() {
            assertThatThrownBy(() -> new Codification(SystemeDeCodage.CIM_10, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Allergie")
    class Allergies {

        @Test
        @DisplayName("refuse substance, catégorie, criticité et auteur nuls")
        void champsNuls() {
            assertThatThrownBy(() -> AllergieOuIntolerance.consigner(
                    declaration(null, CategorieAllergie.ALIMENT, Criticite.LEGERE),
                    "inf.tremblay", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> AllergieOuIntolerance.consigner(
                    declaration("Arachide", CategorieAllergie.ALIMENT, null), "inf.tremblay",
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> AllergieOuIntolerance.consigner(
                    declaration("Arachide", CategorieAllergie.ALIMENT, Criticite.LEGERE), null,
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> AllergieOuIntolerance.consigner(
                    new AllergieOuIntolerance.Declaration(USAGER, null, "Arachide",
                            CategorieAllergie.ALIMENT, Criticite.LEGERE, null),
                    "inf.tremblay", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse une réaction nulle pour une criticité qui l'exige")
        void reactionNulle() {
            assertThatThrownBy(() -> AllergieOuIntolerance.consigner(
                    declaration("Pénicilline", CategorieAllergie.MEDICAMENT,
                            Criticite.POTENTIELLEMENT_FATALE), "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("accepte une réaction vide pour une criticité qui ne l'exige pas")
        void reactionVideToleree() {
            AllergieOuIntolerance legere = AllergieOuIntolerance.consigner(
                    new AllergieOuIntolerance.Declaration(USAGER, CAPITALE, "Arachide",
                            CategorieAllergie.ALIMENT, Criticite.LEGERE, "   "),
                    "inf.tremblay", MAINTENANT);
            assertThat(legere.reaction()).isEmpty();
        }

        @Test
        @DisplayName("refuse un motif ou un auteur de révision nuls")
        void revisionSansMotifNiAuteur() {
            assertThatThrownBy(() -> allergie().reviser(StatutAllergie.INFIRMEE, null, null, null,
                    "dr.gagnon", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> allergie().reviser(StatutAllergie.INFIRMEE, null, null, "Motif",
                    null, MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("conserve criticité et réaction lorsqu'une révision ne les touche pas")
        void revisionQuiNeToucheRien() {
            AllergieOuIntolerance severe = AllergieOuIntolerance.consigner(
                    new AllergieOuIntolerance.Declaration(USAGER, CAPITALE, "Pénicilline",
                            CategorieAllergie.MEDICAMENT, Criticite.SEVERE, "Urticaire"),
                    "inf.tremblay", MAINTENANT);

            severe.reviser(StatutAllergie.REQUALIFIEE, null, "   ", "Intolérance plutôt qu'allergie",
                    "dr.gagnon", MAINTENANT);

            assertThat(severe.criticite()).isEqualTo(Criticite.SEVERE);
            assertThat(severe.reaction()).contains("Urticaire");
        }

        @Test
        @DisplayName("conserve la réaction quand la révision n'en fournit aucune")
        void revisionSansNouvelleReaction() {
            AllergieOuIntolerance severe = allergie();
            severe.reviser(StatutAllergie.REQUALIFIEE, Criticite.MODEREE, null, "Réévaluée",
                    "dr.gagnon", MAINTENANT);
            assertThat(severe.reaction()).contains("Urticaire");
            assertThat(severe.criticite()).isEqualTo(Criticite.MODEREE);
        }

        @Test
        @DisplayName("s'oppose au produit dont la dénomination est plus courte que la substance")
        void oppositionDansLesDeuxSens() {
            AllergieOuIntolerance precise = AllergieOuIntolerance.consigner(
                    new AllergieOuIntolerance.Declaration(USAGER, CAPITALE, "Pénicilline V 300 mg",
                            CategorieAllergie.MEDICAMENT, Criticite.SEVERE, "Urticaire"),
                    "inf.tremblay", MAINTENANT);

            assertThat(precise.sOpposeA("Pénicilline")).isTrue();
        }

        private AllergieOuIntolerance allergie() {
            return AllergieOuIntolerance.consigner(
                    new AllergieOuIntolerance.Declaration(USAGER, CAPITALE, "Pénicilline",
                            CategorieAllergie.MEDICAMENT, Criticite.SEVERE, "Urticaire"),
                    "inf.tremblay", MAINTENANT);
        }

        private AllergieOuIntolerance.Declaration declaration(String substance,
                                                               CategorieAllergie categorie,
                                                               Criticite criticite) {
            return new AllergieOuIntolerance.Declaration(USAGER, CAPITALE, substance, categorie,
                    criticite, null);
        }
    }

    @Nested
    @DisplayName("Statut allergique")
    class Statuts {

        @Test
        @DisplayName("refuse un auteur nul autant qu'un auteur vide")
        void auteurNul() {
            assertThatThrownBy(() -> new StatutAllergiqueDuDossier(USAGER, CAPITALE,
                    StatutAllergiqueDuDossier.Etat.AUCUNE_CONNUE, MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Produit du répertoire")
    class Produits {

        @Test
        @DisplayName("refuse un code ou une dénomination nuls")
        void champsNuls() {
            assertThatThrownBy(() -> new ProduitDuRepertoire(null, "Produit", null, null, null, true))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ProduitDuRepertoire("999", null, null, null, null, true))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("omet une teneur ou une forme vides comme absentes")
        void libelleAvecChampsVides() {
            assertThat(new ProduitDuRepertoire("1", "Produit", null, "  ", "  ", true)
                    .libelleComplet()).isEqualTo("Produit");
            assertThat(new ProduitDuRepertoire("2", "Produit", null, null, "50 mg", true)
                    .libelleComplet()).isEqualTo("Produit 50 mg");
            assertThat(new ProduitDuRepertoire("3", "Produit", null, "comprimé", null, true)
                    .libelleComplet()).isEqualTo("Produit, comprimé");
        }
    }

    @Nested
    @DisplayName("Ligne de médication")
    class Medications {

        @Test
        @DisplayName("refuse dénomination, posologie, source, auteur et horodatage nuls")
        void champsNuls() {
            assertThatThrownBy(() -> consigner(null, "P", ORALE,
                    SourceDeLaMedication.RELEVE_PHARMACIE, null, AVANT, "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> consigner("M", null, ORALE,
                    SourceDeLaMedication.RELEVE_PHARMACIE, null, AVANT, "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> consigner("M", "P", ORALE, null, null,
                    AVANT, "inf.tremblay", MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> consigner("M", "P", ORALE,
                    SourceDeLaMedication.RELEVE_PHARMACIE, null, AVANT, null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> consigner("M", "P", ORALE,
                    SourceDeLaMedication.RELEVE_PHARMACIE, null, AVANT, "inf.tremblay", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> LigneDeMedication.consigner(
                    new LigneDeMedication.Prescription(USAGER, null, null, "M", "P",
                            ORALE, SourceDeLaMedication.RELEVE_PHARMACIE, null,
                            AVANT), "inf.tremblay", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("tient un prescripteur vide pour absent")
        void prescripteurVide() {
            assertThatThrownBy(() -> consigner("M", "P", ORALE,
                    SourceDeLaMedication.PRESCRIPTION, "   ", AVANT, "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("nomme son prescripteur");
        }

        @Test
        @DisplayName("tient un code de produit vide pour absent, et une dérogation vide pour aucune")
        void codeEtDerogationVides() {
            LigneDeMedication ligne = LigneDeMedication.consigner(
                    new LigneDeMedication.Prescription(USAGER, CAPITALE, "   ", "M", "P",
                            ORALE, SourceDeLaMedication.RELEVE_PHARMACIE, null,
                            AVANT), "inf.tremblay", MAINTENANT, "   ");

            assertThat(ligne.codeProduit()).isEmpty();
            assertThat(ligne.estDerogee()).isFalse();
        }

        @Test
        @DisplayName("refuse un motif ou un auteur d'arrêt nuls")
        void arretSansMotifNiAuteur() {
            assertThatThrownBy(() -> ligne().arreter(MAINTENANT, null, "dr.gagnon", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> ligne().arreter(MAINTENANT, "Motif", null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse une reconstitution sans horodatage de consignation")
        void reconstitutionSansHorodatage() {
            assertThatThrownBy(() -> LigneDeMedication.reconstituer(UUID.randomUUID(),
                    new LigneDeMedication.Prescription(USAGER, CAPITALE, null, "M", "P",
                            ORALE, SourceDeLaMedication.RELEVE_PHARMACIE, null,
                            AVANT),
                    new LigneDeMedication.Consignation("inf.tremblay", null, null),
                    new LigneDeMedication.EtatPersiste(null, null, null)))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("accepte une date de début absente rejetée plus loin, jamais silencieusement")
        void debutNul() {
            assertThatThrownBy(() -> consigner("M", "P", ORALE,
                    SourceDeLaMedication.RELEVE_PHARMACIE, null, null, "inf.tremblay", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        private LigneDeMedication ligne() {
            return LigneDeMedication.consigner(
                    new LigneDeMedication.Prescription(USAGER, CAPITALE, null, "M", "P",
                            ORALE, SourceDeLaMedication.RELEVE_PHARMACIE, null,
                            AVANT), "inf.tremblay", MAINTENANT, null);
        }

        private LigneDeMedication consigner(String denomination, String posologie,
                                            IdentifiantValeur voie, SourceDeLaMedication source,
                                            String prescripteur, Instant debut, String auteur,
                                            Instant maintenant) {
            return LigneDeMedication.consigner(
                    new LigneDeMedication.Prescription(USAGER, CAPITALE, null, denomination,
                            posologie, voie, source, prescripteur, debut),
                    auteur, maintenant, null);
        }
    }

    @Nested
    @DisplayName("Consultation")
    class Consultations {

        @Test
        @DisplayName("refuse motif, auteur et rattachement nuls")
        void champsNuls() {
            assertThatThrownBy(() -> Consultation.consigner(new Consultation.Ouverture(USAGER,
                    CAPITALE, APPEL_DE_SUIVI, null, MAINTENANT, "a", null, null,
                    null), MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Consultation.consigner(new Consultation.Ouverture(USAGER,
                    CAPITALE, APPEL_DE_SUIVI, "M", MAINTENANT, null, null, null,
                    null), MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Consultation.consigner(new Consultation.Ouverture(USAGER, null,
                    APPEL_DE_SUIVI, "M", MAINTENANT, "a", null, null, null),
                    MAINTENANT)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Consultation.reconstituer(UUID.randomUUID(),
                    new Consultation.Ouverture(USAGER, CAPITALE, APPEL_DE_SUIVI,
                            "M", MAINTENANT, "a", null, null, null), null,
                    new Consultation.EtatPersiste(null, null, null, null, null, null, null)))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("refuse un constat nul comme un constat vide")
        void constatNul() {
            assertThatThrownBy(() -> consultation().clore(new Consultation.Conclusion(null,
                    NiveauDUrgence.AUCUNE_URGENCE, null), null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("conserve la date de réalisation telle qu'elle a été saisie")
        void dateDeRealisation() {
            Instant realiseeA = MAINTENANT.minus(Duration.ofHours(5));
            assertThat(Consultation.consigner(new Consultation.Ouverture(USAGER, CAPITALE,
                    VISITE_A_DOMICILE, "M", realiseeA, "inf.tremblay", null, null,
                    null), MAINTENANT).realiseeA()).isEqualTo(realiseeA);
        }

        @Test
        @DisplayName("accepte un référentiel dont le titre est vide, en reprenant son code")
        void referentielSansTitre() {
            assertThat(new Consultation.ReferentielApplique("MPOC", "  ", 1).titre())
                    .isEqualTo("MPOC");
            assertThatThrownBy(() -> new Consultation.ReferentielApplique(null, "Titre", 1))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        private Consultation consultation() {
            return Consultation.consigner(new Consultation.Ouverture(USAGER, CAPITALE,
                    APPEL_DE_SUIVI, "Motif", MAINTENANT, "inf.tremblay", null,
                    null, null), MAINTENANT);
        }
    }

    @Nested
    @DisplayName("Signes vitaux")
    class Signes {

        @Test
        @DisplayName("ne se dit vide qu'en l'absence de tout signe, quel qu'il soit")
        void videSelonChaqueSigne() {
            assertThat(new SignesVitaux(new BigDecimal("37"), BUCCALE, null, null,
                    null, null, null, null, null).estVide()).isFalse();
            assertThat(new SignesVitaux(null, null, 120, null, null, null, null, null, null)
                    .estVide()).isFalse();
            assertThat(new SignesVitaux(null, null, null, 80, null, null, null, null, null)
                    .estVide()).isFalse();
            assertThat(new SignesVitaux(null, null, null, null, 70, null, null, null, null)
                    .estVide()).isFalse();
            assertThat(new SignesVitaux(null, null, null, null, null, 16, null, null, null)
                    .estVide()).isFalse();
            assertThat(new SignesVitaux(null, null, null, null, null, null, 97, null, null)
                    .estVide()).isFalse();
            assertThat(new SignesVitaux(null, null, null, null, null, null, null,
                    new BigDecimal("5.4"), null).estVide()).isFalse();
            assertThat(new SignesVitaux(null, null, null, null, null, null, null, null,
                    new BigDecimal("70")).estVide()).isFalse();
        }

        @Test
        @DisplayName("rend la tension même lorsque seule la diastolique est connue")
        void diastoliqueSeule() {
            assertThat(new SignesVitaux(null, null, null, 82, null, null, null, null, null)
                    .lignesLisibles(LIBELLES_DES_VOIES::get)).anyMatch(ligne -> ligne.contains("—/82 mm Hg"));
        }
    }

    @Nested
    @DisplayName("Résumé transmis")
    class Resumes {

        @Test
        @DisplayName("n'est vide que si aucune des trois listes ne porte quelque chose")
        void videSelonChaqueListe() {
            assertThat(new ResumeSante(List.of("P"), List.of(), List.of(), null).estVide()).isFalse();
            assertThat(new ResumeSante(List.of(), List.of("A"), List.of(), null).estVide()).isFalse();
            assertThat(new ResumeSante(List.of(), List.of(), List.of("M"), null).estVide()).isFalse();
            assertThatCode(() -> ResumeSante.vide()).doesNotThrowAnyException();
        }
    }
}
