package ca.vinaitsolution.telesoin.domain.sante;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.sante.AdministrationDeMedicament.Consignation;
import ca.vinaitsolution.telesoin.domain.sante.AdministrationDeMedicament.Geste;
import ca.vinaitsolution.telesoin.domain.sante.AdministrationDeMedicament.Visee;
import ca.vinaitsolution.telesoin.domain.sante.HistoriqueDesAdministrations.Etat;
import java.lang.reflect.RecordComponent;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Administration d'un médicament consignée (addenda 1, Q40; ADR-0176)")
class AdministrationDeMedicamentTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantUsager RITA = new IdentifiantUsager(new UUID(561, 1));
    private static final UUID METOPROLOL = new UUID(561, 2);
    private static final UUID FUROSEMIDE = new UUID(561, 3);
    private static final IdentifiantValeur ORALE = new IdentifiantValeur(new UUID(561, 4));
    private static final Instant MAINTENANT = Instant.parse("2026-12-01T14:00:00Z");
    private static final Instant HUIT_HEURES = Instant.parse("2026-12-01T13:00:00Z");
    private static final Consignation PAR_ANNIE = new Consignation("inf.annie", MAINTENANT);

    private static long rang = 100;

    private static UUID nouvel() {
        return new UUID(561, ++rang);
    }

    private static Geste prevue() {
        return new Geste(IssueDAdministration.PREVUE, Optional.of(HUIT_HEURES), Optional.empty(),
                Optional.of("1 comprimé de 50 mg"), ORALE, Optional.empty());
    }

    private static Geste donnee() {
        return new Geste(IssueDAdministration.DONNEE, Optional.empty(), Optional.of(HUIT_HEURES),
                Optional.of("1 comprimé de 50 mg"), ORALE, Optional.empty());
    }

    private static Geste nonDonnee() {
        return new Geste(IssueDAdministration.NON_DONNEE, Optional.of(HUIT_HEURES), Optional.empty(),
                Optional.empty(), ORALE, Optional.of("Refus : nausées"));
    }

    private static AdministrationDeMedicament administration(UUID medicament, Geste geste, UUID realise,
                                                             AddendumDeCorrection addendum) {
        return new AdministrationDeMedicament(nouvel(), new Visee(RITA, ICI, medicament), geste, PAR_ANNIE,
                Optional.ofNullable(realise), Optional.ofNullable(addendum));
    }

    private static void refus(Runnable geste, String message) {
        assertThatThrownBy(geste::run).isInstanceOf(RegleMetierViolee.class).hasMessage(message);
    }

    @Nested
    @DisplayName("Ce que chaque issue exige")
    class Issues {

        @Test
        @DisplayName("une prise prévue dit l'heure et la dose, sans heure d'administration ni motif")
        void prevision() {
            Geste geste = prevue();
            assertThat(geste.issue().estUnActe()).isFalse();
            assertThat(geste.dose()).contains("1 comprimé de 50 mg");
            String message = "Une prise prévue dit à quelle heure et quelle dose; elle n'a ni heure d'administration "
                    + "ni motif.";
            refus(() -> new Geste(IssueDAdministration.PREVUE, Optional.empty(), Optional.empty(),
                    Optional.of("1"), ORALE, Optional.empty()), message);
            refus(() -> new Geste(IssueDAdministration.PREVUE, Optional.of(HUIT_HEURES), Optional.empty(),
                    Optional.of("  "), ORALE, Optional.empty()), message);
            refus(() -> new Geste(IssueDAdministration.PREVUE, Optional.of(HUIT_HEURES), Optional.of(HUIT_HEURES),
                    Optional.of("1"), ORALE, Optional.empty()), message);
            refus(() -> new Geste(IssueDAdministration.PREVUE, Optional.of(HUIT_HEURES), Optional.empty(),
                    Optional.of("1"), ORALE, Optional.of("motif")), message);
        }

        @Test
        @DisplayName("une prise donnée dit l'heure et la dose, sans motif")
        void don() {
            assertThat(donnee().issue().estUnActe()).isTrue();
            String message = "Une prise donnée dit à quelle heure et quelle dose ont été administrées.";
            refus(() -> new Geste(IssueDAdministration.DONNEE, Optional.empty(), Optional.empty(),
                    Optional.of("1"), ORALE, Optional.empty()), message);
            refus(() -> new Geste(IssueDAdministration.DONNEE, null, Optional.of(HUIT_HEURES),
                    null, ORALE, null), message);
            refus(() -> new Geste(IssueDAdministration.DONNEE, Optional.empty(), Optional.of(HUIT_HEURES),
                    Optional.of("1"), ORALE, Optional.of("motif")), message);
        }

        @Test
        @DisplayName("une prise non donnée dit pourquoi, sans heure d'administration")
        void nonDon() {
            assertThat(nonDonnee().motif()).contains("Refus : nausées");
            String message = "Une prise non donnée dit pourquoi; elle n'a pas d'heure d'administration.";
            refus(() -> new Geste(IssueDAdministration.NON_DONNEE, Optional.empty(), Optional.empty(),
                    Optional.empty(), ORALE, Optional.of(" ")), message);
            refus(() -> new Geste(IssueDAdministration.NON_DONNEE, Optional.empty(), Optional.of(HUIT_HEURES),
                    Optional.empty(), ORALE, Optional.of("Absente")), message);
        }

        @Test
        @DisplayName("l'issue et la voie sont obligatoires; dose et motif sont bornés")
        void bornes() {
            String issueEtVoie = "Une administration dit si elle est prévue, donnée ou non donnée, et par quelle voie.";
            refus(() -> new Geste(null, Optional.empty(), Optional.empty(), Optional.empty(), ORALE,
                    Optional.empty()), issueEtVoie);
            refus(() -> new Geste(IssueDAdministration.DONNEE, Optional.empty(), Optional.of(HUIT_HEURES),
                    Optional.of("1"), null, Optional.empty()), issueEtVoie);
            refus(() -> new Geste(IssueDAdministration.DONNEE, Optional.empty(), Optional.of(HUIT_HEURES),
                    Optional.of("x".repeat(121)), ORALE, Optional.empty()), "La dose tient en 120 caractères.");
            refus(() -> new Geste(IssueDAdministration.NON_DONNEE, Optional.empty(), Optional.empty(),
                    Optional.empty(), ORALE, Optional.of("x".repeat(501))),
                    "Le motif de non-administration tient en 500 caractères.");
        }
    }

    @Nested
    @DisplayName("L'administration consignée")
    class Consignee {

        @Test
        @DisplayName("nomme son usager, son médicament et l'intervenant qui la consigne")
        void imputable() {
            String nomme = "Une administration nomme son usager, son établissement et le médicament du profil.";
            refus(() -> new Visee(null, ICI, METOPROLOL), nomme);
            refus(() -> new Visee(RITA, null, METOPROLOL), nomme);
            refus(() -> new Visee(RITA, ICI, null), nomme);
            refus(() -> new AdministrationDeMedicament(null, new Visee(RITA, ICI, METOPROLOL), donnee(), PAR_ANNIE,
                    null, null), nomme);
            refus(() -> new AdministrationDeMedicament(nouvel(), null, donnee(), PAR_ANNIE, null, null), nomme);
            refus(() -> new AdministrationDeMedicament(nouvel(), new Visee(RITA, ICI, METOPROLOL), null, PAR_ANNIE,
                    null, null), nomme);
            refus(() -> new AdministrationDeMedicament(nouvel(), new Visee(RITA, ICI, METOPROLOL), donnee(), null,
                    null, null), nomme);
            String imputable = "Une administration nomme l'intervenant qui la consigne, et quand.";
            refus(() -> new Consignation(null, MAINTENANT), imputable);
            refus(() -> new Consignation(" ", MAINTENANT), imputable);
            refus(() -> new Consignation("x".repeat(129), MAINTENANT), imputable);
            refus(() -> new Consignation("inf.annie", null), imputable);
        }

        @Test
        @DisplayName("des facultatifs absents se lisent vides")
        void facultatifsAbsents() {
            Geste nonDonnee = new Geste(IssueDAdministration.NON_DONNEE, null, null, null, ORALE,
                    Optional.of("Absente"));
            assertThat(nonDonnee.prevueA()).isEmpty();
            assertThat(nonDonnee.administreeA()).isEmpty();
            assertThat(nonDonnee.dose()).isEmpty();
            AdministrationDeMedicament lue = new AdministrationDeMedicament(nouvel(), new Visee(RITA, ICI, METOPROLOL),
                    nonDonnee, PAR_ANNIE, null, null);
            assertThat(lue.realise()).isEmpty();
            assertThat(lue.addendum()).isEmpty();
        }

        @Test
        @DisplayName("ne se consigne pas avant le geste; se situe à l'heure du geste, prévue, ou de la consignation")
        void moment() {
            refus(() -> administration(METOPROLOL, new Geste(IssueDAdministration.DONNEE, Optional.empty(),
                    Optional.of(MAINTENANT.plusSeconds(60)), Optional.of("1"), ORALE, Optional.empty()), null, null),
                    "On ne consigne pas une administration avant de l'avoir faite.");
            assertThat(administration(METOPROLOL, donnee(), null, null).moment()).isEqualTo(HUIT_HEURES);
            assertThat(administration(METOPROLOL, prevue(), null, null).moment()).isEqualTo(HUIT_HEURES);
            assertThat(administration(METOPROLOL, new Geste(IssueDAdministration.NON_DONNEE, Optional.empty(),
                    Optional.empty(), Optional.empty(), ORALE, Optional.of("Absente")), null, null).moment())
                    .isEqualTo(MAINTENANT);
        }

        @Test
        @DisplayName("seul un acte réalise une prise prévue; rien ne se réalise ni ne se corrige soi-même")
        void liens() {
            refus(() -> administration(METOPROLOL, prevue(), nouvel(), null),
                    "Une prise prévue ne réalise aucune autre prise : seule une prise donnée ou non donnée le fait.");
            UUID meme = nouvel();
            String soiMeme = "Une administration ne se réalise ni ne se corrige elle-même.";
            refus(() -> new AdministrationDeMedicament(meme, new Visee(RITA, ICI, METOPROLOL), donnee(), PAR_ANNIE,
                    Optional.of(meme), Optional.empty()), soiMeme);
            refus(() -> new AdministrationDeMedicament(meme, new Visee(RITA, ICI, METOPROLOL), donnee(), PAR_ANNIE,
                    Optional.empty(), Optional.of(new AddendumDeCorrection(meme, "Erreur"))), soiMeme);
        }

        @Test
        @DisplayName("ne porte aucun champ du circuit pharmaceutique : ni validation, ni préparation, ni distribution")
        void horsDuCircuitPharmaceutique() {
            List<String> champs = Stream.of(AdministrationDeMedicament.class, Visee.class, Geste.class,
                            Consignation.class, AddendumDeCorrection.class)
                    .flatMap(type -> Arrays.stream(type.getRecordComponents())).map(RecordComponent::getName)
                    .map(String::toLowerCase).toList();
            assertThat(champs).isNotEmpty().noneMatch(champ -> champ.contains("valid") || champ.contains("prepar")
                    || champ.contains("distribu") || champ.contains("pharmac") || champ.contains("ordonnance"));
        }
    }

    @Nested
    @DisplayName("Réalisation et addendum")
    class RealisationEtAddendum {

        @Test
        @DisplayName("une administration documente une prise prévue du même médicament")
        void realisation() {
            AdministrationDeMedicament prevue = administration(METOPROLOL, prevue(), null, null);
            administration(METOPROLOL, donnee(), prevue.identifiant(), null).exigerQuElleRealise(prevue);
            String message = "Une administration documente une prise prévue du même médicament.";
            refus(() -> administration(FUROSEMIDE, donnee(), prevue.identifiant(), null).exigerQuElleRealise(prevue),
                    message);
            refus(() -> administration(METOPROLOL, donnee(), nouvel(), null).exigerQuElleRealise(prevue), message);
        }

        @Test
        @DisplayName("un addendum corrige le même médicament et garde sa nature, sans documenter une autre prise")
        void addendum() {
            AdministrationDeMedicament donnee = administration(METOPROLOL, donnee(), null, null);
            administration(METOPROLOL, nonDonnee(), null, new AddendumDeCorrection(donnee.identifiant(),
                    "Prise refusée, consignée donnée par erreur")).exigerQuIlCorrige(donnee);
            String message = "Un addendum corrige le même médicament et garde sa nature : une prise prévue par une "
                    + "prise prévue, un acte par un acte.";
            AddendumDeCorrection erreur = new AddendumDeCorrection(donnee.identifiant(), "Erreur");
            refus(() -> administration(METOPROLOL, prevue(), null, erreur).exigerQuIlCorrige(donnee), message);
            refus(() -> administration(FUROSEMIDE, donnee(), null, erreur).exigerQuIlCorrige(donnee), message);
            refus(() -> administration(METOPROLOL, donnee(), nouvel(), erreur).exigerQuIlCorrige(donnee), message);
            refus(() -> administration(METOPROLOL, donnee(), null, new AddendumDeCorrection(nouvel(), "Erreur"))
                    .exigerQuIlCorrige(donnee), message);
            refus(() -> administration(METOPROLOL, donnee(), null, null).exigerQuIlCorrige(donnee), message);
        }

        @Test
        @DisplayName("un addendum nomme ce qu'il corrige et dit pourquoi")
        void addendumMotive() {
            assertThat(new AddendumDeCorrection(METOPROLOL, "  Erreur de dose ").motif()).isEqualTo("Erreur de dose");
            refus(() -> new AddendumDeCorrection(null, "Erreur"), "Un addendum nomme la consignation qu'il corrige.");
            String motif = "Un addendum dit pourquoi il corrige, en 500 caractères au plus.";
            refus(() -> new AddendumDeCorrection(METOPROLOL, null), motif);
            refus(() -> new AddendumDeCorrection(METOPROLOL, " "), motif);
            refus(() -> new AddendumDeCorrection(METOPROLOL, "x".repeat(501)), motif);
        }
    }

    @Nested
    @DisplayName("L'historique des administrations")
    class Historique {

        @Test
        @DisplayName("une prise prévue est à faire, puis réalisée; un acte fait foi jusqu'à son addendum")
        void etats() {
            AdministrationDeMedicament prevue = administration(METOPROLOL, prevue(), null, null);
            AdministrationDeMedicament donnee = administration(METOPROLOL, donnee(), prevue.identifiant(), null);
            AdministrationDeMedicament addendum = administration(METOPROLOL, nonDonnee(), null,
                    new AddendumDeCorrection(donnee.identifiant(), "Erreur"));
            AdministrationDeMedicament autre = administration(FUROSEMIDE, prevue(), null, null);

            assertThat(HistoriqueDesAdministrations.de(List.of(prevue)).lignes().getFirst().etat())
                    .isEqualTo(Etat.A_FAIRE);
            HistoriqueDesAdministrations historique = HistoriqueDesAdministrations.de(
                    List.of(prevue, donnee, addendum, autre));
            assertThat(historique.lignes()).extracting(ligne -> ligne.administration().identifiant(),
                            HistoriqueDesAdministrations.Ligne::etat)
                    .containsExactlyInAnyOrder(
                            org.assertj.core.groups.Tuple.tuple(prevue.identifiant(), Etat.REALISEE),
                            org.assertj.core.groups.Tuple.tuple(donnee.identifiant(), Etat.CORRIGEE),
                            org.assertj.core.groups.Tuple.tuple(addendum.identifiant(), Etat.CONSIGNEE),
                            org.assertj.core.groups.Tuple.tuple(autre.identifiant(), Etat.A_FAIRE));
            assertThat(historique.lignes().stream().filter(ligne -> ligne.administration().equals(prevue))
                    .findFirst().orElseThrow().realiseePar()).contains(donnee.identifiant());
            assertThat(historique.lignes().stream().filter(ligne -> ligne.administration().equals(donnee))
                    .findFirst().orElseThrow().corrigeePar()).contains(addendum.identifiant());
        }

        @Test
        @DisplayName("la plus récente d'abord : l'heure du geste, puis la consignation")
        void ordre() {
            AdministrationDeMedicament matin = administration(METOPROLOL, donnee(), null, null);
            AdministrationDeMedicament soir = administration(METOPROLOL, new Geste(IssueDAdministration.PREVUE,
                    Optional.of(MAINTENANT.plus(Duration.ofHours(8))), Optional.empty(), Optional.of("1"), ORALE,
                    Optional.empty()), null, null);
            assertThat(HistoriqueDesAdministrations.de(List.of(matin, soir)).lignes())
                    .extracting(HistoriqueDesAdministrations.Ligne::administration).containsExactly(soir, matin);
        }

        @Test
        @DisplayName("ne réalise qu'une prise prévue encore à faire, au dossier")
        void realisable() {
            AdministrationDeMedicament prevue = administration(METOPROLOL, prevue(), null, null);
            AdministrationDeMedicament donnee = administration(METOPROLOL, donnee(), prevue.identifiant(), null);
            assertThat(HistoriqueDesAdministrations.de(List.of(prevue)).exigerRealisable(prevue.identifiant()))
                    .isEqualTo(prevue);
            HistoriqueDesAdministrations historique = HistoriqueDesAdministrations.de(List.of(prevue, donnee));
            String documentee = "Cette prise n'est plus à faire : elle est déjà documentée, ou corrigée.";
            refus(() -> historique.exigerRealisable(prevue.identifiant()), documentee);
            refus(() -> historique.exigerRealisable(donnee.identifiant()), documentee);
            refus(() -> historique.exigerRealisable(nouvel()),
                    "Cette administration n'est pas au dossier de cet usager.");
        }

        @Test
        @DisplayName("ne corrige qu'une fois; une prise réalisée se corrige par l'administration qui la documente")
        void corrigeable() {
            AdministrationDeMedicament prevue = administration(METOPROLOL, prevue(), null, null);
            AdministrationDeMedicament donnee = administration(METOPROLOL, donnee(), prevue.identifiant(), null);
            AdministrationDeMedicament addendum = administration(METOPROLOL, donnee(), null,
                    new AddendumDeCorrection(donnee.identifiant(), "Erreur de dose"));
            HistoriqueDesAdministrations historique = HistoriqueDesAdministrations.de(
                    List.of(prevue, donnee, addendum));
            assertThat(historique.exigerCorrigeable(addendum.identifiant())).isEqualTo(addendum);
            refus(() -> historique.exigerCorrigeable(donnee.identifiant()),
                    "Cette administration est déjà corrigée : corrigez l'addendum le plus récent.");
            refus(() -> historique.exigerCorrigeable(prevue.identifiant()),
                    "Cette prise prévue est déjà documentée : corrigez l'administration qui la documente.");
        }
    }
}
