package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.conservation.DepotEpurations;
import ca.vinaitsolution.telesoin.domain.conservation.ElementDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.EpurateurDuJournal;
import ca.vinaitsolution.telesoin.domain.conservation.EpurationApprouvee;
import ca.vinaitsolution.telesoin.domain.conservation.PropositionDEpuration;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.ChaineDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.journal.MaillonDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.RegistreDesAncres;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.LongStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * L'amorce de la chaîne du journal d'utilisation (ADR-0013, upsert rédigé par le dialecte, que l'ADR-0267 garde : sa
 * version JPQL s'interbloque sur SQL Server sous ce même essai) et l'épuration du journal (Devis 16.14, 16.19;
 * ADR-0036), en JPQL depuis l'ADR-0267, sur chaque SGBD réel et sous le compte de l'application : des premiers actes
 * simultanés d'un établissement qui amorcent ensemble sa tête de chaîne sans échouer ni repartir de l'origine; l'ancre posée puis l'annonce dans la même transaction, que la garde du journal
 * (Liquibase 082 sur PostgreSQL, 305 sur SQL Server) compare à la sienne; le début de la chaîne retiré, jusqu'au seuil
 * ou jusqu'à la première entrée d'un usager gelé; la chaîne restante qui repart de l'ancre.
 */
public interface ContratDuJournalEnJpql extends BaseDuContratJpa {

    DepotJournal journal();

    ChaineDuJournal chaine();

    DepotEpurations epurations();

    EpurateurDuJournal epurateur();

    RegistreDesAncres ancres();

    private Instant ancien() {
        return Instant.now().minus(800, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
    }

    private void consigner(IdentifiantEtablissement ici, String auteur, UUID usager, Instant le) {
        journal().consigner(EntreeJournal.de(ici, auteur, Set.of(Role.ROLE_TS_INTERVENANT),
                ActeJournalise.CONSULTER_COHORTE, usager == null ? null : new IdentifiantUsager(usager), le, 5, true));
    }

    /* Une épuration du journal proposée, approuvée par une autre personne et décidée, comme le cas d'utilisation. */
    private EpurationApprouvee approuvee(IdentifiantEtablissement ici, Instant maintenant) {
        PropositionDEpuration proposition = PropositionDEpuration.proposer(
                new Consignation(UUID.randomUUID(), ici, "admin.a", maintenant.minusSeconds(5)),
                List.of(ElementDEpuration.journal(LocalDate.now(), 3, "Journal d'utilisation, 12 mois")));
        DepotEpurations depot = sousLaPortee(DepotEpurations.class, epurations());
        depot.proposer(proposition);
        EpurationApprouvee approbation = proposition.approuver("admin.b", maintenant, Optional.empty());
        depot.decider(approbation.proposition());
        return approbation;
    }

    private long entrees(IdentifiantEtablissement ici) {
        return sous(ici, () -> chaine().maillons(ici, 0, 100).size()
                + chaine().entreesAnterieuresAuScellement(ici));
    }

    @Test
    @DisplayName("amorce : des premiers actes simultanés d'un établissement neuf se scellent tous, rangs 1 à N, en une chaîne")
    default void premiersActesSimultanes() throws Exception {
        IdentifiantEtablissement neuf = etablissementNeuf();
        int actes = 8;
        CountDownLatch depart = new CountDownLatch(1);
        List<Callable<Void>> premiers = new ArrayList<>();
        for (int i = 0; i < actes; i++) {
            String auteur = "inf.premier." + i;
            premiers.add(() -> {
                depart.await(30, TimeUnit.SECONDS);
                consigner(neuf, auteur, null, Instant.now());
                return null;
            });
        }
        try (ExecutorService executeur = Executors.newFixedThreadPool(actes)) {
            List<Future<Void>> faits = new ArrayList<>();
            for (Callable<Void> premier : premiers) {
                faits.add(executeur.submit(premier));
            }
            depart.countDown();
            for (Future<Void> fait : faits) {
                fait.get(2, TimeUnit.MINUTES);
            }
        }

        List<MaillonDuJournal> chaine = sous(neuf, () -> chaine().maillons(neuf, 0, 100));
        assertThat(chaine).extracting(MaillonDuJournal::rang)
                .containsExactlyElementsOf(LongStream.rangeClosed(1, actes).boxed().toList());
        for (int i = 1; i < chaine.size(); i++) {
            assertThat(chaine.get(i).precedente()).as("chaque maillon désigne le précédent")
                    .isEqualTo(chaine.get(i - 1).empreinte());
        }
        assertThat(chaine.get(0).precedente()).as("la chaîne part de l'origine, une seule fois")
                .isEqualTo(TeteDeChaine.origine().empreinte());
        assertThat(sous(neuf, () -> chaine().tete(neuf))).isEqualTo(new TeteDeChaine(actes,
                chaine.get(actes - 1).empreinte()));
    }

    @Test
    @DisplayName("épuration : le début de la chaîne antérieur au seuil est retiré, l'ancre posée, la suite repart d'elle")
    default void debutDeLaChaineRetire() {
        IdentifiantEtablissement ici = etablissementNeuf();
        Instant ancien = ancien();
        for (int i = 0; i < 3; i++) {
            consigner(ici, "inf.ancien", null, ancien.plusSeconds(i));
        }
        consigner(ici, "inf.recent", null, Instant.now().minus(2, ChronoUnit.DAYS));
        Instant maintenant = Instant.now();
        EpurationApprouvee approbation = approuvee(ici, maintenant);
        MaillonDuJournal troisieme = sous(ici, () -> chaine().maillons(ici, 2, 1)).get(0);

        Instant seuil = maintenant.minus(365, ChronoUnit.DAYS);

        EpurateurDuJournal.EpurationDuJournal faite = sous(ici, () -> epurateur().epurer(approbation, seuil,
                Set.of()));

        assertThat(faite.entrees()).isEqualTo(3);
        assertThat(faite.ancre()).isEqualTo(new TeteDeChaine(3, troisieme.empreinte()));
        assertThat(sous(ici, () -> ancres().ancre(ici))).isEqualTo(faite.ancre());
        List<MaillonDuJournal> restants = sous(ici, () -> chaine().maillons(ici, 0, 100));
        assertThat(restants).singleElement().satisfies(maillon -> {
            assertThat(maillon.rang()).isEqualTo(4);
            assertThat(maillon.precedente()).as("la chaîne restante repart de l'ancre").isEqualTo(troisieme.empreinte());
        });
    }

    @Test
    @DisplayName("épuration : un usager gelé arrête le retrait à sa première entrée; une seconde épuration repart de l'ancre")
    default void arreteeParUnGel() {
        IdentifiantEtablissement ici = etablissementNeuf();
        UUID gele = UUID.randomUUID();
        Instant ancien = ancien();
        consigner(ici, "inf.ancien", null, ancien);
        consigner(ici, "inf.ancien", gele, ancien.plusSeconds(1));
        consigner(ici, "inf.ancien", null, ancien.plusSeconds(2));
        Instant maintenant = Instant.now();

        EpurateurDuJournal.EpurationDuJournal faite = sous(ici, () -> epurateur().epurer(approuvee(ici, maintenant),
                maintenant, Set.of(gele)));

        assertThat(faite.entrees()).isOne();
        assertThat(faite.ancre().rang()).isOne();
        assertThat(entrees(ici)).as("l'entrée gelée et celle qui la suit").isEqualTo(2);

        EpurateurDuJournal.EpurationDuJournal suivante = sous(ici, () -> epurateur().epurer(approuvee(ici,
                maintenant.plusSeconds(1)), maintenant.plusSeconds(1), Set.of(gele)));

        assertThat(suivante.entrees()).as("rien de plus tant que le gel tient").isZero();
        assertThat(suivante.ancre()).as("l'ancre précédente est reprise telle quelle").isEqualTo(faite.ancre());
    }

    @Test
    @DisplayName("ajout seul : sans épuration annoncée dans sa transaction, la base refuse de retirer une entrée")
    default void suppressionHorsEpurationRefusee() {
        IdentifiantEtablissement ici = etablissementNeuf();
        consigner(ici, "inf.ancien", null, ancien());

        assertThatThrownBy(() -> sous(ici, () -> jdbcDeLApplication().update(
                "delete from journal_utilisation where etablissement = ?", ici.code())))
                .hasMessageContaining("ajout seul");
        assertThat(entrees(ici)).isOne();
        assertThat(sous(ici, () -> ancres().ancre(ici))).as("aucune ancre : l'origine").isEqualTo(TeteDeChaine.origine());
    }
}
