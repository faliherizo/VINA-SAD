package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.conservation.ActeDeGel;
import ca.vinaitsolution.telesoin.domain.conservation.ActionALEcheance;
import ca.vinaitsolution.telesoin.domain.conservation.DossierArchive;
import ca.vinaitsolution.telesoin.domain.conservation.DureeDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.ElementDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.GelDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.PaquetScelle;
import ca.vinaitsolution.telesoin.domain.conservation.PointDeDepart;
import ca.vinaitsolution.telesoin.domain.conservation.PropositionDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.RapportDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.RegleDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.TermesDeLaRegle;
import ca.vinaitsolution.telesoin.domain.donnees.AccuseDeReception;
import ca.vinaitsolution.telesoin.domain.donnees.AlgorithmeDeLaCle;
import ca.vinaitsolution.telesoin.domain.donnees.CibleDeLaDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.CleDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.CleEnregistree;
import ca.vinaitsolution.telesoin.domain.donnees.Conservation;
import ca.vinaitsolution.telesoin.domain.donnees.DemandeDeTransmission;
import ca.vinaitsolution.telesoin.domain.donnees.Effacement;
import ca.vinaitsolution.telesoin.domain.donnees.EmpreinteDeCle;
import ca.vinaitsolution.telesoin.domain.donnees.FichierDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.FinDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.InstructionDeDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.JournalDEffacement;
import ca.vinaitsolution.telesoin.domain.donnees.OperationDEffacement;
import ca.vinaitsolution.telesoin.domain.donnees.RemiseDeFinDeContrat;
import ca.vinaitsolution.telesoin.domain.donnees.TermesDeLInstruction;
import ca.vinaitsolution.telesoin.domain.donnees.TermesDeLaDemande;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Décisions locales des adaptateurs JPA du lot h-11 (conservation, réversibilité, destruction; US-609-h11, ADR-0229)
 * que les SGBD n'éprouvent pas à coup sûr : un refus d'unicité, qu'une course entre deux gestes peut seule provoquer,
 * devient le même refus métier que la lecture préalable; tout autre refus de la base reste une erreur. L'écriture, la
 * relecture et la concurrence réelle sont éprouvées par les suites de contrat sur les deux SGBD. L'identifiant que
 * Spring Data voit de chaque entité est celui de sa clé primaire.
 */
@DisplayName("Entités et adaptateurs JPA de la conservation : identifiants, refus d'unicité d'une course, autres refus")
class EntitesDeLaConservationEtDeLaDestructionJpaTest {

    private static final Instant LE = Instant.parse("2026-12-13T15:00:00Z");
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("H11-ICI");
    private static final DataIntegrityViolationException UNICITE = new DataIntegrityViolationException("unicité",
            new SQLException("doublon", "23505"));
    private static final DataIntegrityViolationException VERIFICATION = new DataIntegrityViolationException(
            "vérification", new SQLException("ck", "23514"));

    private static Consignation consignation(UUID identifiant) {
        return new Consignation(identifiant, ICI, "admin.h11", LE);
    }

    private static String motif(Throwable refus) {
        return ((RegleMetierViolee) refus).motif().orElseThrow().cle();
    }

    private static DossierArchive archive() {
        UUID paquet = UUID.randomUUID();
        return new DossierArchive(consignation(paquet), UUID.randomUUID(), UUID.randomUUID(), 1,
                new PaquetScelle(paquet, "dossier.zip", "ARCHIVE", 10, "d".repeat(64), Optional.empty()));
    }

    private static RegleDeConservation regle() {
        return new RegleDeConservation(consignation(UUID.randomUUID()), new IdentifiantValeur(UUID.randomUUID()), 1,
                new TermesDeLaRegle(DureeDeConservation.enMois(12), PointDeDepart.INSCRIPTION, LocalDate.of(2027, 1, 1),
                        "Calendrier", ActionALEcheance.DETRUIRE));
    }

    private static GelDeConservation leve() {
        return GelDeConservation.surLUsager(UUID.randomUUID(), ICI, UUID.randomUUID(),
                new ActeDeGel("Litige", "Cour", "admin.h11", LE)).lever(new ActeDeGel("Réglé", "Cour", "admin", LE));
    }

    private static PropositionDEpuration decidee() {
        return PropositionDEpuration.proposer(consignation(UUID.randomUUID()), List.of(ElementDEpuration.journal(
                LocalDate.of(2025, 1, 1), 1, "Journal"))).refuser("admin.autre", LE, "Trop tôt");
    }

    @Test
    @DisplayName("archives : une course perdue est le refus « déjà archivé »; un autre refus de la base reste une erreur")
    void archivage() {
        ArchivesRepository archives = mock(ArchivesRepository.class);
        when(archives.saveAndFlush(any())).thenThrow(UNICITE).thenThrow(VERIFICATION);
        DepotArchivesJpa depot = new DepotArchivesJpa(archives);

        assertThatThrownBy(() -> depot.archiver(archive())).satisfies(refus -> assertThat(motif(refus))
                .isEqualTo("refus.infrastructure.conservation.dossier-usager-deja-archive"));
        assertThatThrownBy(() -> depot.archiver(archive())).isSameAs(VERIFICATION);
    }

    @Test
    @DisplayName("calendrier : une course perdue est le refus de version; un autre refus de la base reste une erreur")
    void calendrier() {
        ReglesDeConservationRepository regles = mock(ReglesDeConservationRepository.class);
        when(regles.existsByEtablissementAndCategorieValeurIdAndVersion(anyString(), any(), anyInt())).thenReturn(false);
        when(regles.saveAndFlush(any())).thenThrow(UNICITE).thenThrow(VERIFICATION);
        DepotCalendrierDeConservationJpa depot = new DepotCalendrierDeConservationJpa(regles);

        assertThatThrownBy(() -> depot.ajouter(regle())).satisfies(refus -> assertThat(motif(refus))
                .isEqualTo("refus.infrastructure.conservation.autre-version-regle-vient-etre-consignee-relisez"));
        assertThatThrownBy(() -> depot.ajouter(regle())).isSameAs(VERIFICATION);
    }

    @Test
    @DisplayName("gels : une levée perdue est le refus de levée concurrente; un autre refus de la base reste une erreur")
    void levee() {
        LeveesDeGelRepository levees = mock(LeveesDeGelRepository.class);
        when(levees.saveAndFlush(any())).thenThrow(UNICITE).thenThrow(VERIFICATION);
        DepotGelsDeConservationJpa depot = new DepotGelsDeConservationJpa(mock(GelsDeConservationRepository.class),
                levees);

        assertThatThrownBy(() -> depot.lever(leve())).satisfies(refus -> assertThat(motif(refus))
                .isEqualTo("refus.infrastructure.conservation.gel-vient-etre-leve-autre-personne"));
        assertThatThrownBy(() -> depot.lever(leve())).isSameAs(VERIFICATION);
    }

    @Test
    @DisplayName("épurations : une décision perdue est le refus de décision concurrente; un autre refus reste une erreur")
    void decision() {
        DecisionsDEpurationRepository decisions = mock(DecisionsDEpurationRepository.class);
        when(decisions.saveAndFlush(any())).thenThrow(UNICITE).thenThrow(VERIFICATION);
        DepotEpurationsJpa depot = new DepotEpurationsJpa(mock(PropositionsDEpurationRepository.class),
                mock(ElementsDEpurationRepository.class), decisions, mock(RapportsDesEpurations.class));

        assertThatThrownBy(() -> depot.decider(decidee())).satisfies(refus -> assertThat(motif(refus))
                .isEqualTo("refus.infrastructure.conservation.proposition-vient-etre-decidee-autre-personne"));
        assertThatThrownBy(() -> depot.decider(decidee())).isSameAs(VERIFICATION);
    }

    @Test
    @DisplayName("chaque entité rend, comme identifiant, la valeur de sa clé primaire")
    void identifiantDeLaClePrimaire() {
        UUID un = UUID.randomUUID();
        UUID deux = UUID.randomUUID();
        Empreinte empreinte = new Empreinte("a".repeat(64));
        DossierArchive archive = archive();
        RegleDeConservation regle = regle();
        InstructionDeDestruction instruction = new InstructionDeDestruction(consignation(un), new TermesDeLInstruction(
                CibleDeLaDestruction.usager(deux), "Marie Côté", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 9)));
        DemandeDeTransmission demande = DemandeDeTransmission.consigner(consignation(deux), new TermesDeLaDemande(
                "Dossiers", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)), Clock.fixed(LE, ZoneId.of("UTC")));

        assertThat(AccuseDeFinDeContratJpa.de("H11-ICI", new AccuseDeReception(LE, "Marie", "Archives")).getId())
                .isEqualTo("H11-ICI");
        assertThat(RemiseDeFinDeContratJpa.de("H11-ICI", new RemiseDeFinDeContrat(un, empreinte, LE, "exploitation",
                "Dépôt")).getId()).isEqualTo("H11-ICI");
        assertThat(FinDeContratJpa.de(FinDeContrat.engager(ICI, "exploitation", Optional.empty(),
                Clock.fixed(LE, ZoneId.of("UTC")))).getId()).isEqualTo("H11-ICI");
        assertThat(CleDuDestinataireJpa.de(un, new CleEnregistree(ICI, new CleDuDestinataire(new EmpreinteDeCle(
                "0123456789ABCDEF0123456789ABCDEF01234567"), AlgorithmeDeLaCle.RSA, 4096, "armure"), "admin", LE))
                .getId()).isEqualTo(un);
        assertThat(DemandeDeTransmissionJpa.de(demande).getId()).isEqualTo(deux);
        assertThat(DossierArchiveJpa.de(archive).getId()).isEqualTo(archive.consignation().identifiant());
        assertThat(RegleDeConservationJpa.de(regle).getId()).isEqualTo(regle.consignation().identifiant());
        assertThat(ElementDEpurationJpa.de(un, 2, "H11-ICI", ElementDEpuration.journal(LocalDate.of(2025, 1, 1), 3,
                "Journal")).getId()).isEqualTo(new RangDansLaProposition(un, 2));
        assertThat(ElementEffaceDEpurationJpa.de(un, 2, 1, "H11-ICI", deux).getId())
                .isEqualTo(new OrdreDansLeResultat(un, 2, 1));
        assertThat(ResultatDEpurationJpa.de(un, "H11-ICI", RapportDEpuration.Resultat.epargne(3, "Gelé")).getId())
                .isEqualTo(new RangDansLaProposition(un, 3));
        assertThat(RapportDEpurationJpa.de(new RapportDEpuration(un, ICI, "admin", LE, LE, List.of())).getId())
                .isEqualTo(un);
        assertThat(FichierDuPaquetJpa.de(un, new FichierDuPaquet("manifeste.json", 0, 10, empreinte)).getId())
                .isEqualTo(new FichierDuPaquetJpa.Cle(un, "manifeste.json"));
        assertThat(PieceViseeParDestructionJpa.de(un, deux, "H11-ICI", un).getId())
                .isEqualTo(new PieceViseeParDestructionJpa.Cle(un, deux));
        assertThat(TableDuJournalDEffacementJpa.conservee(un, "H11-ICI", new Conservation("journal_utilisation",
                "chaîne")).getId()).isEqualTo(new TableDuJournalDEffacementJpa.Cle(un, "journal_utilisation"));
        assertThat(JournalDEffacementJpa.de(JournalDEffacement.etablir(instruction, "exploitation", new Effacement(
                List.of(new OperationDEffacement("usager", 1, empreinte, 0)), List.of(), LE, LE), ZoneId.of("UTC")))
                .getId()).isEqualTo(un);
    }

    @Test
    @DisplayName("présence et échecs du flux : entités lues par JPQL seul, clé déclarée à JPA par ses composantes")
    void entitesSansLectureDeLigne() {
        assertThat(new PresenceTempsReelJpa()).isNotNull();
        assertThat(new EchecDuFluxJpa()).isNotNull();
        assertThat(new PresenceTempsReelJpa.Cle("instance", "session"))
                .isEqualTo(new PresenceTempsReelJpa.Cle("instance", "session"))
                .isNotEqualTo(new PresenceTempsReelJpa.Cle("instance", "autre"));
        assertThat(new EchecDuFluxJpa.Cle("empreinte", LE)).isEqualTo(new EchecDuFluxJpa.Cle("empreinte", LE))
                .isNotEqualTo(new EchecDuFluxJpa.Cle("empreinte", LE.plusSeconds(1)));
    }
}
