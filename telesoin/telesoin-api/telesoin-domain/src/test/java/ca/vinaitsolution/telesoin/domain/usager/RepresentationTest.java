package ca.vinaitsolution.telesoin.domain.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.consentement.SeuilDAge;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * La représentation de l'usager (US-646, ADR-0263) : désignée par compte ou par invitation, sur pièce si la qualité
 * l'exige, avec une échéance de revue; liée à l'activation, révisée, terminée — jamais deux fois.
 */
@DisplayName("Représentation de l'usager")
class RepresentationTest {

    private static final IdentifiantUsager USAGER = IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 12, 14);
    private static final GesteDuPersonnel GESTE = new GesteDuPersonnel("inf.julie",
            Instant.parse("2026-12-14T15:00:00Z"), AUJOURDHUI);
    private static final QualiteDeRepresentation TUTEUR = new QualiteDeRepresentation(
            new IdentifiantValeur(new UUID(0x646, 1)), true, false);
    private static final QualiteDeRepresentation PROCHE = new QualiteDeRepresentation(
            new IdentifiantValeur(new UUID(0x646, 4)), false, false);
    private static final PieceJustificative JUGEMENT = new PieceJustificative("Jugement de tutelle", "500-14-000123");
    private static final UUID CONSENTEMENT = new UUID(0xC, 1);
    private static final UUID INVITATION = new UUID(0x1, 1);

    private static Representation.Designation designation(String nom, Representation.Titre titre) {
        return new Representation.Designation(new Representation.Ouverture(USAGER, ICI, nom), titre);
    }

    private static Representation parCompte() {
        return Representation.designer(new UUID(0x646, 99), designation("  Paul Roy ", new Representation.Titre(TUTEUR,
                Optional.of(JUGEMENT), AUJOURDHUI.plusMonths(12))), Representation.Lien.parCompte("paul.roy",
                CONSENTEMENT), GESTE);
    }

    private static Representation parInvitation() {
        return Representation.designer(new UUID(0x646, 98), designation("Paul Roy", new Representation.Titre(PROCHE,
                null, AUJOURDHUI.plusMonths(12))), Representation.Lien.parInvitation(INVITATION), GESTE);
    }

    @Nested
    @DisplayName("La désignation")
    class LaDesignation {

        @Test
        @DisplayName("retient le nom épuré, la qualité, la pièce, l'échéance et le lien")
        void retient() {
            Representation representation = parCompte();

            assertThat(representation.nom()).isEqualTo("Paul Roy");
            assertThat(representation.qualite()).isEqualTo(TUTEUR.valeur());
            assertThat(representation.piece()).contains(JUGEMENT);
            assertThat(representation.echeanceDeRevue()).isEqualTo(AUJOURDHUI.plusMonths(12));
            assertThat(representation.lien().compte()).contains("paul.roy");
            assertThat(representation.lien().consentement()).contains(CONSENTEMENT);
            assertThat(representation.lien().invitation()).isEmpty();
            assertThat(representation.designation()).isEqualTo(GESTE);
            assertThat(representation.usager()).isEqualTo(USAGER);
            assertThat(representation.etablissement()).isEqualTo(ICI);
            assertThat(representation.identifiant()).isEqualTo(new UUID(0x646, 99));
            assertThat(representation.avis()).isEqualTo(Representation.Avis.AUCUN);
            assertThat(representation.derniereRevue()).isEmpty();
            assertThat(representation.fin()).isEmpty();
            assertThat(representation.estEnVigueur()).isTrue();
            assertThat(representation.titre()).isEqualTo(new Representation.TitreRetenu(TUTEUR.valeur(),
                    Optional.of(JUGEMENT), AUJOURDHUI.plusMonths(12)));
        }

        @Test
        @DisplayName("exige la pièce que la qualité exige")
        void exigeLaPiece() {
            assertThatThrownBy(() -> new Representation.Titre(TUTEUR, Optional.empty(), AUJOURDHUI.plusMonths(1)))
                    .isInstanceOf(PieceJustificativeExigee.class);
        }

        @Test
        @DisplayName("se passe de pièce quand la qualité n'en exige pas")
        void sansPiece() {
            assertThat(parInvitation().piece()).isEmpty();
        }

        @ParameterizedTest(name = "« {0} »")
        @CsvSource(value = {"NUL", "'   '"}, nullValues = "NUL")
        @DisplayName("exige le nom du représentant")
        void exigeLeNom(String nom) {
            assertThatThrownBy(() -> Representation.designer(UUID.randomUUID(), designation(nom,
                    new Representation.Titre(PROCHE, Optional.empty(), AUJOURDHUI.plusMonths(1))),
                    Representation.Lien.parInvitation(INVITATION), GESTE))
                    .isInstanceOf(NomDuRepresentantInvalide.class);
        }

        @Test
        @DisplayName("borne le nom à 128 caractères")
        void borneLeNom() {
            assertThatThrownBy(() -> Representation.designer(UUID.randomUUID(), designation("x".repeat(129),
                    new Representation.Titre(PROCHE, Optional.empty(), AUJOURDHUI.plusMonths(1))),
                    Representation.Lien.parInvitation(INVITATION), GESTE))
                    .isInstanceOf(NomDuRepresentantInvalide.class);
        }

        @ParameterizedTest(name = "échéance à {0} jours : refusée")
        @CsvSource({"0", "-1", "1830"})
        @DisplayName("exige une échéance après aujourd'hui et au plus 60 mois plus tard")
        void bornesDeLEcheance(int jours) {
            assertThatThrownBy(() -> Representation.designer(UUID.randomUUID(), designation("Paul Roy",
                    new Representation.Titre(PROCHE, Optional.empty(), AUJOURDHUI.plusDays(jours))),
                    Representation.Lien.parInvitation(INVITATION), GESTE))
                    .isInstanceOf(EcheanceDeRevueInvalide.class);
        }

        @Test
        @DisplayName("exige une échéance")
        void exigeUneEcheance() {
            assertThatThrownBy(() -> Representation.designer(UUID.randomUUID(), designation("Paul Roy",
                    new Representation.Titre(PROCHE, Optional.empty(), null)),
                    Representation.Lien.parInvitation(INVITATION), GESTE))
                    .isInstanceOf(EcheanceDeRevueInvalide.class);
        }
    }

    @Nested
    @DisplayName("L'activation de l'invitation")
    class LActivation {

        @Test
        @DisplayName("lie le compte ouvert et le consentement né avec lui")
        void lie() {
            Representation representation = parInvitation();
            assertThat(representation.etatLe(AUJOURDHUI, 30)).isEqualTo(EtatDeLaRepresentation.EN_ATTENTE_DE_L_ACTIVATION);

            representation.lier("u7kq-3mpx-9w", CONSENTEMENT);

            assertThat(representation.lien()).isEqualTo(new Representation.Lien(Optional.of("u7kq-3mpx-9w"),
                    Optional.of(CONSENTEMENT), Optional.of(INVITATION)));
            assertThat(representation.etatLe(AUJOURDHUI, 30)).isEqualTo(EtatDeLaRepresentation.EN_VIGUEUR);
        }

        @Test
        @DisplayName("ne lie pas une représentation désignée par compte")
        void pasParCompte() {
            assertThatThrownBy(() -> parCompte().lier("autre", CONSENTEMENT))
                    .isInstanceOf(RepresentationSansInvitationEnAttente.class);
        }

        @Test
        @DisplayName("ne lie pas deux fois")
        void pasDeuxFois() {
            Representation representation = parInvitation();
            representation.lier("u7kq-3mpx-9w", CONSENTEMENT);

            assertThatThrownBy(() -> representation.lier("autre", CONSENTEMENT))
                    .isInstanceOf(RepresentationSansInvitationEnAttente.class);
        }

        @Test
        @DisplayName("ne lie pas une représentation terminée")
        void pasTerminee() {
            Representation representation = parInvitation();
            representation.terminer(MotifDeFinDeRepresentation.RETRAIT_PAR_L_EQUIPE, GESTE);

            assertThatThrownBy(() -> representation.lier("u7kq-3mpx-9w", CONSENTEMENT))
                    .isInstanceOf(RepresentationSansInvitationEnAttente.class);
        }
    }

    @Nested
    @DisplayName("L'état au fil des jours")
    class LEtat {

        @ParameterizedTest(name = "{0} jours avant l'échéance : {1}")
        @CsvSource({"31, EN_VIGUEUR", "30, A_REVISER", "0, A_REVISER", "-1, REVUE_ECHUE"})
        @DisplayName("passe à réviser dans le préavis, puis échue le lendemain de l'échéance")
        void etat(int joursAvant, EtatDeLaRepresentation attendu) {
            Representation representation = parCompte();
            LocalDate jour = representation.echeanceDeRevue().minusDays(joursAvant);

            assertThat(representation.etatLe(jour, 30)).isEqualTo(attendu);
        }

        @Test
        @DisplayName("est terminée une fois la fin posée")
        void terminee() {
            Representation representation = parCompte();
            representation.terminer(MotifDeFinDeRepresentation.ECHEANCE_DE_REVUE_DEPASSEE, GESTE);

            assertThat(representation.etatLe(AUJOURDHUI, 30)).isEqualTo(EtatDeLaRepresentation.TERMINEE);
            assertThat(representation.estEnVigueur()).isFalse();
            assertThat(representation.fin()).contains(new Representation.Fin(
                    MotifDeFinDeRepresentation.ECHEANCE_DE_REVUE_DEPASSEE, GESTE));
        }
    }

    @Nested
    @DisplayName("La revue et la fin")
    class LaRevue {

        @Test
        @DisplayName("remplace la qualité, la pièce et l'échéance, et efface l'avis de revue")
        void revise() {
            Representation representation = parCompte();
            representation.noterLAvisDeRevue(GESTE.le());
            GesteDuPersonnel revue = new GesteDuPersonnel("inf.marc", GESTE.le().plusSeconds(60), AUJOURDHUI);

            representation.reviser(new Representation.Titre(PROCHE, Optional.empty(), AUJOURDHUI.plusMonths(24)),
                    revue);

            assertThat(representation.qualite()).isEqualTo(PROCHE.valeur());
            assertThat(representation.piece()).isEmpty();
            assertThat(representation.echeanceDeRevue()).isEqualTo(AUJOURDHUI.plusMonths(24));
            assertThat(representation.derniereRevue()).contains(revue);
            assertThat(representation.avis().revueLe()).isEmpty();
        }

        @Test
        @DisplayName("refuse une échéance passée à la revue")
        void echeancePasseeALaRevue() {
            Representation representation = parCompte();

            assertThatThrownBy(() -> representation.reviser(new Representation.Titre(PROCHE, Optional.empty(),
                    AUJOURDHUI), GESTE)).isInstanceOf(EcheanceDeRevueInvalide.class);
        }

        @Test
        @DisplayName("ne révise ni ne termine une représentation terminée")
        void terminee() {
            Representation representation = parCompte();
            representation.terminer(MotifDeFinDeRepresentation.RETRAIT_PAR_L_EQUIPE, GESTE);

            assertThatThrownBy(() -> representation.reviser(new Representation.Titre(PROCHE, Optional.empty(),
                    AUJOURDHUI.plusMonths(1)), GESTE)).isInstanceOf(RepresentationTerminee.class);
            assertThatThrownBy(() -> representation.terminer(MotifDeFinDeRepresentation.SEUIL_D_AGE_ATTEINT, GESTE))
                    .isInstanceOf(RepresentationTerminee.class);
        }

        @Test
        @DisplayName("retient les avis donnés à l'équipe")
        void avis() {
            Representation representation = parCompte();
            representation.noterLAvisDeRevue(GESTE.le());
            representation.noterLAvisDeSeuil(GESTE.le().plusSeconds(1));

            assertThat(representation.avis()).isEqualTo(new Representation.Avis(Optional.of(GESTE.le()),
                    Optional.of(GESTE.le().plusSeconds(1))));
        }
    }

    @Test
    @DisplayName("se reconstitue telle qu'elle a été retenue")
    void reconstitution() {
        Representation.Suite suite = new Representation.Suite(GESTE, Optional.of(GESTE),
                new Representation.Avis(Optional.of(GESTE.le()), Optional.empty()),
                Optional.of(new Representation.Fin(MotifDeFinDeRepresentation.RETRAIT_PAR_L_EQUIPE, GESTE)));
        Representation representation = Representation.reconstituer(INVITATION,
                new Representation.Ouverture(USAGER, ICI, "Paul Roy"), new Representation.Etat(
                        new Representation.TitreRetenu(TUTEUR.valeur(), Optional.of(JUGEMENT),
                                AUJOURDHUI.plusMonths(3)), Representation.Lien.parCompte("paul.roy", CONSENTEMENT), suite));

        assertThat(representation.derniereRevue()).contains(GESTE);
        assertThat(representation.avis().revueLe()).contains(GESTE.le());
        assertThat(representation.estEnVigueur()).isFalse();
    }

    @Nested
    @DisplayName("La qualité, la pièce et la politique")
    class LesValeurs {

        private ValeurDeReferentiel valeur(Map<String, String> attributs) {
            return new ValeurDeReferentiel(new IdentifiantValeur(new UUID(0x646, 7)), ICI,
                    QualiteDeRepresentation.REFERENTIEL, "TUTEUR", Libelles.francais("Tuteur"), 0, true, null,
                    new TreeMap<>(attributs), null);
        }

        @Test
        @DisplayName("une qualité sans attribut exige sa pièce et ne tient pas à la minorité")
        void qualiteParDefaut() {
            QualiteDeRepresentation qualite = QualiteDeRepresentation.de(valeur(Map.of()));

            assertThat(qualite.exigeUnePiece()).isTrue();
            assertThat(qualite.lieeALaMinorite()).isFalse();
        }

        @Test
        @DisplayName("une qualité lit ses deux attributs, jamais son code")
        void qualiteParAttributs() {
            QualiteDeRepresentation qualite = QualiteDeRepresentation.de(valeur(Map.of(
                    QualiteDeRepresentation.EXIGE_UNE_PIECE, "false", QualiteDeRepresentation.LIEE_A_LA_MINORITE,
                    "true")));

            assertThat(qualite.exigeUnePiece()).isFalse();
            assertThat(qualite.lieeALaMinorite()).isTrue();
            assertThatThrownBy(() -> new QualiteDeRepresentation(null, true, true))
                    .isInstanceOf(NullPointerException.class);
        }

        @ParameterizedTest(name = "nature « {0} », référence « {1} » : refusée")
        @CsvSource(value = {"NUL, 123", "Jugement, NUL", "' ', 123", "Jugement, ' '"}, nullValues = "NUL")
        @DisplayName("une pièce porte sa nature et sa référence")
        void pieceIncomplete(String nature, String reference) {
            assertThatThrownBy(() -> new PieceJustificative(nature, reference))
                    .isInstanceOf(PieceJustificativeInvalide.class);
        }

        @Test
        @DisplayName("une pièce se borne à 200 caractères et s'épure")
        void pieceBornee() {
            assertThatThrownBy(() -> new PieceJustificative("x".repeat(201), "1"))
                    .isInstanceOf(PieceJustificativeInvalide.class);
            assertThatThrownBy(() -> new PieceJustificative("x", "1".repeat(201)))
                    .isInstanceOf(PieceJustificativeInvalide.class);
            assertThat(new PieceJustificative(" Mandat ", " M-1 ")).isEqualTo(new PieceJustificative("Mandat", "M-1"));
        }

        @Test
        @DisplayName("la politique par défaut : 14 ans, 12 mois, 30 jours, accès du parent maintenu, retrait à l'échéance")
        void politiqueParDefaut() {
            PolitiqueDeRepresentation politique = PolitiqueDeRepresentation.parDefaut();

            assertThat(politique.seuil()).isEqualTo(SeuilDAge.parDefaut());
            assertThat(politique.echeanceProposee(AUJOURDHUI)).isEqualTo(AUJOURDHUI.plusMonths(12));
            assertThat(politique.preavisDeRevueEnJours()).isEqualTo(30);
            assertThat(politique.accesDuParentApresLeSeuil()).isTrue();
            assertThat(politique.retraitALEcheance()).isTrue();
        }

        @ParameterizedTest(name = "{0} mois, {1} jours : refusée")
        @CsvSource({"0, 30", "61, 30", "12, 0", "12, 181"})
        @DisplayName("la politique borne le délai et le préavis")
        void politiqueBornee(int mois, int jours) {
            assertThatThrownBy(() -> new PolitiqueDeRepresentation(SeuilDAge.parDefaut(), mois, jours, true, true))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("la politique accepte ses bornes et exige son seuil")
        void politiqueAuxBornes() {
            assertThat(new PolitiqueDeRepresentation(SeuilDAge.parDefaut(), 1, 1, false, false).delaiDeRevueEnMois())
                    .isEqualTo(1);
            assertThat(new PolitiqueDeRepresentation(SeuilDAge.parDefaut(), 60, 180, false, false)
                    .preavisDeRevueEnJours()).isEqualTo(180);
            assertThatThrownBy(() -> new PolitiqueDeRepresentation(null, 12, 30, true, true))
                    .isInstanceOf(NullPointerException.class);
        }
    }
}
