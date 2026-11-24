package ca.vinaitsolution.telesoin.infrastructure.journal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.journal.PrecisionAuJournal;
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
import java.util.Optional;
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

        @Journalise(ActeJournalise.EXPORTER_LES_DONNEES)
        public PrecisionAuJournal exporter(ContexteAutorisation contexte) {
            return () -> "Archive chiffrée OpenPGP pour la clé ABCD";
        }

        @Journalise(ActeJournalise.CONSULTER_DOSSIER)
        public String echouer(ContexteAutorisation contexte) {
            throw new IllegalStateException("refus métier");
        }

        @Journalise(ActeJournalise.DEPOSER_UNE_PIECE_JOINTE)
        public String refuserUnFichier(ContexteAutorisation contexte) {
            throw new RefusPrecise();
        }

        @Journalise(ActeJournalise.CONSULTER_COHORTE)
        public String sansContexte(String parametre) {
            return parametre;
        }

        @Journalise(ActeJournalise.ADMINISTRER_LES_MODULES)
        public void regler(ContexteAutorisation contexte, String cle, @EtablissementVise String code) {
            // acte de l'exploitation sur l'établissement « code »
        }

        @Journalise(ActeJournalise.ADMINISTRER_LES_MODULES)
        public void refuserSur(ContexteAutorisation contexte, @EtablissementVise String code) {
            throw new IllegalStateException("établissement suspendu");
        }
    }

    /** Un refus qui précise son entrée de journal, comme celui de l'antivirus (ADR-0094). */
    private static final class RefusPrecise extends IllegalStateException implements PrecisionAuJournal {
        RefusPrecise() {
            super("fichier refusé");
        }

        @Override
        public String precisionAuJournal() {
            return "Fichier refusé par l'antivirus : MENACE (Eicar-Test-Signature)";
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
    @DisplayName("ADR-0083 : un résultat qui précise son acte en précise l'entrée; un autre la laisse sans précision")
    void precision() {
        Actes actes = actes();
        actes.exporter(infirmiere());
        actes.consulter(infirmiere(), USAGER);

        assertThat(journal.entrees).extracting(EntreeJournal::precisionEventuelle).containsExactly(
                Optional.of("Archive chiffrée OpenPGP pour la clé ABCD"), Optional.empty());
    }

    @Test
    @DisplayName("un acte échoué est consigné comme tel, et l'erreur parvient à l'appelant")
    void acteEchoue() {
        Actes actes = actes();
        ContexteAutorisation contexte = infirmiere();

        assertThatThrownBy(() -> actes.echouer(contexte)).hasMessage("refus métier");
        assertThat(journal.entrees).singleElement()
                .satisfies(entree -> assertThat(entree.reussi()).isFalse())
                .satisfies(entree -> assertThat(entree.precisionEventuelle()).isEmpty());
    }

    @Test
    @DisplayName("ADR-0094 : un refus qui se précise consigne l'échec avec sa précision")
    void refusPrecise() {
        Actes actes = actes();

        assertThatThrownBy(() -> actes.refuserUnFichier(infirmiere())).hasMessage("fichier refusé");
        assertThat(journal.entrees).singleElement().satisfies(entree -> {
            assertThat(entree.reussi()).isFalse();
            assertThat(entree.precisionEventuelle()).contains(
                    "Fichier refusé par l'antivirus : MENACE (Eicar-Test-Signature)");
        });
    }

    @Test
    @DisplayName("un acte sans contexte d'autorisation n'est pas consigné")
    void sansContexte() {
        assertThat(actes().sansContexte("x")).isEqualTo("x");
        assertThat(journal.entrees).isEmpty();
    }

    private static ContexteAutorisation exploitation() {
        return new ContexteAutorisation("exploitation", new IdentifiantEtablissement("EXPL"), Set.of(),
                EnumSet.of(Role.ROLE_TS_SUPER_ADMIN));
    }

    @Test
    @DisplayName("DYN-SA-09 : l'acte réussi de l'exploitation est versé aussi au journal de l'établissement visé")
    void actePlateforme() {
        actes().regler(exploitation(), "telesurveillance", "sq-cn");

        assertThat(journal.entrees).hasSize(2);
        assertThat(journal.entrees.get(0).etablissement().code()).isEqualTo("EXPL");
        assertThat(journal.entrees.get(0).provenanceEventuelle()).isEmpty();
        assertThat(journal.entrees.get(1)).satisfies(versee -> {
            assertThat(versee.etablissement()).isEqualTo(IdentifiantEtablissement.capitaleNationale());
            assertThat(versee.provenanceEventuelle()).contains(new IdentifiantEtablissement("EXPL"));
            assertThat(versee.auteur()).isEqualTo("exploitation");
            assertThat(versee.identifiant()).isNotEqualTo(journal.entrees.get(0).identifiant());
        });
    }

    @Test
    @DisplayName("DYN-SA-09 : rien n'est versé pour un refus, un établissement absent ou celui de l'auteur")
    void rienAVerser() {
        Actes actes = actes();
        ContexteAutorisation exploitation = exploitation();

        assertThatThrownBy(() -> actes.refuserSur(exploitation, "SQ-CN")).hasMessage("établissement suspendu");
        actes.regler(exploitation, "telesurveillance", null);
        actes.regler(exploitation, "telesurveillance", "expl");

        assertThat(journal.entrees).hasSize(3)
                .allSatisfy(entree -> assertThat(entree.etablissement().code()).isEqualTo("EXPL"));
    }

    @Test
    @DisplayName("une panne du journal n'empêche pas l'acte")
    void panneDuJournal() {
        journal.enPanne = true;

        assertThat(actes().consulter(infirmiere(), USAGER)).isEqualTo("dossier");
    }
}
