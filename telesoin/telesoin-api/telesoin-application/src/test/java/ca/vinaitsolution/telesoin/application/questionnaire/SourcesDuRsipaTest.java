package ca.vinaitsolution.telesoin.application.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.RsipaEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDEvaluationRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EvaluationRsipa;
import ca.vinaitsolution.telesoin.domain.usager.ProfilIsoSmaf;
import ca.vinaitsolution.telesoin.domain.usager.ScoreSmaf;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 4.4 (ADR-0177) : la dernière évaluation du RSIPA préremplit un formulaire, provenance « RSIPA » comprise. */
@DisplayName("Sources de préremplissage tirées du RSIPA (critère 4.4; ADR-0177)")
class SourcesDuRsipaTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-GIM");
    private static final ContexteAutorisation CONTEXTE = new ContexteAutorisation("inf", ICI, Set.of(), Set.of());
    private static final Instant MAINTENANT = Instant.parse("2026-12-01T17:00:00Z");
    private static final Set<String> TOUTES = Set.of(SourcesDuRsipa.PROFIL_ISO_SMAF, SourcesDuRsipa.SCORE_SMAF,
            SourcesDuRsipa.DATE_OEMC);

    private final RsipaEnMemoire.Evaluations evaluations = new RsipaEnMemoire.Evaluations();
    private final SourcesDuRsipa sources = new SourcesDuRsipa(evaluations);
    private final IdentifiantUsager louise = new IdentifiantUsager(UUID.randomUUID());

    private void verser(LocalDate jour, int profil, String score) {
        evaluations.verser(List.of(new EvaluationRsipa(UUID.randomUUID(), louise, ICI, new ContenuDEvaluationRsipa(jour,
                new ProfilIsoSmaf(profil), Optional.ofNullable(score).map(BigDecimal::new).map(ScoreSmaf::new), null),
                new EvaluationRsipa.Provenance(new EvaluationRsipa.Origine("a.csv", "f", 2, 0),
                        UUID.randomUUID().toString(), "agent", MAINTENANT))));
    }

    @Test
    @DisplayName("la dernière évaluation préremplit profil, score et jour, datés du jour de l'évaluation")
    void derniere() {
        verser(LocalDate.of(2025, 5, 1), 4, "-20");
        verser(LocalDate.of(2026, 11, 3), 7, "-38.5");

        Map<String, OrigineDuPreremplissage> lues = sources.lire(CONTEXTE, louise, TOUTES, MAINTENANT);

        assertThat(lues.get(SourcesDuRsipa.PROFIL_ISO_SMAF).valeurLue()).isEqualTo("7");
        assertThat(lues.get(SourcesDuRsipa.SCORE_SMAF).valeurLue()).isEqualTo("-38.5");
        assertThat(lues.get(SourcesDuRsipa.DATE_OEMC).valeurLue()).isEqualTo("2026-11-03");
        assertThat(lues.get(SourcesDuRsipa.PROFIL_ISO_SMAF).libelle()).contains("RSIPA");
        assertThat(lues.get(SourcesDuRsipa.PROFIL_ISO_SMAF).dateDeLaDonnee())
                .isEqualTo(Instant.parse("2026-11-03T00:00:00Z"));
        assertThat(sources.declarees()).hasSize(3);
    }

    @Test
    @DisplayName("sans score, sans évaluation ou sans source demandée, rien n'est prérempli")
    void absences() {
        assertThat(sources.lire(CONTEXTE, louise, TOUTES, MAINTENANT)).isEmpty();
        verser(LocalDate.of(2026, 11, 3), 7, null);

        assertThat(sources.lire(CONTEXTE, louise, TOUTES, MAINTENANT)).containsOnlyKeys(SourcesDuRsipa.PROFIL_ISO_SMAF,
                SourcesDuRsipa.DATE_OEMC);
        assertThat(sources.lire(CONTEXTE, louise, Set.of("USAGER.NOM"), MAINTENANT)).isEmpty();
        assertThat(sources.lire(CONTEXTE, louise, Set.of(SourcesDuRsipa.DATE_OEMC), MAINTENANT))
                .containsOnlyKeys(SourcesDuRsipa.DATE_OEMC);
    }
}
