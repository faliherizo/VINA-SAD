package ca.vinaitsolution.telesoin.domain.conservation;

import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.ICI;
import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.MAINTENANT;
import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.consignation;
import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.dossier;
import static ca.vinaitsolution.telesoin.domain.conservation.CalendrierEtGelsTest.journal;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Devis 16.19 (ADR-0092) — archiver à l'échéance : la règle, le repérage, l'approbation, le paquet, la lecture seule. */
@DisplayName("Archivage, conservation semi-active (ADR-0092)")
class ArchivageTest {

    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 11, 19);
    private static final ZoneId ZONE = ZoneId.of("America/Toronto");
    private static final String EMPREINTE = "ab".repeat(32);
    private static final CategorieDeConservation AUTRE_DOSSIER = new CategorieDeConservation(
            new IdentifiantValeur(UUID.randomUUID()), "Dossier SAD", true, Optional.of(ObjetConserve.DOSSIER_DE_L_USAGER));

    private final List<RegleDeConservation> regles = new ArrayList<>();
    private final List<GelDeConservation> gels = new ArrayList<>();
    private final List<FaitsDeLUsager> usagers = new ArrayList<>();
    private final Set<UUID> archives = new HashSet<>();
    private final List<CategorieDeConservation> categories = new ArrayList<>(List.of(dossier()));

    private static TermesDeLaRegle termes(int mois, ActionALEcheance action) {
        return new TermesDeLaRegle(DureeDeConservation.enMois(mois), PointDeDepart.INSCRIPTION, LocalDate.of(2020, 1, 1),
                "Calendrier approuvé, règle 100-01", action);
    }

    private void regle(CategorieDeConservation categorie, int mois, ActionALEcheance action) {
        regles.add(new CalendrierDeConservation(regles).consigner(categorie, termes(mois, action), consignation("admin.a")));
    }

    private UUID inscritLe(LocalDate jour) {
        UUID usager = UUID.randomUUID();
        Instant instant = jour.atStartOfDay(ZoneOffset.UTC).plusHours(12).toInstant();
        usagers.add(new FaitsDeLUsager(usager, instant, instant, Optional.empty()));
        return usager;
    }

    private Reperage reperer() {
        return RepereurDEcheances.reperer(new SituationDeLaConservation(new CalendrierDeConservation(regles), categories,
                gels, usagers, List.of(), AUJOURDHUI, ZONE, archives));
    }

    static PaquetScelle paquet(UUID identifiant) {
        return new PaquetScelle(identifiant, "dossier.zip", "ARCHIVE", 12, EMPREINTE, Optional.empty());
    }

    @Nested
    @DisplayName("Le calendrier dit « archiver »")
    class Calendrier {

        @Test
        @DisplayName("une version dit détruire par défaut, ou archiver, et le dit en clair")
        void action() {
            TermesDeLaRegle parDefaut = new TermesDeLaRegle(DureeDeConservation.enMois(24), PointDeDepart.INSCRIPTION,
                    LocalDate.of(2020, 1, 1), "Règle 1");
            assertThat(parDefaut.aLEcheance()).isEqualTo(ActionALEcheance.DETRUIRE);
            assertThat(ActionALEcheance.DETRUIRE.libelle()).isEqualTo("Détruire");
            assertThat(ActionALEcheance.ARCHIVER.libelle()).isEqualTo("Archiver (conservation semi-active)");

            regle(dossier(), 24, ActionALEcheance.ARCHIVER);
            RegleDeConservation archivee = regles.getFirst();
            assertThat(archivee.archive()).isTrue();
            assertThat(archivee.enClair()).isEqualTo("24 mois après « Inscription de l'usager », puis archiver");
            assertThat(new RegleDeConservation(archivee.consignation(), archivee.categorie(), 2, parDefaut).archive())
                    .isFalse();
            assertThat(new RegleDeConservation(archivee.consignation(), archivee.categorie(), 2, new TermesDeLaRegle(
                    DureeDeConservation.conservationPermanente(), PointDeDepart.INSCRIPTION, LocalDate.of(2020, 1, 1),
                    "Règle 2", ActionALEcheance.ARCHIVER)).enClair()).endsWith(", puis archiver");
        }

        @Test
        @DisplayName("une version porte toujours ce qui se fait à l'échéance")
        void actionObligatoire() {
            assertThatThrownBy(() -> termes(24, null)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("ce qui se fait à l'échéance");
        }

        @Test
        @DisplayName("seul le dossier d'un usager s'archive : ni le journal, ni des pièces jointes")
        void seulLeDossier() {
            CalendrierDeConservation calendrier = new CalendrierDeConservation(List.of());
            TermesDeLaRegle journalArchive = new TermesDeLaRegle(DureeDeConservation.enMois(24),
                    PointDeDepart.DATE_DE_L_ENTREE, LocalDate.of(2020, 1, 1), "Règle 2", ActionALEcheance.ARCHIVER);
            assertThatThrownBy(() -> calendrier.consigner(journal(), journalArchive, consignation("admin.a")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Seul le dossier d'un usager s'archive");
            CategorieDeConservation photos = new CategorieDeConservation(new IdentifiantValeur(UUID.randomUUID()),
                    "Photos", true, Optional.of(ObjetConserve.PIECES_JOINTES), Optional.of("PHOTO"));
            TermesDeLaRegle piecesArchivees = new TermesDeLaRegle(DureeDeConservation.enMois(24),
                    PointDeDepart.DATE_DU_DEPOT, LocalDate.of(2020, 1, 1), "Règle 3", ActionALEcheance.ARCHIVER);
            assertThatThrownBy(() -> calendrier.consigner(photos, piecesArchivees, consignation("admin.a")))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThat(calendrier.consigner(dossier(), termes(24, ActionALEcheance.ARCHIVER), consignation("admin.a"))
                    .archive()).isTrue();
        }
    }

    @Nested
    @DisplayName("Repérage")
    class Reperer {

        @Test
        @DisplayName("un dossier échu sous une règle « archiver » est proposé à l'archivage, non à la destruction")
        void archivage() {
            regle(dossier(), 24, ActionALEcheance.ARCHIVER);
            UUID usager = inscritLe(LocalDate.of(2020, 1, 1));

            Reperage reperage = reperer();

            assertThat(reperage.dossiers()).singleElement().satisfies(element -> {
                assertThat(element.aLEcheance()).isEqualTo(ActionALEcheance.ARCHIVER);
                assertThat(element.usager()).contains(usager);
                assertThat(element.fondement()).contains("puis archiver");
            });
            assertThat(reperage.dossierEchu(usager, ActionALEcheance.ARCHIVER)).isTrue();
            assertThat(reperage.dossierEchu(usager)).as("pas à détruire").isFalse();
        }

        @Test
        @DisplayName("une seule règle « archiver » parmi celles du dossier suffit : prudence, l'archivage conserve")
        void prudence() {
            categories.add(AUTRE_DOSSIER);
            regle(dossier(), 24, ActionALEcheance.DETRUIRE);
            regle(AUTRE_DOSSIER, 12, ActionALEcheance.ARCHIVER);
            inscritLe(LocalDate.of(2020, 1, 1));

            assertThat(reperer().dossiers()).singleElement()
                    .satisfies(element -> assertThat(element.aLEcheance()).isEqualTo(ActionALEcheance.ARCHIVER));
        }

        @Test
        @DisplayName("un dossier déjà archivé n'est pas proposé à nouveau; la raison le dit")
        void dejaArchive() {
            regle(dossier(), 24, ActionALEcheance.ARCHIVER);
            archives.add(inscritLe(LocalDate.of(2020, 1, 1)));

            Reperage reperage = reperer();

            assertThat(reperage.dossiers()).isEmpty();
            assertThat(reperage.raisons()).contains("1 dossier(s) échu(s) déjà archivé(s) : en conservation semi-active.");
        }

        @Test
        @DisplayName("un dossier archivé redevient destructible si toutes ses règles disent « détruire »")
        void archiveADetruire() {
            regle(dossier(), 24, ActionALEcheance.DETRUIRE);
            UUID usager = inscritLe(LocalDate.of(2020, 1, 1));
            archives.add(usager);

            assertThat(reperer().dossierEchu(usager)).isTrue();
        }

        @Test
        @DisplayName("le gel d'un usager retient aussi son archivage")
        void gel() {
            regle(dossier(), 24, ActionALEcheance.ARCHIVER);
            UUID usager = inscritLe(LocalDate.of(2020, 1, 1));
            gels.add(GelDeConservation.surLUsager(UUID.randomUUID(), ICI, usager,
                    new ActeDeGel("Plainte", "Commissaire aux plaintes", "admin.a", MAINTENANT)));

            assertThat(reperer().dossiers()).isEmpty();
        }

        @Test
        @DisplayName("la situation exige l'ensemble des dossiers archivés")
        void situationComplete() {
            assertThatThrownBy(() -> new SituationDeLaConservation(new CalendrierDeConservation(List.of()), List.of(),
                    List.of(), List.of(), List.of(), AUJOURDHUI, ZONE, null)).isInstanceOf(RegleMetierViolee.class);
            assertThat(new SituationDeLaConservation(new CalendrierDeConservation(List.of()), List.of(), List.of(),
                    List.of(), List.of(), AUJOURDHUI, ZONE).archives()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Proposition et approbation")
    class Approbation {

        private final UUID usager = UUID.randomUUID();

        @Test
        @DisplayName("un élément « archiver » ne vise que le dossier d'un usager")
        void element() {
            ElementDEpuration archivage = ElementDEpuration.archivage(usager, AUJOURDHUI, "version 1");
            assertThat(archivage.objet()).isEqualTo(ObjetConserve.DOSSIER_DE_L_USAGER);
            assertThat(archivage.viseLeDossier(usager, ActionALEcheance.ARCHIVER)).isTrue();
            assertThat(archivage.viseLeDossier(usager, ActionALEcheance.DETRUIRE)).isFalse();
            assertThat(archivage.viseLeDossier(UUID.randomUUID(), ActionALEcheance.ARCHIVER)).isFalse();
            assertThat(ElementDEpuration.journal(AUJOURDHUI, 3, "version 1")
                    .viseLeDossier(usager, ActionALEcheance.DETRUIRE)).isFalse();
            assertThat(ElementDEpuration.dossier(usager, AUJOURDHUI, "v").aLEcheance()).isEqualTo(ActionALEcheance.DETRUIRE);

            assertThatThrownBy(() -> new ElementDEpuration(ObjetConserve.JOURNAL_D_UTILISATION, Optional.empty(),
                    AUJOURDHUI, 3, "version 1", Optional.empty(), ActionALEcheance.ARCHIVER))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Seul le dossier d'un usager s'archive");
            assertThatThrownBy(() -> new ElementDEpuration(ObjetConserve.DOSSIER_DE_L_USAGER, Optional.of(usager),
                    AUJOURDHUI, 1, "version 1", Optional.empty(), null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("l'approbation d'un archivage ouvre le paquet d'archive, jamais la destruction du dossier")
        void cloisonnee() {
            EpurationApprouvee approbation = PropositionDEpuration.proposer(consignation("ordonnanceur"),
                    List.of(ElementDEpuration.archivage(usager, AUJOURDHUI, "version 1")))
                    .approuver("admin.b", MAINTENANT, Optional.empty());

            assertThat(approbation.archive(usager)).isTrue();
            assertThat(approbation.vise(usager)).isFalse();
            assertThat(approbation.viseDesPieces(usager)).isFalse();
            assertThat(approbation.archive(UUID.randomUUID())).isFalse();
            assertThat(approbation.etablissement()).isEqualTo(ICI);
            assertThat(approbation.approuveePar()).isEqualTo("admin.b");
        }

        @Test
        @DisplayName("l'approbation d'une destruction n'ouvre pas l'archivage")
        void destruction() {
            EpurationApprouvee approbation = PropositionDEpuration.proposer(consignation("ordonnanceur"),
                    List.of(ElementDEpuration.dossier(usager, AUJOURDHUI, "version 1")))
                    .approuver("admin.b", MAINTENANT, Optional.empty());

            assertThat(approbation.vise(usager)).isTrue();
            assertThat(approbation.archive(usager)).isFalse();
        }
    }

    @Nested
    @DisplayName("Paquet scellé et rapport")
    class PaquetEtRapport {

        @Test
        @DisplayName("un paquet a un nom, un format, des octets et une empreinte SHA-256; il dit s'il est chiffré")
        void paquetValide() {
            UUID identifiant = UUID.randomUUID();
            assertThat(paquet(identifiant).estChiffre()).isFalse();
            assertThat(new PaquetScelle(identifiant, "dossier.zip.gpg", "ARCHIVE", 12, EMPREINTE, Optional.of("A".repeat(40)))
                    .estChiffre()).isTrue();
            assertThatThrownBy(() -> new PaquetScelle(null, "d.zip", "ARCHIVE", 1, EMPREINTE, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PaquetScelle(identifiant, null, "ARCHIVE", 1, EMPREINTE, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PaquetScelle(identifiant, " ", "ARCHIVE", 1, EMPREINTE, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PaquetScelle(identifiant, "d.zip", null, 1, EMPREINTE, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PaquetScelle(identifiant, "d.zip", " ", 1, EMPREINTE, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PaquetScelle(identifiant, "d.zip", "ARCHIVE", 1, EMPREINTE, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PaquetScelle(identifiant, "d.zip", "ARCHIVE", 0, EMPREINTE, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("jamais vide");
            assertThatThrownBy(() -> new PaquetScelle(identifiant, "d.zip", "ARCHIVE", 1, null, Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PaquetScelle(identifiant, "d.zip", "ARCHIVE", 1, "ABC", Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("le rapport nomme le paquet d'un dossier archivé, et de lui seul")
        void rapport() {
            PaquetScelle paquet = paquet(UUID.randomUUID());
            RapportDEpuration.Resultat archive = RapportDEpuration.Resultat.archive(1, "Dossier archivé", paquet);
            assertThat(archive.issue()).isEqualTo(IssueDeLEpuration.ARCHIVE);
            assertThat(archive.issue().libelle()).isEqualTo("Archivé");
            assertThat(archive.paquet()).contains(paquet);
            assertThat(archive.effaces()).isEmpty();
            assertThat(archive.instruction()).isEmpty();
            RapportDEpuration rapport = new RapportDEpuration(UUID.randomUUID(), ICI, "admin.b", MAINTENANT, MAINTENANT,
                    List.of(archive, RapportDEpuration.Resultat.epargne(2, "Gel")));
            assertThat(rapport.compter(IssueDeLEpuration.ARCHIVE)).isOne();

            assertThatThrownBy(() -> new RapportDEpuration.Resultat(1, IssueDeLEpuration.ARCHIVE, "Archivé",
                    Optional.empty(), Optional.empty(), List.of(), Optional.empty()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("nomme son paquet");
            assertThatThrownBy(() -> new RapportDEpuration.Resultat(1, IssueDeLEpuration.EPARGNE, "Épargné",
                    Optional.empty(), Optional.empty(), List.of(), Optional.of(paquet)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RapportDEpuration.Resultat(1, IssueDeLEpuration.EPARGNE, "Épargné",
                    Optional.empty(), Optional.empty(), List.of(), null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un dossier archivé nomme son usager, l'épuration qui l'a ordonné et son paquet")
        void dossierArchive() {
            UUID identifiant = UUID.randomUUID();
            Consignation archivage = new Consignation(identifiant, ICI, "admin.b", MAINTENANT);
            UUID usager = UUID.randomUUID();
            UUID proposition = UUID.randomUUID();
            DossierArchive archive = new DossierArchive(archivage, usager, proposition, 1, paquet(identifiant));
            assertThat(archive.usager()).isEqualTo(usager);

            assertThatThrownBy(() -> new DossierArchive(null, usager, proposition, 1, paquet(identifiant)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DossierArchive(archivage, null, proposition, 1, paquet(identifiant)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DossierArchive(archivage, usager, null, 1, paquet(identifiant)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DossierArchive(archivage, usager, proposition, 1, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DossierArchive(archivage, usager, proposition, 0, paquet(identifiant)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("rang");
            assertThatThrownBy(() -> new DossierArchive(archivage, usager, proposition, 1, paquet(UUID.randomUUID())))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("identifiant de son paquet");
        }
    }

    @Nested
    @DisplayName("Lecture seule")
    class LectureSeule {

        @Test
        @DisplayName("un dossier archivé admet la lecture et la gouvernance de sa conservation, rien d'autre")
        void actesAdmis() {
            assertThat(LectureSeuleDesArchives.admet(ActeJournalise.CONSULTER_DOSSIER)).isTrue();
            assertThat(LectureSeuleDesArchives.admet(ActeJournalise.TELECHARGER_UNE_PIECE_JOINTE)).isTrue();
            assertThat(LectureSeuleDesArchives.admet(ActeJournalise.EXPORTER_LE_DOSSIER_D_UN_USAGER)).isTrue();
            assertThat(LectureSeuleDesArchives.admet(ActeJournalise.LIRE_UN_MESSAGE_D_INTERFACE)).isTrue();
            assertThat(LectureSeuleDesArchives.admet(ActeJournalise.TELECHARGER_UNE_ARCHIVE)).isTrue();
            assertThat(LectureSeuleDesArchives.admet(ActeJournalise.POSER_UN_GEL)).isTrue();
            assertThat(LectureSeuleDesArchives.admet(ActeJournalise.LEVER_UN_GEL)).isTrue();
            assertThat(LectureSeuleDesArchives.admet(ActeJournalise.POSER_UNE_QUESTION)).isTrue();

            assertThat(LectureSeuleDesArchives.admet(ActeJournalise.DEPOSER_UNE_PIECE_JOINTE)).isFalse();
            assertThat(LectureSeuleDesArchives.admet(ActeJournalise.MODIFIER_LA_FICHE_USAGER)).isFalse();
            assertThat(LectureSeuleDesArchives.admet(ActeJournalise.CONSIGNER_INTERVENTION)).isFalse();
            assertThat(LectureSeuleDesArchives.admet(ActeJournalise.INSCRIRE_USAGER)).isFalse();
        }

        @Test
        @DisplayName("le refus est une exception métier typée, qui dit pourquoi")
        void refus() {
            assertThat(new DossierArchiveEnLectureSeule()).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("archivé").hasMessageContaining("lecture seule");
        }

        @Test
        @DisplayName("sans registre des archives, aucun dossier n'est en lecture seule")
        void aucun() {
            IdentifiantEtablissement ici = ICI;
            assertThat(DossiersEnLectureSeule.AUCUN.estArchive(ici, new IdentifiantUsager(UUID.randomUUID()))).isFalse();
            assertThat(DossiersEnLectureSeule.AUCUN.archives(ici)).isEmpty();
        }

        @Test
        @DisplayName("la liste courante écarte les dossiers archivés; le filtre « archivés » ne montre qu'eux")
        void restriction() {
            IdentifiantUsager archive = new IdentifiantUsager(UUID.randomUUID());
            IdentifiantUsager courant = new IdentifiantUsager(UUID.randomUUID());
            DepotUsagers.Restriction hors = DepotUsagers.Restriction.hors(Set.of(archive));
            DepotUsagers.Restriction parmi = DepotUsagers.Restriction.parmi(Set.of(archive));

            assertThat(hors.retient(courant)).isTrue();
            assertThat(hors.retient(archive)).isFalse();
            assertThat(parmi.retient(archive)).isTrue();
            assertThat(parmi.retient(courant)).isFalse();
            assertThat(parmi.parmi()).isTrue();
            assertThat(hors.usagers()).containsExactly(archive);
        }
    }
}
