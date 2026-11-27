package ca.vinaitsolution.telesoin.application.conservation;

import static ca.vinaitsolution.telesoin.application.conservation.MondeDeLaConservation.DOSSIER;
import static ca.vinaitsolution.telesoin.application.conservation.MondeDeLaConservation.HORLOGE;
import static ca.vinaitsolution.telesoin.application.conservation.MondeDeLaConservation.ICI;
import static ca.vinaitsolution.telesoin.application.conservation.MondeDeLaConservation.administration;
import static ca.vinaitsolution.telesoin.application.conservation.MondeDeLaConservation.intervenante;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.conservation.EpurerSelonLeCalendrier.VueEpuration;
import ca.vinaitsolution.telesoin.application.conservation.EpurerSelonLeCalendrier.VueResultat;
import ca.vinaitsolution.telesoin.application.conservation.GererLeCalendrierDeConservation.NouvelleRegle;
import ca.vinaitsolution.telesoin.application.conservation.GererLesGelsDeConservation.Motifs;
import ca.vinaitsolution.telesoin.domain.conservation.ActionALEcheance;
import ca.vinaitsolution.telesoin.domain.conservation.DossierArchive;
import ca.vinaitsolution.telesoin.domain.conservation.DossierArchiveEnLectureSeule;
import ca.vinaitsolution.telesoin.domain.conservation.EpurationApprouvee;
import ca.vinaitsolution.telesoin.domain.conservation.LieuDArchivage;
import ca.vinaitsolution.telesoin.domain.conservation.PaquetScelle;
import ca.vinaitsolution.telesoin.domain.conservation.PointDeDepart;
import ca.vinaitsolution.telesoin.domain.conservation.PropositionDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.ReglesDArchivage;
import ca.vinaitsolution.telesoin.domain.donnees.AlgorithmeDeLaCle;
import ca.vinaitsolution.telesoin.domain.donnees.ArchiveChiffree;
import ca.vinaitsolution.telesoin.domain.donnees.ChiffrementDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.CleDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.CleEnregistree;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.donnees.EmpreinteDeCle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Devis 16.19 (ADR-0092) — archiver à l'échéance : proposer, approuver, sceller, relire; lecture seule. */
@DisplayName("Archivage, conservation semi-active : cas d'utilisation (ADR-0092)")
class ArchivageApplicationTest {

    private static final EmpreinteDeCle CLE = new EmpreinteDeCle("A".repeat(40));

    private final MondeDeLaConservation monde = new MondeDeLaConservation();
    private final ContexteAutorisation adminA = administration("admin.a");
    private final ContexteAutorisation adminB = administration("admin.b");

    private void regleDArchivage() {
        monde.calendrier.consigner(adminA, new NouvelleRegle(DOSSIER.id().valeur(), 24, false,
                PointDeDepart.INSCRIPTION, LocalDate.of(2020, 1, 1), "Calendrier approuvé, règle 100-12",
                ActionALEcheance.ARCHIVER));
    }

    private VueEpuration proposerEtApprouver() {
        VueEpuration proposee = monde.epurer.proposer(adminA);
        return monde.epurer.approuver(adminB, proposee.identifiant(), null);
    }

    private void enregistrerUneCle() {
        monde.cles.add(new CleEnregistree(ICI, new CleDuDestinataire(CLE, AlgorithmeDeLaCle.RSA, 4096, "armure"),
                "admin.a", HORLOGE.instant()));
    }

    @Nested
    @DisplayName("Calendrier")
    class Calendrier {

        @Test
        @DisplayName("une version dit « archiver »; vide, elle détruit; l'écran offre les deux sorts")
        void action() {
            regleDArchivage();
            GererLeCalendrierDeConservation.VueCalendrier vue = monde.calendrier.consulter(adminA);
            GererLeCalendrierDeConservation.VueRegle enVigueur = vue.categories().getFirst().enVigueur();
            assertThat(enVigueur.aLEcheance()).isEqualTo("ARCHIVER");
            assertThat(enVigueur.aLEcheanceEnClair()).isEqualTo("Archiver (conservation semi-active)");
            assertThat(vue.actionsALEcheance()).extracting(GererLeCalendrierDeConservation.VueActionALEcheance::code)
                    .containsExactly("DETRUIRE", "ARCHIVER");

            monde.calendrier.consigner(adminA, new NouvelleRegle(DOSSIER.id().valeur(), 36, false,
                    PointDeDepart.INSCRIPTION, LocalDate.of(2021, 1, 1), "Calendrier révisé"));
            assertThat(monde.calendrier.consulter(adminA).categories().getFirst().enVigueur().aLEcheance())
                    .isEqualTo("DETRUIRE");
        }
    }

    @Nested
    @DisplayName("Exécution")
    class Execution {

        @Test
        @DisplayName("le dossier échu est scellé, rangé à l'entrepôt, marqué archivé; il n'est pas détruit")
        void archive() {
            regleDArchivage();
            UUID usager = monde.inscrire(LocalDate.of(2020, 1, 1));

            VueEpuration proposee = monde.epurer.proposer(adminA);
            assertThat(proposee.elements()).singleElement().satisfies(element -> {
                assertThat(element.aLEcheance()).isEqualTo("ARCHIVER");
                assertThat(element.aLEcheanceEnClair()).isEqualTo("Archiver (conservation semi-active)");
            });
            VueEpuration faite = monde.epurer.approuver(adminB, proposee.identifiant(), null);

            assertThat(monde.present(usager)).as("le dossier demeure").isTrue();
            assertThat(monde.instructions).as("aucune destruction").isEmpty();
            assertThat(faite.rapport().archives()).isOne();
            assertThat(faite.rapport().detruits()).isZero();
            VueResultat resultat = faite.rapport().resultats().getFirst();
            assertThat(resultat.issue()).isEqualTo("ARCHIVE");
            assertThat(resultat.issueEnClair()).isEqualTo("Archivé");
            assertThat(resultat.detail()).contains(usager.toString(), "lecture seule", "non chiffré",
                    resultat.paquet().empreinte());
            assertThat(resultat.paquet().chiffre()).isFalse();
            assertThat(resultat.paquet().format()).isEqualTo("ARCHIVE");
            assertThat(resultat.paquet().nomDuFichier()).isEqualTo("dossier-" + usager + ".zip");
            assertThat(monde.entrepot.nombre()).isOne();
            DossierArchive archive = monde.archives.getFirst();
            assertThat(archive.usager()).isEqualTo(usager);
            assertThat(archive.proposition()).isEqualTo(proposee.identifiant());
            assertThat(archive.rang()).isOne();
            assertThat(archive.consignation().par()).isEqualTo("admin.b");
            assertThat(monde.epurer.lister(adminA).getFirst().archives()).isOne();
        }

        @Test
        @DisplayName("une clé du destinataire enregistrée : le paquet est chiffré en OpenPGP, nommé .gpg")
        void chiffre() {
            regleDArchivage();
            UUID usager = monde.inscrire(LocalDate.of(2020, 1, 1));
            enregistrerUneCle();

            VueResultat resultat = proposerEtApprouver().rapport().resultats().getFirst();

            assertThat(resultat.paquet().chiffre()).isTrue();
            assertThat(resultat.paquet().nomDuFichier()).endsWith(".zip.gpg");
            assertThat(resultat.detail()).contains("chiffré pour la clé " + CLE.valeur());
            ConsulterLesArchives.Paquet relu = monde.consulterLesArchives.telecharger(adminA, new IdentifiantUsager(usager));
            assertThat(new String(relu.octets(), StandardCharsets.UTF_8)).startsWith("PGP[").endsWith("]");
            assertThat(relu.typeDuContenu()).isEqualTo("application/pgp-encrypted");
        }

        @Test
        @DisplayName("un gel posé depuis la proposition épargne le dossier, sans paquet")
        void gelEpargne() {
            regleDArchivage();
            UUID usager = monde.inscrire(LocalDate.of(2020, 1, 1));
            VueEpuration proposee = monde.epurer.proposer(adminA);
            monde.gelsDeConservation.gelerLUsager(adminA, new IdentifiantUsager(usager),
                    new Motifs("Plainte", "Commissaire aux plaintes"));

            VueEpuration faite = monde.epurer.approuver(adminB, proposee.identifiant(), null);

            assertThat(faite.rapport().resultats().getFirst().issue()).isEqualTo("EPARGNE");
            assertThat(faite.rapport().resultats().getFirst().detail()).contains("gel");
            assertThat(faite.rapport().resultats().getFirst().paquet()).isNull();
            assertThat(monde.archives).isEmpty();
        }

        @Test
        @DisplayName("un dossier archivé depuis la proposition est épargné : il ne s'archive pas deux fois")
        void dejaArchive() {
            regleDArchivage();
            monde.inscrire(LocalDate.of(2020, 1, 1));
            VueEpuration premiere = monde.epurer.proposer(adminA);
            monde.epurer.approuver(adminB, premiere.identifiant(), null);
            // Une seconde proposition, faite à la main avant que la première ne s'exécute, rejouée ici.
            monde.propositions.add(PropositionDEpuration.proposer(new Consignation(UUID.randomUUID(), ICI, "admin.a",
                    HORLOGE.instant().minusSeconds(60)), monde.propositions.getFirst().elements()));

            VueEpuration seconde = monde.epurer.approuver(adminB, monde.propositions.getLast().consignation()
                    .identifiant(), null);

            assertThat(seconde.rapport().resultats().getFirst().issue()).isEqualTo("EPARGNE");
            assertThat(seconde.rapport().resultats().getFirst().detail()).contains("déjà archivé");
            assertThat(monde.archives).hasSize(1);
            assertThatThrownBy(() -> monde.epurer.proposer(adminA)).hasMessageContaining("déjà archivé");
        }

        @Test
        @DisplayName("un dossier détruit depuis la proposition est épargné, et le rapport le dit")
        void detruitDepuis() {
            regleDArchivage();
            UUID usager = monde.inscrire(LocalDate.of(2020, 1, 1));
            VueEpuration proposee = monde.epurer.proposer(adminA);
            monde.usagers.get(ICI).remove(usager);

            VueEpuration faite = monde.epurer.approuver(adminB, proposee.identifiant(), null);

            assertThat(faite.rapport().resultats().getFirst().detail()).contains("n'existe plus");
        }

        @Test
        @DisplayName("un export en panne : l'élément échoue, sans paquet ni marque d'archive")
        void panne() {
            regleDArchivage();
            monde.inscrire(LocalDate.of(2020, 1, 1));
            monde.exportEnPanne = true;

            VueEpuration faite = proposerEtApprouver();

            assertThat(faite.rapport().echecs()).isOne();
            assertThat(monde.archives).isEmpty();
            assertThat(monde.entrepot.nombre()).isZero();
        }

        @Test
        @DisplayName("une écriture du chiffrement en défaut est rendue comme une panne d'entrée-sortie")
        void ecritureEnDefaut() {
            regleDArchivage();
            UUID usager = monde.inscrire(LocalDate.of(2020, 1, 1));
            enregistrerUneCle();
            ArchivageDesDossiers fautif = new ArchivageDesDossiers(
                    MondeDeLaConservation.producteur(monde.exportDuDossier()),
                    new ArchivageDesDossiers.Scellement(monde.depotCles,
                            (cle, entete, destination) -> new ArchiveChiffree() {
                                @Override
                                public OutputStream flux() {
                                    return new OutputStream() {
                                        @Override
                                        public void write(int octet) throws IOException {
                                            throw new IOException("disque plein");
                                        }
                                    };
                                }

                                @Override
                                public ChiffrementDuPaquet terminer() {
                                    throw new IllegalStateException("jamais atteint");
                                }
                            }),
                    new ArchivageDesDossiers.Rangement(monde.entrepotDesArchives, monde.depotArchives,
                            monde.portes.archivage()),
                    monde.portes.horodatage());
            monde.epurer.proposer(adminA);
            EpurationApprouvee approbation = monde.propositions.getFirst().approuver("admin.b", HORLOGE.instant(),
                    Optional.empty());

            assertThatThrownBy(() -> fautif.archiver(approbation, 1, usager)).isInstanceOf(UncheckedIOException.class);
            assertThat(monde.archives).isEmpty();
        }

        @Test
        @DisplayName("l'empreinte est le SHA-256 des octets; un algorithme absent est une panne dite comme telle")
        void empreinte() {
            assertThat(ArchivageDesDossiers.sha256(new byte[0]))
                    .isEqualTo("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855");
            assertThatThrownBy(() -> ArchivageDesDossiers.condenser("INEXISTANT-512", new byte[] {1}))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("INEXISTANT-512");
        }

        @Test
        @DisplayName("un dossier archivé ailleurs dans la proposition, puis proposé de nouveau, n'est pas rescellé")
        void unSeulPaquetParDossier() {
            regleDArchivage();
            UUID usager = monde.inscrire(LocalDate.of(2020, 1, 1));
            monde.epurer.proposer(adminA);
            EpurationApprouvee approbation = monde.propositions.getFirst().approuver("admin.b", HORLOGE.instant(),
                    Optional.empty());
            monde.archivage.archiver(approbation, 1, usager);

            assertThatThrownBy(() -> monde.archivage.archiver(approbation, 1, usager))
                    .hasMessageContaining("déjà archivé");
        }
    }

    @Nested
    @DisplayName("Relecture des archives")
    class Relecture {

        @Test
        @DisplayName("la liste nomme chaque dossier archivé; le paquet se relit, empreinte revérifiée")
        void listerEtRelire() {
            regleDArchivage();
            UUID usager = monde.inscrire(LocalDate.of(2020, 1, 1));
            proposerEtApprouver();

            assertThat(monde.consulterLesArchives.lister(adminA)).singleElement().satisfies(vue -> {
                assertThat(vue.usager()).isEqualTo(usager);
                assertThat(vue.nomAffichage()).isEqualTo("Tremblay, Rita");
                assertThat(vue.archivePar()).isEqualTo("admin.b");
                assertThat(vue.formatEnClair()).startsWith("Archive ZIP");
                assertThat(vue.chiffrePour()).isNull();
                assertThat(vue.taille()).isPositive();
            });
            ConsulterLesArchives.Paquet paquet = monde.consulterLesArchives.telecharger(adminA,
                    new IdentifiantUsager(usager));
            assertThat(new String(paquet.octets(), StandardCharsets.UTF_8)).startsWith("ARCHIVE:" + usager + "\n")
                    .contains("conservationDeLArchive=Archive conservée 120 mois");
            assertThat(paquet.typeDuContenu()).isEqualTo("application/zip");
            assertThat(paquet.nomDuFichier()).isEqualTo("dossier-" + usager + ".zip");
        }

        @Test
        @DisplayName("un paquet altéré à l'entrepôt n'est jamais remis")
        void altere() {
            regleDArchivage();
            UUID usager = monde.inscrire(LocalDate.of(2020, 1, 1));
            proposerEtApprouver();
            DossierArchive archive = monde.archives.getFirst();
            monde.entrepot.deposer(ICI, new IdentifiantUsager(usager), archive.paquet().identifiant(),
                    "chiffre:altéré".getBytes(StandardCharsets.UTF_8));

            assertThatThrownBy(() -> monde.consulterLesArchives.telecharger(adminA, new IdentifiantUsager(usager)))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("empreinte");
        }

        @Test
        @DisplayName("refus par défaut, et un dossier non archivé est introuvable")
        void refus() {
            assertThatThrownBy(() -> monde.consulterLesArchives.lister(intervenante())).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> monde.consulterLesArchives.telecharger(intervenante(),
                    new IdentifiantUsager(UUID.randomUUID()))).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> monde.consulterLesArchives.telecharger(adminA,
                    new IdentifiantUsager(UUID.randomUUID()))).isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("Lecture seule")
    class LectureSeule {

        @Test
        @DisplayName("une écriture au dossier archivé est refusée; une lecture et un autre dossier passent")
        void garde() {
            regleDArchivage();
            UUID usager = monde.inscrire(LocalDate.of(2020, 1, 1));
            proposerEtApprouver();
            GardeDesDossiersArchives garde = new GardeDesDossiersArchives(monde.depotArchives);
            IdentifiantUsager archive = new IdentifiantUsager(usager);

            assertThatThrownBy(() -> garde.exigerModifiable(ActeJournalise.DEPOSER_UNE_PIECE_JOINTE, ICI, archive))
                    .isInstanceOf(DossierArchiveEnLectureSeule.class);
            garde.exigerModifiable(ActeJournalise.CONSULTER_DOSSIER, ICI, archive);
            garde.exigerModifiable(ActeJournalise.DEPOSER_UNE_PIECE_JOINTE, ICI,
                    new IdentifiantUsager(UUID.randomUUID()));
            garde.exigerModifiable(ActeJournalise.DEPOSER_UNE_PIECE_JOINTE,
                    MondeDeLaConservation.AILLEURS, archive);
        }
    }

    @Nested
    @DisplayName("Durée et lieu de l'archive, réglés par l'établissement (critère 3.8, ADR-0138)")
    class Reglages {

        @Test
        @DisplayName("le calendrier montre les réglages déclarés : durée, lieu, destination, complets")
        void auCalendrier() {
            monde.reglesDArchivage = new ReglesDArchivage(Optional.of(84), false,
                    Optional.of(LieuDArchivage.REMISE_HORS_PLATEFORME), Optional.of("Service d'archives"));

            GererLeCalendrierDeConservation.VueReglagesDArchivage vue = monde.calendrier.consulter(adminA).archivage();

            assertThat(vue.dureeMois()).isEqualTo(84);
            assertThat(vue.permanente()).isFalse();
            assertThat(vue.dureeEnClair()).isEqualTo("84 mois");
            assertThat(vue.lieu()).isEqualTo("REMISE_HORS_PLATEFORME");
            assertThat(vue.lieuEnClair()).isEqualTo(LieuDArchivage.REMISE_HORS_PLATEFORME.libelle());
            assertThat(vue.destination()).isEqualTo("Service d'archives");
            assertThat(vue.completes()).isTrue();
            assertThat(vue.manques()).isEmpty();
        }

        @Test
        @DisplayName("une archive scellée avant le réglage se liste sans conditions; une règle « détruire » n'exige rien")
        void sansConditions() {
            monde.reglesDArchivage = ReglesDArchivage.nonDeclarees();
            monde.calendrier.consigner(adminA, new GererLeCalendrierDeConservation.NouvelleRegle(
                    MondeDeLaConservation.DOSSIER.id().valeur(), 24, false, PointDeDepart.INSCRIPTION,
                    LocalDate.of(2020, 1, 1), "Calendrier approuvé, règle 100-12"));
            UUID ancien = monde.inscrire(LocalDate.of(2020, 1, 1));
            monde.depotArchives.archiver(new DossierArchive(new Consignation(new UUID(8, 1), MondeDeLaConservation.ICI,
                    "admin.b", HORLOGE.instant()), ancien, new UUID(8, 2), 1, new PaquetScelle(new UUID(8, 1),
                    "dossier.zip", "ARCHIVE", 3, "ab".repeat(32), Optional.empty())));

            assertThat(monde.consulterLesArchives.lister(adminA)).singleElement()
                    .satisfies(vue -> assertThat(vue.conservation()).isNull());
        }
    }
}
