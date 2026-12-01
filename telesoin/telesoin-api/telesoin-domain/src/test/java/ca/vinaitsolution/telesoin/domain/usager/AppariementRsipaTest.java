package ca.vinaitsolution.telesoin.domain.usager;

import static ca.vinaitsolution.telesoin.domain.usager.RefusRsipa.attendu;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.usager.IssueRsipa.Nature;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Appariement d'une évaluation du RSIPA à l'usager, jamais par le nom (addenda 1, Q13; ADR-0177)")
class AppariementRsipaTest {

    private static final NumeroAssuranceMaladie NAM_LOUISE = new NumeroAssuranceMaladie("TREL48031201");
    private static final NumeroAssuranceMaladie NAM_MARC = new NumeroAssuranceMaladie("GAGM52061505");
    private static final UsagerApparie LOUISE = new UsagerApparie(new IdentifiantUsager(new UUID(557, 1)), "Tremblay",
            "Louise", LocalDate.of(1948, 3, 12));
    private static final UsagerApparie MARC = new UsagerApparie(new IdentifiantUsager(new UUID(557, 2)), "Gagnon",
            "Marc", LocalDate.of(1952, 6, 15));
    private static final UsagerApparie HOMONYME = new UsagerApparie(new IdentifiantUsager(new UUID(557, 3)),
            "Tremblay", "Louise", LocalDate.of(1951, 1, 1));
    private static final CandidatsRsipa CANDIDATS = new CandidatsRsipa(Map.of(NAM_LOUISE, LOUISE, NAM_MARC, MARC),
            Map.of("R-1", List.of(LOUISE), "R-2", List.of(MARC), "R-3", List.of(LOUISE, HOMONYME)));

    private static EvaluationRsipaLue evaluation(NumeroAssuranceMaladie nam, String identifiant, String nom, int profil) {
        return new EvaluationRsipaLue(new EvaluationRsipaLue.Identification(Optional.ofNullable(nam),
                Optional.ofNullable(identifiant), Optional.ofNullable(nom)), new ContenuDEvaluationRsipa(
                LocalDate.of(2026, 11, 3), new ProfilIsoSmaf(profil), Optional.empty(), null));
    }

    private static IssueRsipa apparier(NumeroAssuranceMaladie nam, String identifiant, String nom) {
        return AppariementRsipa.apparier(evaluation(nam, identifiant, nom, 7), CANDIDATS);
    }

    @Test
    @DisplayName("par le NAM, par l'identifiant source, ou par les deux s'ils s'accordent")
    void identifiantsFiables() {
        assertThat(apparier(NAM_LOUISE, null, null)).isEqualTo(IssueRsipa.aVerser(LOUISE));
        assertThat(apparier(null, "R-2", null)).isEqualTo(IssueRsipa.aVerser(MARC));
        assertThat(apparier(NAM_LOUISE, "R-1", "TREMBLAY")).isEqualTo(
                IssueRsipa.aVerser(LOUISE));
    }

    @Test
    @DisplayName("le nom au fichier se compare aux accents, à la casse et à la ponctuation près")
    void nomEquivalent() {
        UsagerApparie cote = new UsagerApparie(LOUISE.usager(), "Côté-Saint-Pierre", "Louise", LOUISE.naissance());

        assertThat(cote.porteLeNom("COTE SAINT PIERRE")).isTrue();
        assertThat(cote.porteLeNom("Côté")).isFalse();
    }

    @Test
    @DisplayName("aucun usager ne porte ces identifiants : rejetée")
    void inconnu() {
        IssueRsipa issue = apparier(new NumeroAssuranceMaladie("COTR41092102"), "R-404", null);

        assertThat(issue.nature()).isEqualTo(Nature.REJETEE);
        assertThat(issue.motif()).contains(MotifRsipa.USAGER_INCONNU);
    }

    @Test
    @DisplayName("NAM et identifiant désignent deux usagers, ou l'un d'eux personne, ou l'identifiant deux : ambiguë")
    void discordants() {
        assertThat(apparier(NAM_LOUISE, "R-2", null)).isEqualTo(IssueRsipa.ambigue(List.of(LOUISE, MARC),
                MotifRsipa.IDENTIFIANTS_DISCORDANTS));
        assertThat(apparier(NAM_LOUISE, "R-404", null)).isEqualTo(IssueRsipa.ambigue(List.of(LOUISE),
                MotifRsipa.IDENTIFIANTS_DISCORDANTS));
        assertThat(apparier(new NumeroAssuranceMaladie("COTR41092102"), "R-2", null)).isEqualTo(
                IssueRsipa.ambigue(List.of(MARC), MotifRsipa.IDENTIFIANTS_DISCORDANTS));
        assertThat(apparier(null, "R-3", null)).isEqualTo(IssueRsipa.ambigue(List.of(LOUISE, HOMONYME),
                MotifRsipa.IDENTIFIANTS_DISCORDANTS));
        assertThat(apparier(NAM_LOUISE, "R-3", null).candidats()).as("sans doublon").containsExactly(LOUISE, HOMONYME);
    }

    @Test
    @DisplayName("le nom du fichier n'est pas celui de la fiche : ambiguë, jamais versée d'elle-même")
    void nomDiscordant() {
        IssueRsipa issue = apparier(NAM_LOUISE, null, "Gagnon");

        assertThat(issue).isEqualTo(IssueRsipa.ambigue(List.of(LOUISE), MotifRsipa.NOM_DISCORDANT));
        assertThat(MotifRsipa.NOM_DISCORDANT.estUnRejet()).isFalse();
    }

    @Nested
    @DisplayName("le compte rendu du fichier")
    class Rapport {

        private final LigneRsipa aVerser = LigneRsipa.lue(2, evaluation(NAM_LOUISE, null, null, 7));
        private final LigneRsipa enDouble = LigneRsipa.lue(3, evaluation(NAM_LOUISE, null, "Autre nom", 7));
        private final LigneRsipa ambigue = LigneRsipa.lue(4, evaluation(NAM_LOUISE, "R-2", null, 9));
        private final LigneRsipa dejaVersee = LigneRsipa.lue(5, evaluation(null, "R-2", null, 5));
        private final LigneRsipa rejetee = LigneRsipa.rejetee(6, MotifRsipa.DATE_FUTURE);
        private final List<LigneRsipa> lues = List.of(aVerser, enDouble, ambigue, dejaVersee, rejetee);
        private final RapportRsipa rapport = RapportRsipa.etablir(lues, CANDIDATS,
                Set.of(dejaVersee.evaluation().orElseThrow().empreinte()));

        @Test
        @DisplayName("chaque ligne reçoit son issue; une évaluation répétée dans le fichier est rejetée")
        void issues() {
            assertThat(rapport.lignes()).extracting(ligne -> ligne.issue().nature()).containsExactly(Nature.A_VERSER,
                    Nature.REJETEE, Nature.AMBIGUE, Nature.DEJA_VERSEE, Nature.REJETEE);
            assertThat(rapport.lignes().get(1).issue().motif()).contains(MotifRsipa.LIGNE_EN_DOUBLE);
            assertThat(rapport.lignes().get(4).issue().motif()).contains(MotifRsipa.DATE_FUTURE);
            assertThat(rapport.compte(Nature.REJETEE)).isEqualTo(2);
            assertThat(rapport.compte(Nature.A_VERSER)).isOne();
        }

        @Test
        @DisplayName("ce qu'il faut chercher : les NAM, les identifiants sources, les empreintes des lignes lues")
        void recherches() {
            assertThat(RapportRsipa.nams(lues)).containsExactlyInAnyOrder(NAM_LOUISE);
            assertThat(RapportRsipa.identifiantsSources(lues)).containsExactlyInAnyOrder("R-2");
            assertThat(RapportRsipa.empreintes(lues)).hasSize(3).as("le nom n'entre pas dans l'empreinte")
                    .contains(aVerser.evaluation().orElseThrow().empreinte());
        }

        @Test
        @DisplayName("sans décision, seule la ligne sûre est versée; tranchée, la ligne ambiguë l'est aussi")
        void aVerser() {
            assertThat(rapport.aVerser(Map.of())).extracting(RapportRsipa.AVerser::numero).containsExactly(2);
            assertThat(rapport.aVerser(Map.of(4, MARC.usager()))).extracting(RapportRsipa.AVerser::numero,
                    RapportRsipa.AVerser::usager).containsExactly(org.assertj.core.groups.Tuple.tuple(2, LOUISE.usager()),
                    org.assertj.core.groups.Tuple.tuple(4, MARC.usager()));
        }

        @Test
        @DisplayName("une décision ne vaut que pour une ligne ambiguë, et pour l'un de ses candidats")
        void decisionsRefusees() {
            attendu(() -> rapport.aVerser(Map.of(2, LOUISE.usager())), "rsipa-decision-hors-ambiguite");
            attendu(() -> rapport.aVerser(Map.of(99, LOUISE.usager())), "rsipa-decision-hors-ambiguite");
            attendu(() -> rapport.aVerser(Map.of(4, HOMONYME.usager())), "rsipa-decision-hors-candidats");
        }
    }

    @Nested
    @DisplayName("invariantes")
    class Invariantes {

        @Test
        @DisplayName("une issue dit ce qu'il lui faut; les absents valent vides")
        void issue() {
            attendu(() -> new IssueRsipa(null, null, null, null), "issue-rsipa-complete");
            attendu(() -> new IssueRsipa(Nature.A_VERSER, null, null, null), "issue-rsipa-complete");
            attendu(() -> new IssueRsipa(Nature.AMBIGUE, null, List.of(LOUISE), null), "issue-rsipa-complete");
            attendu(() -> new IssueRsipa(Nature.AMBIGUE, null, null, Optional.of(MotifRsipa.NOM_DISCORDANT)),
                    "issue-rsipa-complete");
            attendu(() -> new IssueRsipa(Nature.REJETEE, null, null, null), "issue-rsipa-complete");
            assertThat(new IssueRsipa(Nature.DEJA_VERSEE, null, null, null)).isEqualTo(IssueRsipa.dejaVersee());
        }

        @Test
        @DisplayName("une ligne lue porte une évaluation ou un rejet, jamais les deux, jamais un motif d'ambiguïté")
        void ligne() {
            EvaluationRsipaLue evaluation = evaluation(NAM_LOUISE, null, null, 7);
            attendu(() -> new LigneRsipa(1, Optional.of(evaluation), null), "ligne-rsipa-lue-ou-rejetee");
            attendu(() -> new LigneRsipa(2, null, null), "ligne-rsipa-lue-ou-rejetee");
            attendu(() -> new LigneRsipa(2, Optional.of(evaluation), Optional.of(MotifRsipa.DATE_FUTURE)),
                    "ligne-rsipa-lue-ou-rejetee");
            attendu(() -> LigneRsipa.rejetee(2, MotifRsipa.NOM_DISCORDANT), "ligne-rsipa-lue-ou-rejetee");
        }

        @Test
        @DisplayName("un usager apparié se reconnaît; des candidats absents valent aucun")
        void usagerEtCandidats() {
            attendu(() -> new UsagerApparie(null, "a", "b", LocalDate.EPOCH), "usager-apparie-reconnaissable");
            attendu(() -> new UsagerApparie(LOUISE.usager(), null, "b", LocalDate.EPOCH), "usager-apparie-reconnaissable");
            attendu(() -> new UsagerApparie(LOUISE.usager(), "a", null, LocalDate.EPOCH), "usager-apparie-reconnaissable");
            attendu(() -> new UsagerApparie(LOUISE.usager(), "a", "b", null), "usager-apparie-reconnaissable");
            CandidatsRsipa aucun = new CandidatsRsipa(null, null);
            assertThat(aucun.duNam(NAM_LOUISE)).isEmpty();
            assertThat(aucun.deLIdentifiant("R-1")).isEmpty();
        }
    }
}
