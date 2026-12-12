package ca.vinaitsolution.telesoin.domain.partenaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Critère 8.3 (ADR-0141) : les règles et accès propres à chaque type de prestataire, fermées par défaut. */
@DisplayName("Règles par type de prestataire (critère 8.3)")
class ReglesDuTypeDePartenaireTest {

    private static final SecondFacteurExige TOTP = SecondFacteurExige.APPLICATION_D_AUTHENTIFICATION;
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final IdentifiantValeur EESAD = new IdentifiantValeur(new UUID(141, 1));
    private static final IdentifiantValeur ORDONNANCE = new IdentifiantValeur(new UUID(141, 2));
    private static final IdentifiantValeur PHOTO = new IdentifiantValeur(new UUID(141, 3));
    /** Un mardi, 10 h 30, à l'heure de l'établissement. */
    private static final LocalDateTime MARDI_MATIN = LocalDateTime.of(2027, 3, 9, 10, 30, 42);
    private static final Instant CONFIE = Instant.parse("2027-03-01T12:00:00Z");
    private static final PlageDAcces SEMAINE = new PlageDAcces(EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
            LocalTime.of(8, 0), LocalTime.of(17, 59));

    private static ReglesDuTypeDePartenaire ouvertes() {
        return new ReglesDuTypeDePartenaire(EnumSet.of(FonctionDuPortail.ORIENTATIONS, FonctionDuPortail.MESSAGES),
                EnumSet.of(RenseignementDuDossier.NOM_DE_L_USAGER), Set.of(ORDONNANCE), Set.of(PHOTO), Optional.of(30),
                TOTP, List.of(SEMAINE), Optional.of(2), false);
    }

    @Nested
    @DisplayName("refus par défaut")
    class ParDefaut {

        @Test
        @DisplayName("les règles fermées n'ouvrent ni portail, ni pièce, ni renseignement, ni compte")
        void fermees() {
            ReglesDuTypeDePartenaire fermees = ReglesDuTypeDePartenaire.fermees();

            assertThat(fermees.ouvreLePortail()).isFalse();
            assertThat(EnumSet.allOf(FonctionDuPortail.class)).noneMatch(fermees::ouvre);
            assertThat(EnumSet.allOf(RenseignementDuDossier.class)).noneMatch(fermees::montre);
            assertThat(fermees.pieceVisible(ORDONNANCE)).isFalse();
            assertThat(fermees.pieceDeposable(ORDONNANCE)).isFalse();
            assertThat(fermees.secondFacteur()).isEqualTo(TOTP);
            assertThat(fermees.approbationDesServicesDeclares()).isTrue();
            assertThatThrownBy(() -> fermees.exigerUnCompteDePlus(0)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("nombre maximal de comptes de son type (0)");
            assertThatThrownBy(() -> fermees.exigerLesConditionsDAcces(MARDI_MATIN, true))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("à cette heure");
        }

        @Test
        @DisplayName("ce qui n'est pas donné est vide, jamais nul")
        void vides() {
            ReglesDuTypeDePartenaire vides = new ReglesDuTypeDePartenaire(null, null, null, null, null, null, null,
                    null, false);

            assertThat(vides.fonctions()).isEmpty();
            assertThat(vides.renseignements()).isEmpty();
            assertThat(vides.piecesVisibles()).isEmpty();
            assertThat(vides.piecesDeposables()).isEmpty();
            assertThat(vides.plages()).isEmpty();
            assertThat(vides.dureeMaximaleDuMandat()).isEmpty();
            assertThat(vides.comptesMaximum()).isEmpty();
            assertThat(new ReglesDuTypeDePartenaire(Set.of(), Set.of(), Set.of(), Set.of(), Optional.empty(),
                    TOTP, List.of(), Optional.empty(), false))
                    .isEqualTo(vides);
        }
    }

    @Nested
    @DisplayName("fonctions et renseignements")
    class Ouvertures {

        @Test
        @DisplayName("seules les fonctions nommées s'ouvrent; les autres sont refusées en le disant")
        void fonctions() {
            ReglesDuTypeDePartenaire regles = ouvertes();

            assertThat(regles.ouvreLePortail()).isTrue();
            assertThat(regles.ouvre(FonctionDuPortail.MESSAGES)).isTrue();
            assertThatCode(() -> regles.exigerLaFonction(FonctionDuPortail.ORIENTATIONS)).doesNotThrowAnyException();
            assertThatThrownBy(() -> regles.exigerLaFonction(FonctionDuPortail.DEPOT_DE_PIECES))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("DEPOT_DE_PIECES")
                    .hasMessageContaining("n'est pas ouverte à votre type");
        }

        @Test
        @DisplayName("seuls les renseignements et catégories nommés se montrent")
        void minimumNecessaire() {
            ReglesDuTypeDePartenaire regles = ouvertes();

            assertThat(regles.montre(RenseignementDuDossier.NOM_DE_L_USAGER)).isTrue();
            assertThat(regles.montre(RenseignementDuDossier.OBJET_DE_LA_DEMANDE)).isFalse();
            assertThat(regles.pieceVisible(ORDONNANCE)).isTrue();
            assertThat(regles.pieceVisible(PHOTO)).isFalse();
            assertThat(regles.pieceDeposable(PHOTO)).isTrue();
            assertThatCode(() -> regles.exigerVisible(ORDONNANCE)).doesNotThrowAnyException();
            assertThatThrownBy(() -> regles.exigerVisible(PHOTO)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("ne s'ouvrent pas à ce type");
            assertThatCode(() -> regles.exigerDeposable(PHOTO)).doesNotThrowAnyException();
            assertThatThrownBy(() -> regles.exigerDeposable(ORDONNANCE)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("n'est pas admise pour les pièces déposées");
        }

        @Test
        @DisplayName("les ensembles reçus sont copiés : les changer après coup ne change pas les règles")
        void immuables() {
            Set<FonctionDuPortail> fonctions = EnumSet.of(FonctionDuPortail.MESSAGES);
            List<PlageDAcces> plages = new ArrayList<>(List.of(SEMAINE));
            ReglesDuTypeDePartenaire regles = new ReglesDuTypeDePartenaire(fonctions, Set.of(), Set.of(), Set.of(),
                    Optional.empty(), TOTP, plages, Optional.empty(), true);

            fonctions.add(FonctionDuPortail.DEPOT_DE_PIECES);
            plages.clear();

            assertThat(regles.fonctions()).containsExactly(FonctionDuPortail.MESSAGES);
            assertThat(regles.plages()).containsExactly(SEMAINE);
        }
    }

    @Nested
    @DisplayName("conditions d'accès")
    class Conditions {

        @Test
        @DisplayName("US-624 : sans second facteur actif, le portail est fermé quel que soit le type; actif, il s'ouvre")
        void secondFacteur() {
            ReglesDuTypeDePartenaire regles = ouvertes();

            assertThatThrownBy(() -> regles.exigerLesConditionsDAcces(MARDI_MATIN, false))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("Tout compte de partenaire exige un second "
                            + "facteur");
            assertThatCode(() -> regles.exigerLesConditionsDAcces(MARDI_MATIN, true)).doesNotThrowAnyException();
            assertThat(regles.accesPermis(MARDI_MATIN, false)).isFalse();
            assertThat(regles.accesPermis(MARDI_MATIN, true)).isTrue();
            assertThat(regles.accesPermis(MARDI_MATIN.plusDays(4), true)).as("samedi").isFalse();
        }

        @Test
        @DisplayName("US-624 : le second facteur se règle, il ne s'écarte pas — sans valeur, c'est celui de la plateforme")
        void secondFacteurJamaisAucun() {
            assertThat(SecondFacteurExige.values()).containsExactly(SecondFacteurExige.APPLICATION_D_AUTHENTIFICATION);
            assertThat(SecondFacteurExige.parDefaut()).isEqualTo(TOTP);
            assertThat(new ReglesDuTypeDePartenaire(null, null, null, null, null, null, null, null, false)
                    .secondFacteur()).isEqualTo(TOTP);
        }

        @Test
        @DisplayName("hors de toute plage, le portail est fermé; les bornes de la plage sont comprises")
        void plages() {
            ReglesDuTypeDePartenaire regles = ouvertes();

            assertThatThrownBy(() -> regles.exigerLesConditionsDAcces(MARDI_MATIN.withHour(7).withMinute(59), true))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("à cette heure");
            assertThatThrownBy(() -> regles.exigerLesConditionsDAcces(MARDI_MATIN.withHour(18).withMinute(0), true))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> regles.exigerLesConditionsDAcces(MARDI_MATIN.plusDays(4), true))
                    .as("samedi").isInstanceOf(AccesRefuse.class);
            assertThatCode(() -> regles.exigerLesConditionsDAcces(MARDI_MATIN.withHour(8).withMinute(0), true))
                    .doesNotThrowAnyException();
            assertThatCode(() -> regles.exigerLesConditionsDAcces(MARDI_MATIN.withHour(17).withMinute(59)
                    .withSecond(59), true)).doesNotThrowAnyException();
        }

        @Test
        @DisplayName("un mandat au-delà de la durée maximale du type est refusé; sans limite, il ne l'est jamais")
        void dureeDuMandat() {
            ReglesDuTypeDePartenaire regles = ouvertes();
            Instant trentiemeJour = CONFIE.plus(java.time.Duration.ofDays(30));

            assertThat(regles.mandatDansLaDuree(CONFIE, trentiemeJour.minusSeconds(1))).isTrue();
            assertThat(regles.mandatDansLaDuree(CONFIE, trentiemeJour)).isFalse();
            assertThatCode(() -> regles.exigerLeMandatDansLaDuree(CONFIE, CONFIE)).doesNotThrowAnyException();
            assertThatThrownBy(() -> regles.exigerLeMandatDansLaDuree(CONFIE, trentiemeJour))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("(30 jours)");
            assertThat(ReglesDuTypeDePartenaire.fermees().mandatDansLaDuree(CONFIE, CONFIE.plusSeconds(1L << 40)))
                    .isTrue();
        }

        @Test
        @DisplayName("le nombre maximal de comptes s'applique au compte de trop; sans limite, jamais")
        void comptes() {
            ReglesDuTypeDePartenaire regles = ouvertes();

            assertThatCode(() -> regles.exigerUnCompteDePlus(1)).doesNotThrowAnyException();
            assertThatThrownBy(() -> regles.exigerUnCompteDePlus(2)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("(2)");
            assertThatCode(() -> new ReglesDuTypeDePartenaire(null, null, null, null, null, TOTP, null,
                    Optional.empty(), true).exigerUnCompteDePlus(9_999)).doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("bornes")
    class Bornes {

        @Test
        @DisplayName("refuse une durée, un nombre de comptes ou un nombre de plages hors bornes")
        void horsBornes() {
            assertThatThrownBy(() -> avecDuree(0)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("de 1 à 3650 jours");
            assertThatThrownBy(() -> avecDuree(3651)).isInstanceOf(RegleMetierViolee.class);
            assertThat(avecDuree(1).dureeMaximaleDuMandat()).contains(1);
            assertThat(avecDuree(3650).dureeMaximaleDuMandat()).contains(3650);
            assertThatThrownBy(() -> avecComptes(-1)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("de 0 à 10000");
            assertThatThrownBy(() -> avecComptes(10_001)).isInstanceOf(RegleMetierViolee.class);
            assertThat(avecComptes(10_000).comptesMaximum()).contains(10_000);
            assertThatThrownBy(() -> new ReglesDuTypeDePartenaire(null, null, null, null, null, TOTP,
                    Collections.nCopies(29, SEMAINE), null, false)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("au plus 28 plages");
            assertThat(new ReglesDuTypeDePartenaire(null, null, null, null, null, TOTP,
                    Collections.nCopies(28, SEMAINE), null, false).plages()).hasSize(28);
        }

        private static ReglesDuTypeDePartenaire avecDuree(int jours) {
            return new ReglesDuTypeDePartenaire(null, null, null, null, Optional.of(jours), TOTP, null, null,
                    false);
        }

        private static ReglesDuTypeDePartenaire avecComptes(int comptes) {
            return new ReglesDuTypeDePartenaire(null, null, null, null, null, TOTP, null,
                    Optional.of(comptes), false);
        }
    }

    @Nested
    @DisplayName("plages d'accès")
    class Plages {

        @Test
        @DisplayName("une plage nomme ses jours et finit après son début; les secondes sont ignorées")
        void plage() {
            PlageDAcces plage = new PlageDAcces(EnumSet.of(DayOfWeek.MONDAY), LocalTime.of(9, 0, 30),
                    LocalTime.of(9, 0, 59));

            assertThat(plage.debut()).isEqualTo(LocalTime.of(9, 0));
            assertThat(plage.fin()).isEqualTo(LocalTime.of(9, 0));
            assertThat(plage.couvre(LocalDateTime.of(2027, 3, 8, 9, 0, 45))).isTrue();
            assertThat(plage.couvre(LocalDateTime.of(2027, 3, 8, 9, 1))).isFalse();
            assertThatThrownBy(() -> new PlageDAcces(Set.of(), LocalTime.NOON, LocalTime.NOON))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("nomme ses jours");
            assertThatThrownBy(() -> new PlageDAcces(null, LocalTime.NOON, LocalTime.NOON))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PlageDAcces(Set.of(DayOfWeek.MONDAY), null, LocalTime.NOON))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PlageDAcces(Set.of(DayOfWeek.MONDAY), LocalTime.NOON, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PlageDAcces(Set.of(DayOfWeek.MONDAY), LocalTime.NOON,
                    LocalTime.of(11, 59))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("finit après");
        }
    }

    @Nested
    @DisplayName("versions")
    class Versions {

        private final VersionDesReglesDuType.Signature signature = new VersionDesReglesDuType.Signature("admin",
                CONFIE, "  Entente 2027  ");

        @Test
        @DisplayName("la première version porte le numéro 1; la suivante, le suivant, si elle change les règles")
        void suivante() {
            VersionDesReglesDuType premiere = VersionDesReglesDuType.premiere(ICI, EESAD,
                    ReglesDuTypeDePartenaire.fermees(), signature);
            VersionDesReglesDuType deuxieme = premiere.suivante(ouvertes(), signature);

            assertThat(premiere.numero()).isEqualTo(1);
            assertThat(premiere.signature().motif()).isEqualTo("Entente 2027");
            assertThat(deuxieme.numero()).isEqualTo(2);
            assertThat(deuxieme.regles()).isEqualTo(ouvertes());
            assertThat(deuxieme.type()).isEqualTo(EESAD);
            assertThat(deuxieme.etablissement()).isEqualTo(ICI);
            assertThatThrownBy(() -> deuxieme.suivante(ouvertes(), signature)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("aucune version n'est publiée");
        }

        @Test
        @DisplayName("une version est signée, datée, motivée et numérotée depuis 1")
        void invalides() {
            ReglesDuTypeDePartenaire regles = ReglesDuTypeDePartenaire.fermees();

            assertThatThrownBy(() -> new VersionDesReglesDuType(ICI, EESAD, 0, regles, signature))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("à partir de 1");
            assertThatThrownBy(() -> new VersionDesReglesDuType.Signature("admin", CONFIE, " "))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("pourquoi");
            assertThatThrownBy(() -> new VersionDesReglesDuType.Signature(" ", CONFIE, "motif"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VersionDesReglesDuType.Signature(null, CONFIE, "motif"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VersionDesReglesDuType.Signature("admin", null, "motif"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new VersionDesReglesDuType.Signature("admin", CONFIE, "x".repeat(501)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("500 caractères");
            assertThatThrownBy(() -> new VersionDesReglesDuType(null, EESAD, 1, regles, signature))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new VersionDesReglesDuType(ICI, null, 1, regles, signature))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new VersionDesReglesDuType(ICI, EESAD, 1, null, signature))
                    .isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> new VersionDesReglesDuType(ICI, EESAD, 1, regles, null))
                    .isInstanceOf(NullPointerException.class);
        }
    }
}
