package ca.vinaitsolution.telesoin.infrastructure.journal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;

/**
 * Journalisation automatique des actes annotés {@link Journalise} (Contrat 10.12 : date et auteur).
 *
 * <p>Ce qui est protégé : un acte réussi ou échoué est consigné avec son auteur; un acte sans
 * contexte d'autorisation n'est pas consigné (ligne ininterprétable); et une panne du journal
 * n'empêche jamais l'acte lui-même.
 */
@DisplayName("Journalisation automatique des actes")
class AspectJournalisationTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());

    /** Cible d'essai : trois actes annotés. */
    public static class Actes {
        @Journalise(ActeJournalise.CONSULTER_DOSSIER)
        public String consulter(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return "dossier";
        }

        @Journalise(ActeJournalise.CONSULTER_DOSSIER)
        public String echouer(ContexteAutorisation contexte) {
            throw new IllegalStateException("refus métier");
        }

        @Journalise(ActeJournalise.CONSULTER_COHORTE)
        public String sansContexte(String parametre) {
            return parametre;
        }
    }

    /** Journal qui retient, ou qui tombe en panne sur demande. */
    private static final class Journal implements DepotJournal {
        final List<EntreeJournal> entrees = new ArrayList<>();
        boolean enPanne;

        @Override
        public void consigner(EntreeJournal entree) {
            if (enPanne) {
                throw new IllegalStateException("base indisponible");
            }
            entrees.add(entree);
        }

        @Override
        public long compterAuteursActifs(ContexteAutorisation c, Instant d, Instant j) {
            return 0;
        }

        @Override
        public Map<ActeJournalise, Long> repartitionParActe(ContexteAutorisation c, Instant d, Instant j) {
            return Map.of();
        }

        @Override
        public List<CompteurAuteur> actesParAuteur(ContexteAutorisation c, Instant d, Instant j, int l) {
            return List.of();
        }

        @Override
        public Page<EntreeJournal> consulter(ContexteAutorisation c, Instant d, Instant j, Pagination p) {
            return Page.de(List.of(), p, 0);
        }
    }

    private final Journal journal = new Journal();

    private Actes actes() {
        AspectJProxyFactory fabrique = new AspectJProxyFactory(new Actes());
        fabrique.setProxyTargetClass(true);
        fabrique.addAspect(new AspectJournalisation(journal,
                Clock.fixed(Instant.parse("2026-11-16T12:00:00Z"), ZoneOffset.UTC)));
        return fabrique.getProxy();
    }

    private static ContexteAutorisation infirmiere() {
        return new ContexteAutorisation("inf.tremblay", IdentifiantEtablissement.capitaleNationale(),
                Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT));
    }

    @Test
    @DisplayName("un acte réussi est consigné avec son auteur, son établissement et l'usager concerné")
    void acteReussi() {
        assertThat(actes().consulter(infirmiere(), USAGER)).isEqualTo("dossier");

        assertThat(journal.entrees).singleElement().satisfies(entree -> {
            assertThat(entree.auteur()).isEqualTo("inf.tremblay");
            assertThat(entree.acte()).isEqualTo(ActeJournalise.CONSULTER_DOSSIER);
            assertThat(entree.usagerConcerne()).isEqualTo(USAGER);
            assertThat(entree.reussi()).isTrue();
        });
    }

    @Test
    @DisplayName("un acte échoué est consigné comme tel, et l'erreur parvient à l'appelant")
    void acteEchoue() {
        Actes actes = actes();
        ContexteAutorisation contexte = infirmiere();

        assertThatThrownBy(() -> actes.echouer(contexte)).hasMessage("refus métier");
        assertThat(journal.entrees).singleElement()
                .satisfies(entree -> assertThat(entree.reussi()).isFalse());
    }

    @Test
    @DisplayName("un acte sans contexte d'autorisation n'est pas consigné")
    void sansContexte() {
        assertThat(actes().sansContexte("x")).isEqualTo("x");
        assertThat(journal.entrees).isEmpty();
    }

    @Test
    @DisplayName("une panne du journal n'empêche pas l'acte")
    void panneDuJournal() {
        journal.enPanne = true;

        assertThat(actes().consulter(infirmiere(), USAGER)).isEqualTo("dossier");
    }
}
