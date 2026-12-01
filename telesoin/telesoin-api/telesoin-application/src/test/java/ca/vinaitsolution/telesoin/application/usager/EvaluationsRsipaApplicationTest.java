package ca.vinaitsolution.telesoin.application.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.RsipaEnMemoire;
import ca.vinaitsolution.telesoin.application.usager.ConsulterLesEvaluationsRsipa.VueEvaluation;
import ca.vinaitsolution.telesoin.application.usager.GererLeFormatRsipa.CommandeFormat;
import ca.vinaitsolution.telesoin.application.usager.GererLeFormatRsipa.VueFormatRsipa;
import ca.vinaitsolution.telesoin.application.usager.ImporterLesEvaluationsRsipa.CommandeFichier;
import ca.vinaitsolution.telesoin.application.usager.ImporterLesEvaluationsRsipa.CommandeVersement;
import ca.vinaitsolution.telesoin.application.usager.ImporterLesEvaluationsRsipa.DecisionRsipa;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.ChampRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EcritureDesDatesRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EncodageRsipa;
import ca.vinaitsolution.telesoin.domain.usager.IssueRsipa.Nature;
import ca.vinaitsolution.telesoin.domain.usager.MotifRsipa;
import ca.vinaitsolution.telesoin.domain.usager.SeparateurRsipa;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import ca.vinaitsolution.telesoin.domain.usager.UsagerApparie;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Addenda 1, Q13 (ADR-0177) — les évaluations du RSIPA lues d'un fichier CSV : format de l'établissement, essai à
 * blanc ligne par ligne, versement en ajout seul des lignes sûres et des ambiguïtés tranchées, ré-import sans effet,
 * lecture au dossier avec la provenance; sous la permission de l'import, en refus par défaut.
 */
@DisplayName("Évaluations du RSIPA lues d'un fichier CSV (addenda 1, Q13; ADR-0177)")
class EvaluationsRsipaApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEtablissement VOISIN = IdentifiantEtablissement.abitibiTemiscamingue();
    private static final Instant MAINTENANT = Instant.parse("2026-12-01T17:00:00Z");
    private static final CalendrierDesEtablissements CALENDRIER = etablissement -> Clock.fixed(MAINTENANT,
            ZoneOffset.UTC);
    private static final String ENTETE = "NAM;NO_USAGER_RSIPA;NOM;DATE_EVALUATION;PROFIL_ISO_SMAF;SCORE_SMAF;"
            + "TYPE_EVALUATION;NO_EVALUATION;SOMMAIRE_OEMC";
    private static final String SURE = "TREL48031201;R-1001;Tremblay;2026-11-03;7;-38,5;Réévaluation;E-77;Aide au bain";
    private static final String AMBIGUE = "TREL48031201;R-1002;;2026-10-01;9;;;;";
    private static final String REJETEE = "TREL48031201;;;2026-11-03;15;;;;";

    private RsipaEnMemoire.Evaluations evaluations;
    private RsipaEnMemoire.Formats formats;
    private GererLeFormatRsipa format;
    private ImporterLesEvaluationsRsipa importer;
    private ConsulterLesEvaluationsRsipa consulter;
    private IdentifiantUsager louise;
    private IdentifiantUsager marc;

    @BeforeEach
    void preparer() {
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        RsipaEnMemoire.Repertoire repertoire = new RsipaEnMemoire.Repertoire();
        evaluations = new RsipaEnMemoire.Evaluations();
        formats = new RsipaEnMemoire.Formats();
        AtomicLong compteur = new AtomicLong();
        format = new GererLeFormatRsipa(formats, CALENDRIER);
        importer = new ImporterLesEvaluationsRsipa(new ImporterLesEvaluationsRsipa.Sources(formats, evaluations,
                repertoire), CALENDRIER, () -> new UUID(0x557, compteur.incrementAndGet()));
        consulter = new ConsulterLesEvaluationsRsipa(usagers, evaluations);
        louise = inscrire(usagers, repertoire, "TREL48031201", "Tremblay", "Louise", "R-1001");
        marc = inscrire(usagers, repertoire, "GAGM52061505", "Gagnon", "Marc", "R-1002");
    }

    private static IdentifiantUsager inscrire(DepotsEnMemoire.Usagers usagers, RsipaEnMemoire.Repertoire repertoire,
                                              String nam, String nom, String prenom, String rsipa) {
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie(nam), nom, prenom,
                LocalDate.of(1948, 3, 12), null, null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "agent");
        usagers.enregistrer(usager);
        repertoire.inscrire(ICI, new UsagerApparie(usager.identifiant(), nom, prenom, LocalDate.of(1948, 3, 12)),
                usager.nam(), Map.of("RSIPA", rsipa));
        return usager.identifiant();
    }

    private static ContexteAutorisation en(Role role) {
        return new ContexteAutorisation("agent.accueil", ICI, Set.of(), Set.of(role));
    }

    private static byte[] octets(Charset encodage, String... lignes) {
        return String.join("\r\n", lignes).getBytes(encodage);
    }

    private static CommandeFichier fichier(String... lignes) {
        return new CommandeFichier("export-rsipa.csv", octets(StandardCharsets.UTF_8, lignes));
    }

    private static CommandeVersement versement(List<DecisionRsipa> decisions, String... lignes) {
        return new CommandeVersement("export-rsipa.csv", octets(StandardCharsets.UTF_8, lignes), decisions);
    }

    @Nested
    @DisplayName("Essai à blanc")
    class Essai {

        @Test
        @DisplayName("chaque ligne dit ce qu'il en adviendra, sans rien verser; le NAM lu n'est pas recopié")
        void compteRendu() {
            RapportDImportRsipa rapport = importer.essayer(en(Role.ROLE_TS_INSCRIPTION), fichier(ENTETE, SURE,
                    AMBIGUE, REJETEE));

            assertThat(rapport.nomDuFichier()).isEqualTo("export-rsipa.csv");
            assertThat(rapport.empreinteDuFichier()).hasSize(64);
            assertThat(rapport.versionDuFormat()).as("le gabarit d'hypothèse").isZero();
            assertThat(rapport.comptes()).isEqualTo(new RapportDImportRsipa.Comptes(3, 1, 0, 1, 1, 0));
            assertThat(rapport.lignes()).extracting(RapportDImportRsipa.Ligne::numero, RapportDImportRsipa.Ligne::issue,
                    RapportDImportRsipa.Ligne::motif).containsExactly(tuple(2, Nature.A_VERSER, null),
                    tuple(3, Nature.AMBIGUE, MotifRsipa.IDENTIFIANTS_DISCORDANTS),
                    tuple(4, Nature.REJETEE, MotifRsipa.PROFIL_INVALIDE));
            RapportDImportRsipa.Ligne sure = rapport.lignes().getFirst();
            assertThat(sure.usager()).isEqualTo(new RapportDImportRsipa.Usager(louise.toString(), "Tremblay", "Louise",
                    LocalDate.of(1948, 3, 12)));
            assertThat(sure.evaluation().profil()).isEqualTo(7);
            assertThat(sure.evaluation().score()).isEqualByComparingTo("-38.5");
            assertThat(sure.evaluation().type()).isEqualTo("Réévaluation");
            assertThat(rapport.lignes().get(1).candidats()).extracting(RapportDImportRsipa.Usager::prenom)
                    .containsExactly("Louise", "Marc");
            assertThat(rapport.lignes().get(2).evaluation()).isNull();
            assertThat(rapport.toString()).doesNotContain("TREL48031201");
            assertThat(evaluations.deLUsager(en(Role.ROLE_TS_INSCRIPTION), louise)).as("rien n'est versé").isEmpty();
        }

        @Test
        @DisplayName("un format décrit par l'établissement lit son export réel; le gabarit ne le lirait pas")
        void formatDecrit() {
            Map<ChampRsipa, String> colonnes = new EnumMap<>(ChampRsipa.class);
            colonnes.put(ChampRsipa.IDENTIFIANT_SOURCE, "Usager");
            colonnes.put(ChampRsipa.DATE_EVALUATION, "Évaluée le");
            colonnes.put(ChampRsipa.PROFIL_ISO_SMAF, "Profil");
            CommandeFichier reel = new CommandeFichier("reel.txt", octets(Charset.forName("windows-1252"),
                    "Usager\tÉvaluée le\tProfil", "R-1002\t03/11/2026\t4"));
            assertThatThrownBy(() -> importer.essayer(en(Role.ROLE_TS_INSCRIPTION), reel))
                    .isInstanceOf(RegleMetierViolee.class);

            VueFormatRsipa vue = format.decrire(en(Role.ROLE_TS_INSCRIPTION), new CommandeFormat(
                    EncodageRsipa.WINDOWS_1252, SeparateurRsipa.TABULATION, EcritureDesDatesRsipa.JJ_MM_AAAA, "rsipa",
                    colonnes, "Export réel reçu de l'organisme"));
            RapportDImportRsipa rapport = importer.essayer(en(Role.ROLE_TS_INSCRIPTION), reel);

            assertThat(vue.enVigueur().version()).isOne();
            assertThat(rapport.versionDuFormat()).isOne();
            assertThat(rapport.lignes().getFirst().usager().prenom()).isEqualTo("Marc");
        }
    }

    @Nested
    @DisplayName("Versement")
    class Versement {

        @Test
        @DisplayName("les lignes sûres et les ambiguïtés tranchées sont versées, avec leur provenance")
        void verse() {
            RapportDImportRsipa rapport = importer.verser(en(Role.ROLE_TS_INSCRIPTION), versement(
                    List.of(new DecisionRsipa(3, marc.valeur())), ENTETE, SURE, AMBIGUE, REJETEE));

            assertThat(rapport.comptes().versees()).isEqualTo(2);
            assertThat(rapport.lignes()).extracting(RapportDImportRsipa.Ligne::versee).containsExactly(true, true, false);
            List<VueEvaluation> deLouise = consulter.consulter(en(Role.ROLE_TS_INTERVENANT), louise).evaluations();
            assertThat(deLouise).hasSize(1);
            VueEvaluation evaluation = deLouise.getFirst();
            assertThat(evaluation.identifiant()).isEqualTo(new UUID(0x557, 1).toString());
            assertThat(evaluation.evalueeLe()).isEqualTo(LocalDate.of(2026, 11, 3));
            assertThat(evaluation.profil()).isEqualTo(7);
            assertThat(evaluation.score()).isEqualByComparingTo("-38.5");
            assertThat(evaluation.type()).isEqualTo("Réévaluation");
            assertThat(evaluation.numero()).isEqualTo("E-77");
            assertThat(evaluation.sommaire()).isEqualTo("Aide au bain");
            assertThat(evaluation.provenance()).isEqualTo(new ConsulterLesEvaluationsRsipa.Provenance("RSIPA",
                    "export-rsipa.csv", rapport.empreinteDuFichier(), 2, 0, "agent.accueil", MAINTENANT));
            VueEvaluation deMarc = consulter.consulter(en(Role.ROLE_TS_PILOTAGE), marc).evaluations().getFirst();
            assertThat(deMarc.provenance().ligne()).isEqualTo(3);
            assertThat(deMarc.score()).isNull();
            assertThat(deMarc.type()).isNull();
        }

        @Test
        @DisplayName("un second versement du même fichier ne verse rien de plus : tout est déjà versé")
        void reimport() {
            importer.verser(en(Role.ROLE_TS_INSCRIPTION), versement(null, ENTETE, SURE));

            RapportDImportRsipa second = importer.verser(en(Role.ROLE_TS_INSCRIPTION), versement(List.of(), ENTETE,
                    SURE));

            assertThat(second.comptes()).isEqualTo(new RapportDImportRsipa.Comptes(1, 0, 1, 0, 0, 0));
            assertThat(second.lignes().getFirst().usager()).isNull();
            assertThat(consulter.consulter(en(Role.ROLE_TS_INSCRIPTION), louise).evaluations()).hasSize(1);
        }

        @Test
        @DisplayName("une décision hors des candidats, ou deux pour une ligne, refuse le versement entier")
        void decisionsRefusees() {
            ContexteAutorisation accueil = en(Role.ROLE_TS_INSCRIPTION);
            UUID inconnu = UUID.randomUUID();

            assertThatThrownBy(() -> importer.verser(accueil, versement(List.of(new DecisionRsipa(3, inconnu)), ENTETE,
                    SURE, AMBIGUE))).hasMessage(
                    "Pour la ligne 3, choisissez l'usager parmi ceux que ses identifiants désignent.");
            assertThatThrownBy(() -> importer.verser(accueil, versement(List.of(new DecisionRsipa(3, marc.valeur()),
                    new DecisionRsipa(3, louise.valeur())), ENTETE, AMBIGUE)))
                    .hasMessage("Désignez un seul usager pour la ligne 3.");
            assertThatThrownBy(() -> importer.verser(accueil, versement(List.of(new DecisionRsipa(2, null)), ENTETE,
                    AMBIGUE))).hasMessage("Désignez un seul usager pour la ligne 2.");
            assertThat(evaluations.deLUsager(accueil, louise)).as("rien n'est versé à moitié").isEmpty();
        }
    }

    @Nested
    @DisplayName("Format")
    class Format {

        @Test
        @DisplayName("sans version décrite, le gabarit d'hypothèse est en vigueur; chaque version s'ajoute")
        void versions() {
            ContexteAutorisation accueil = en(Role.ROLE_TS_INSCRIPTION);
            VueFormatRsipa vierge = format.consulter(accueil);
            assertThat(vierge.enVigueur().gabarit()).isTrue();
            assertThat(vierge.enVigueur().motif()).isNull();
            assertThat(vierge.enVigueur().declarePar()).isNull();
            assertThat(vierge.enVigueur().declareLe()).isNull();
            assertThat(vierge.versions()).isEmpty();
            assertThat(vierge.champs()).extracting(GererLeFormatRsipa.VueChamp::champ).containsExactly(
                    ChampRsipa.values());

            Map<ChampRsipa, String> colonnes = new EnumMap<>(vierge.enVigueur().colonnes());
            format.decrire(accueil, commande(colonnes, "Première"));
            colonnes.put(ChampRsipa.SOMMAIRE_OEMC, "SOMMAIRE");
            VueFormatRsipa vue = format.decrire(accueil, commande(colonnes, "Seconde"));

            assertThat(vue.versions()).extracting(GererLeFormatRsipa.VueVersion::version,
                    GererLeFormatRsipa.VueVersion::motif).containsExactly(tuple(2, "Seconde"), tuple(1, "Première"));
            assertThat(vue.enVigueur().colonnes()).containsEntry(ChampRsipa.SOMMAIRE_OEMC, "SOMMAIRE");
            assertThat(vue.enVigueur().declarePar()).isEqualTo("agent.accueil");
            assertThat(vue.enVigueur().declareLe()).isEqualTo(MAINTENANT);
            assertThat(format.consulter(new ContexteAutorisation("agent", VOISIN, Set.of(),
                    Set.of(Role.ROLE_TS_INSCRIPTION))).enVigueur().gabarit()).as("propre à l'établissement").isTrue();
        }

        private static CommandeFormat commande(Map<ChampRsipa, String> colonnes, String motif) {
            return new CommandeFormat(EncodageRsipa.UTF_8, SeparateurRsipa.POINT_VIRGULE,
                    EcritureDesDatesRsipa.AAAA_MM_JJ, "RSIPA", colonnes, motif);
        }
    }

    @Nested
    @DisplayName("Refus")
    class Refus {

        @Test
        @DisplayName("importer et décrire exigent la permission de l'import; lire, celle de la fiche")
        void permissions() {
            for (Role role : List.of(Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_USAGER)) {
                ContexteAutorisation contexte = en(role);
                assertThatThrownBy(() -> importer.essayer(contexte, fichier(ENTETE, SURE))).isInstanceOf(
                        AccesRefuse.class);
                assertThatThrownBy(() -> importer.verser(contexte, versement(null, ENTETE, SURE))).isInstanceOf(
                        AccesRefuse.class);
                assertThatThrownBy(() -> format.consulter(contexte)).isInstanceOf(AccesRefuse.class);
                assertThatThrownBy(() -> format.decrire(contexte, null)).isInstanceOf(AccesRefuse.class);
            }
            assertThatThrownBy(() -> consulter.consulter(en(Role.ROLE_TS_USAGER), louise))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("sans fichier ni format, la demande est dite; un usager inconnu est introuvable")
        void demandesIncompletes() {
            ContexteAutorisation accueil = en(Role.ROLE_TS_INSCRIPTION);
            assertThatThrownBy(() -> importer.essayer(accueil, null))
                    .hasMessage("Choisissez le fichier exporté du RSIPA.");
            assertThatThrownBy(() -> importer.verser(accueil, null))
                    .hasMessage("Choisissez le fichier exporté du RSIPA.");
            assertThatThrownBy(() -> format.decrire(accueil, null)).hasMessage(
                    "Décrivez le format : encodage, séparateur, écriture des jours, colonnes et motif.");
            assertThatThrownBy(() -> consulter.consulter(accueil, new IdentifiantUsager(UUID.randomUUID())))
                    .isInstanceOf(RessourceIntrouvable.class).hasMessage("Aucune fiche pour cet usager.");
        }
    }
}
