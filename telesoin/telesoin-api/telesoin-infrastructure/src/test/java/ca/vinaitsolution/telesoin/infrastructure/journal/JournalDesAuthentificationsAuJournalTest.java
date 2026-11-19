package ca.vinaitsolution.telesoin.infrastructure.journal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@DisplayName("Journal des authentifications (devis 18.13)")
class JournalDesAuthentificationsAuJournalTest {

    private static final Instant MAINTENANT = Instant.parse("2026-11-18T14:00:00Z");
    private static final IdentifiantEtablissement SQ_CN = IdentifiantEtablissement.capitaleNationale();

    private final DepotJournal depot = mock(DepotJournal.class);
    private final JournalDesAuthentificationsAuJournal journal = new JournalDesAuthentificationsAuJournal(depot,
            Clock.fixed(MAINTENANT, ZoneOffset.UTC));

    @Test
    @DisplayName("refus et réussites deviennent des ouvertures de session au journal de l'établissement")
    void consigne() {
        ArgumentCaptor<EntreeJournal> entrees = ArgumentCaptor.forClass(EntreeJournal.class);
        journal.refus(SQ_CN, "inf.tremblay", "mot de passe erroné");
        journal.reussite(SQ_CN, "inf.tremblay", "session ouverte");
        verify(depot, org.mockito.Mockito.times(2)).consigner(entrees.capture());
        assertThat(entrees.getAllValues()).extracting(EntreeJournal::acte).containsOnly(ActeJournalise.OUVRIR_SESSION);
        assertThat(entrees.getAllValues()).extracting(EntreeJournal::reussi).containsExactly(false, true);
        assertThat(entrees.getAllValues()).extracting(EntreeJournal::auteur).containsOnly("inf.tremblay");
        assertThat(entrees.getAllValues()).extracting(EntreeJournal::survenuA).containsOnly(MAINTENANT);
    }

    @Test
    @DisplayName("verrouillage et fermeture de session ont chacun leur acte (lot 11)")
    void verrouillageEtFermeture() {
        ArgumentCaptor<EntreeJournal> entrees = ArgumentCaptor.forClass(EntreeJournal.class);
        journal.verrouillage(SQ_CN, "inf.tremblay", "mot de passe : seuil d'échecs atteint");
        journal.fermeture(SQ_CN, "inf.tremblay", "déconnexion");
        verify(depot, org.mockito.Mockito.times(2)).consigner(entrees.capture());
        assertThat(entrees.getAllValues()).extracting(EntreeJournal::acte)
                .containsExactly(ActeJournalise.VERROUILLER_UN_COMPTE, ActeJournalise.FERMER_SESSION);
        assertThat(entrees.getAllValues()).extracting(EntreeJournal::reussi).containsOnly(true);
        assertThat(entrees.getAllValues()).extracting(EntreeJournal::etablissement).containsOnly(SQ_CN);
    }

    @Test
    @DisplayName("un journal indisponible ne change pas la décision d'authentification")
    void indisponible() {
        doThrow(new IllegalStateException("base indisponible")).when(depot).consigner(any());
        journal.refus(SQ_CN, "inf.tremblay", "mot de passe erroné");
        verify(depot).consigner(any());
    }
}
