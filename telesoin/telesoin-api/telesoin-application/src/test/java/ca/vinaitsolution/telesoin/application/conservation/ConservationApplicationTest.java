package ca.vinaitsolution.telesoin.application.conservation;

import static ca.vinaitsolution.telesoin.application.conservation.MondeDeLaConservation.AILLEURS;
import static ca.vinaitsolution.telesoin.application.conservation.MondeDeLaConservation.DOSSIER;
import static ca.vinaitsolution.telesoin.application.conservation.MondeDeLaConservation.HORLOGE;
import static ca.vinaitsolution.telesoin.application.conservation.MondeDeLaConservation.ICI;
import static ca.vinaitsolution.telesoin.application.conservation.MondeDeLaConservation.JOURNAL;
import static ca.vinaitsolution.telesoin.application.conservation.MondeDeLaConservation.PHOTOS;
import static ca.vinaitsolution.telesoin.application.conservation.MondeDeLaConservation.PHOTO_CLINIQUE;
import static ca.vinaitsolution.telesoin.application.conservation.MondeDeLaConservation.administration;
import static ca.vinaitsolution.telesoin.application.conservation.MondeDeLaConservation.intervenante;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.conservation.EpurerSelonLeCalendrier.VueEpuration;
import ca.vinaitsolution.telesoin.application.conservation.GererLeCalendrierDeConservation.NouvelleRegle;
import ca.vinaitsolution.telesoin.application.conservation.GererLesGelsDeConservation.Motifs;
import ca.vinaitsolution.telesoin.domain.conservation.ActeDeGel;
import ca.vinaitsolution.telesoin.domain.conservation.ElementDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.PointDeDepart;
import ca.vinaitsolution.telesoin.domain.conservation.PropositionDEpuration;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.donnees.PorteeDeLaDestruction;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Devis 16.19, 16.14 (ADR-0036) — calendrier, gels et épuration, sur doubles en mémoire. */
@DisplayName("Conservation, gel et épuration : cas d'utilisation (ADR-0036)")
class ConservationApplicationTest {

    private final MondeDeLaConservation monde = new MondeDeLaConservation();
    private final ContexteAutorisation adminA = administration("admin.a");
    private final ContexteAutorisation adminB = administration("admin.b");

    private void regleDuDossier(int mois) {
        monde.calendrier.consigner(adminA, new NouvelleRegle(DOSSIER.id().valeur(), mois, false,
                PointDeDepart.INSCRIPTION, LocalDate.of(2020, 1, 1), "Calendrier approuvé, règle 100-12"));
    }

    private void regleDuJournal(int mois) {
        monde.calendrier.consigner(adminA, new NouvelleRegle(JOURNAL.id().valeur(), mois, false,
                PointDeDepart.DATE_DE_L_ENTREE, LocalDate.of(2020, 1, 1), "Calendrier approuvé, règle 100-13"));
    }

    @Nested
    @DisplayName("Calendrier")
    class Calendrier {

        @Test
        @DisplayName("les catégories semées, à fixer; puis une version consignée, en vigueur, avec son historique")
        void consulterEtConsigner() {
            GererLeCalendrierDeConservation.VueCalendrier vide = monde.calendrier.consulter(adminA);
            assertThat(vide.categories()).extracting(GererLeCalendrierDeConservation.VueCategorie::libelle)
                    .containsExactly("Dossier de l'usager", "Journal d'utilisation");
            assertThat(vide.categories().getFirst().enVigueur()).isNull();
            assertThat(vide.categories().getFirst().pointsDeDepartAdmis())
                    .containsExactlyInAnyOrder("INSCRIPTION", "DERNIERE_ACTIVITE", "FIN_DU_DERNIER_EPISODE");
            assertThat(vide.pointsDeDepart()).hasSize(5);
            assertThat(vide.fuseau()).isEqualTo("America/Toronto");
            assertThat(vide.aujourdhui()).isEqualTo(LocalDate.of(2026, 11, 19));

            regleDuDossier(24);
            UUID seconde = monde.calendrier.consigner(adminB, new NouvelleRegle(DOSSIER.id().valeur(), null, true,
                    PointDeDepart.INSCRIPTION, LocalDate.of(2030, 1, 1), "Calendrier révisé"));

            GererLeCalendrierDeConservation.VueCategorie dossier = monde.calendrier.consulter(adminA).categories().getFirst();
            assertThat(dossier.enVigueur().version()).isOne();
            assertThat(dossier.enVigueur().dureeEnClair()).isEqualTo("24 mois");
            assertThat(dossier.enVigueur().pointDeDepartEnClair()).isEqualTo("Inscription de l'usager");
            assertThat(dossier.versions()).extracting(GererLeCalendrierDeConservation.VueRegle::identifiant)
                    .first().isEqualTo(seconde);
            assertThat(dossier.versions().getFirst().permanente()).isTrue();
            assertThat(dossier.objetEnClair()).isEqualTo("Dossier de l'usager");
        }

        @Test
        @DisplayName("refus : sans permission, sans catégorie, catégorie d'ailleurs, journal sous 12 mois")
        void refus() {
            assertThatThrownBy(() -> monde.calendrier.consulter(intervenante())).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> monde.calendrier.consigner(intervenante(), null)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> monde.calendrier.consigner(adminA, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> monde.calendrier.consigner(adminA, new NouvelleRegle(null, 1, false,
                    PointDeDepart.INSCRIPTION, LocalDate.of(2020, 1, 1), "r"))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> monde.calendrier.consigner(adminA, new NouvelleRegle(UUID.randomUUID(), 1, false,
                    PointDeDepart.INSCRIPTION, LocalDate.of(2020, 1, 1), "r"))).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> regleDuJournal(6)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("12 mois");
            assertThat(monde.regles).isEmpty();
        }
    }

    @Nested
    @DisplayName("Gels")
    class Gels {

        @Test
        @DisplayName("CE-10 : poser sur un usager ou une catégorie, lister, lever avec motif et autorité")
        void poserEtLever() {
            UUID usager = monde.inscrire(LocalDate.of(2020, 1, 1));
            UUID gel = monde.gelsDeConservation.gelerLUsager(adminA, new IdentifiantUsager(usager),
                    new Motifs("Recours", "Contentieux 2026-44"));
            monde.gelsDeConservation.gelerLaCategorie(adminA, JOURNAL.id().valeur(), new Motifs("Enquête", "CAI"));

            List<GererLesGelsDeConservation.VueGel> gels = monde.gelsDeConservation.lister(adminA);
            assertThat(gels).hasSize(2);
            assertThat(gels.getFirst().portee()).isEqualTo("CATEGORIE");
            assertThat(gels.getFirst().categorieLibelle()).isEqualTo("Journal d'utilisation");
            assertThat(gels.getLast().portee()).isEqualTo("USAGER");
            assertThat(gels.getLast().usager()).isEqualTo(usager);
            assertThat(gels.getLast().actif()).isTrue();

            assertThatThrownBy(() -> monde.gelsDeConservation.lever(adminB, gel, new Motifs("Réglé", null)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("autorité");
            monde.gelsDeConservation.lever(adminB, gel, new Motifs("Recours réglé", "Contentieux"));
            GererLesGelsDeConservation.VueGel leve = monde.gelsDeConservation.lister(adminA).getLast();
            assertThat(leve.actif()).isFalse();
            assertThat(leve.levee().par()).isEqualTo("admin.b");
            assertThatThrownBy(() -> monde.gelsDeConservation.lever(adminB, gel, new Motifs("x", "y")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà levé");
        }

        @Test
        @DisplayName("refus : permission, usager inconnu, gel inconnu, motifs absents")
        void refus() {
            IdentifiantUsager inconnu = new IdentifiantUsager(UUID.randomUUID());
            Motifs motifs = new Motifs("m", "a");
            assertThatThrownBy(() -> monde.gelsDeConservation.lister(intervenante())).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> monde.gelsDeConservation.gelerLUsager(intervenante(), inconnu, motifs))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> monde.gelsDeConservation.gelerLaCategorie(intervenante(), UUID.randomUUID(), motifs))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> monde.gelsDeConservation.lever(intervenante(), UUID.randomUUID(), motifs))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> monde.gelsDeConservation.gelerLUsager(adminA, inconnu, motifs))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> monde.gelsDeConservation.gelerLaCategorie(adminA, UUID.randomUUID(), motifs))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> monde.gelsDeConservation.lever(adminA, UUID.randomUUID(), motifs))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> monde.gelsDeConservation.gelerLUsager(adminA, inconnu, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Épuration")
    class Epuration {

        @Test
        @DisplayName("CE-01 : rien d'échu, rien à proposer; la raison le dit")
        void rienDEchu() {
            monde.inscrire(LocalDate.of(2000, 1, 1));
            assertThatThrownBy(() -> monde.epurer.proposer(adminA)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("Rien n'est échu").hasMessageContaining("À fixer");
            assertThat(monde.propositions).isEmpty();
        }

        @Test
        @DisplayName("CE-02, CE-04 : proposition, puis approbation par une autre personne; le moteur détruit et le rapport reste")
        void proposerEtApprouver() {
            regleDuDossier(24);
            UUID ancien = monde.inscrire(LocalDate.of(2020, 1, 1));
            UUID recent = monde.inscrire(LocalDate.of(2026, 1, 1));

            VueEpuration proposee = monde.epurer.proposer(adminA);
            assertThat(proposee.situation()).isEqualTo("EN_ATTENTE");
            assertThat(proposee.elements()).singleElement().satisfies(element -> {
                assertThat(element.usager()).isEqualTo(ancien);
                assertThat(element.objetEnClair()).isEqualTo("Dossier de l'usager");
            });
            assertThat(proposee.decision()).isNull();
            assertThat(proposee.rapport()).isNull();

            VueEpuration executee = monde.epurer.approuver(adminB, proposee.identifiant(), "Conforme au calendrier");

            assertThat(executee.situation()).isEqualTo("APPROUVEE");
            assertThat(executee.decision().par()).isEqualTo("admin.b");
            assertThat(executee.decision().motif()).isEqualTo("Conforme au calendrier");
            assertThat(executee.rapport().detruits()).isOne();
            assertThat(executee.rapport().executeePar()).isEqualTo("admin.b");
            EpurerSelonLeCalendrier.VueResultat resultat = executee.rapport().resultats().getFirst();
            assertThat(resultat.issueEnClair()).isEqualTo("Détruit");
            assertThat(resultat.volume()).isEqualTo(5L);
            assertThat(monde.present(ancien)).isFalse();
            assertThat(monde.present(recent)).isTrue();
            assertThat(monde.instructions).singleElement().satisfies(instruction -> {
                assertThat(instruction.consignation().identifiant()).isEqualTo(resultat.instruction());
                assertThat(instruction.termes().cible().portee()).isEqualTo(PorteeDeLaDestruction.USAGER);
                assertThat(instruction.termes().donneePar()).contains("admin.b");
            });
            assertThat(monde.effacements).hasSize(1);
            assertThat(monde.epurer.lister(adminA)).singleElement().satisfies(resume -> {
                assertThat(resume.detruits()).isOne();
                assertThat(resume.decideePar()).isEqualTo("admin.b");
            });
            assertThat(monde.epurer.consulter(adminA, proposee.identifiant()).rapport()).isNotNull();
        }

        @Test
        @DisplayName("CE-03 : celle qui a proposé n'approuve pas, et rien n'est détruit")
        void memePersonne() {
            regleDuDossier(24);
            UUID ancien = monde.inscrire(LocalDate.of(2020, 1, 1));
            VueEpuration proposee = monde.epurer.proposer(adminA);
            assertThatThrownBy(() -> monde.epurer.approuver(adminA, proposee.identifiant(), null))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(monde.present(ancien)).isTrue();
            assertThat(monde.epurer.lister(adminA).getFirst().situation()).isEqualTo("EN_ATTENTE");
        }

        @Test
        @DisplayName("CE-05 : un gel posé depuis la proposition épargne l'usager; le rapport dit pourquoi")
        void gelPoseEntreTemps() {
            regleDuDossier(24);
            UUID ancien = monde.inscrire(LocalDate.of(2020, 1, 1));
            VueEpuration proposee = monde.epurer.proposer(adminA);
            monde.gelsDeConservation.gelerLUsager(adminA, new IdentifiantUsager(ancien), new Motifs("Plainte", "CAP"));

            VueEpuration executee = monde.epurer.approuver(adminB, proposee.identifiant(), null);

            assertThat(executee.rapport().epargnes()).isOne();
            assertThat(executee.rapport().resultats().getFirst().detail()).contains("gel");
            assertThat(monde.present(ancien)).isTrue();
            assertThat(monde.instructions).isEmpty();
        }

        @Test
        @DisplayName("un dossier déjà détruit, ou devenu non échu, est épargné; une panne d'effacement est un échec")
        void epargnesEtEchecs() {
            regleDuDossier(24);
            UUID detruitEntreTemps = monde.inscrire(LocalDate.of(2020, 1, 1));
            UUID ravive = monde.inscrire(LocalDate.of(2020, 1, 1));
            UUID enPanne = monde.inscrire(LocalDate.of(2020, 1, 1));
            VueEpuration proposee = monde.epurer.proposer(adminA);
            monde.usagers.get(ICI).remove(detruitEntreTemps);
            Instant recent = Instant.parse("2026-11-01T12:00:00Z");
            monde.usagers.get(ICI).put(ravive, new ca.vinaitsolution.telesoin.domain.conservation.FaitsDeLUsager(ravive,
                    recent, recent, java.util.Optional.empty()));
            monde.effaceurEnPanne = true;

            VueEpuration executee = monde.epurer.approuver(adminB, proposee.identifiant(), null);

            assertThat(executee.rapport().epargnes()).isEqualTo(2);
            assertThat(executee.rapport().echecs()).isOne();
            assertThat(executee.rapport().resultats()).extracting(EpurerSelonLeCalendrier.VueResultat::detail)
                    .anyMatch(detail -> detail.contains("n'existe plus"))
                    .anyMatch(detail -> detail.contains("n'est plus échu"))
                    .anyMatch(detail -> detail.contains("annulé"));
            assertThat(monde.present(enPanne)).isTrue();
        }

        @Test
        @DisplayName("le moteur refuse un usager que l'approbation ne vise pas, ou qui n'existe pas")
        void moteurBorne() {
            regleDuDossier(24);
            UUID ancien = monde.inscrire(LocalDate.of(2020, 1, 1));
            PropositionDEpuration proposition = PropositionDEpuration.proposer(
                    new Consignation(UUID.randomUUID(), ICI, "admin.a", HORLOGE.instant()),
                    List.of(ElementDEpuration.dossier(ancien, LocalDate.of(2022, 1, 1), "version 1"),
                            ElementDEpuration.dossier(UUID.randomUUID(), LocalDate.of(2022, 1, 1), "version 1")));
            var approbation = proposition.approuver("admin.b", HORLOGE.instant(), java.util.Optional.empty());
            assertThatThrownBy(() -> monde.destruction.detruireSurApprobation(approbation, UUID.randomUUID()))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ne vise pas");
            assertThatThrownBy(() -> monde.destruction.detruireSurApprobation(approbation,
                    proposition.elements().getLast().usager().orElseThrow())).isInstanceOf(RessourceIntrouvable.class);
            var autreEtablissement = PropositionDEpuration.proposer(
                    new Consignation(UUID.randomUUID(), new ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement(
                            "ZZ-INCONNU"), "admin.a", HORLOGE.instant()),
                    List.of(ElementDEpuration.dossier(ancien, LocalDate.of(2022, 1, 1), "v")))
                    .approuver("admin.b", HORLOGE.instant(), java.util.Optional.empty());
            assertThatThrownBy(() -> monde.destruction.detruireSurApprobation(autreEtablissement, ancien))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThat(monde.destruction.detruireSurApprobation(approbation, ancien).execution()).isNotNull();
        }

        @Test
        @DisplayName("le journal s'épure sous le seuil; un gel le suspend entre la proposition et l'approbation")
        void journal() {
            regleDuJournal(12);
            monde.journal.add(Instant.parse("2024-01-01T00:00:00Z"));
            monde.journal.add(Instant.parse("2025-01-01T00:00:00Z"));
            monde.journal.add(Instant.parse("2026-11-01T00:00:00Z"));

            VueEpuration proposee = monde.epurer.proposer(adminA);
            assertThat(proposee.elements()).singleElement().satisfies(element -> {
                assertThat(element.objet()).isEqualTo("JOURNAL_D_UTILISATION");
                assertThat(element.volume()).isEqualTo(2);
                assertThat(element.echeance()).isEqualTo(LocalDate.of(2025, 11, 19));
            });
            VueEpuration executee = monde.epurer.approuver(adminB, proposee.identifiant(), null);
            assertThat(executee.rapport().resultats().getFirst().volume()).isEqualTo(2L);
            assertThat(monde.journal).hasSize(1);

            // ADR-0115 : le gel d'un usager ne suspend plus le journal; l'épurateur reçoit l'usager et s'arrête avant
            // sa première entrée (règle éprouvée sur PostgreSQL par ConservationSurPostgresTest).
            monde.journal.addFirst(Instant.parse("2024-06-01T00:00:00Z"));
            VueEpuration seconde = monde.epurer.proposer(adminA);
            UUID usager = monde.inscrire(LocalDate.of(2026, 1, 1));
            monde.gelsDeConservation.gelerLUsager(adminA, new IdentifiantUsager(usager), new Motifs("m", "a"));
            VueEpuration retenue = monde.epurer.approuver(adminB, seconde.identifiant(), null);
            assertThat(retenue.rapport().resultats().getFirst().detail())
                    .contains("Gel actif : l'épuration s'est arrêtée à la première entrée qui désigne un usager gelé.");
            assertThat(monde.gelesAuJournal.getLast()).containsExactly(usager);
            assertThat(monde.journal).hasSize(1);
        }

        @Test
        @DisplayName("ADR-0115 : un gel de la catégorie « journal » suspend toute l'épuration entre proposition et approbation")
        void journalSousGelDeCategorie() {
            regleDuJournal(12);
            monde.journal.add(Instant.parse("2024-01-01T00:00:00Z"));
            monde.journal.add(Instant.parse("2026-11-01T00:00:00Z"));
            VueEpuration proposee = monde.epurer.proposer(adminA);
            monde.gelsDeConservation.gelerLaCategorie(adminA, JOURNAL.id().valeur(), new Motifs("Enquête", "CAI"));

            VueEpuration suspendue = monde.epurer.approuver(adminB, proposee.identifiant(), null);

            assertThat(suspendue.rapport().resultats().getFirst().detail()).contains("n'est plus admise");
            assertThat(monde.journal).hasSize(2);
        }

        @Test
        @DisplayName("un journal sans entrée échue ne fait pas d'élément")
        void journalSansEntree() {
            regleDuJournal(12);
            monde.journal.add(Instant.parse("2026-11-01T00:00:00Z"));
            assertThatThrownBy(() -> monde.epurer.proposer(adminA)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("CE-06 : refus motivé, rien n'est détruit; CE-08 : une seule proposition en attente")
        void refusEtAttente() {
            regleDuDossier(24);
            UUID ancien = monde.inscrire(LocalDate.of(2020, 1, 1));
            VueEpuration proposee = monde.epurer.proposer(adminA);
            assertThatThrownBy(() -> monde.epurer.proposer(adminB)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("attend déjà");

            VueEpuration refusee = monde.epurer.refuser(adminB, proposee.identifiant(), "Vérifier le calendrier");
            assertThat(refusee.situation()).isEqualTo("REFUSEE");
            assertThat(refusee.decision().approuvee()).isFalse();
            assertThat(monde.present(ancien)).isTrue();
            assertThat(monde.epurer.lister(adminA).getFirst().detruits()).isZero();
            assertThatThrownBy(() -> monde.epurer.approuver(adminB, proposee.identifiant(), null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("CE-07 : sans la permission, ni proposer, ni approuver, ni refuser, ni consulter; inconnu : 404")
        void permissions() {
            ContexteAutorisation pilotage = new ContexteAutorisation("pilote", ICI, Set.of(), Set.of(Role.ROLE_TS_PILOTAGE));
            UUID inconnue = UUID.randomUUID();
            assertThatThrownBy(() -> monde.epurer.proposer(pilotage)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> monde.epurer.approuver(pilotage, inconnue, null)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> monde.epurer.refuser(pilotage, inconnue, "m")).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> monde.epurer.lister(pilotage)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> monde.epurer.consulter(pilotage, inconnue)).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> monde.epurer.consulter(adminA, inconnue)).isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("CE-09 : l'ordonnanceur propose dans les établissements actifs sans proposition en attente")
        void ordonnanceur() {
            assertThat(monde.epurer.proposerPourLOrdonnanceur()).as("rien d'échu").isZero();
            regleDuDossier(24);
            monde.inscrire(LocalDate.of(2020, 1, 1));

            assertThat(monde.epurer.proposerPourLOrdonnanceur()).isOne();
            assertThat(monde.epurer.proposerPourLOrdonnanceur()).as("déjà en attente").isZero();
            assertThat(monde.propositions).singleElement()
                    .satisfies(p -> assertThat(p.consignation().par()).isEqualTo("ordonnanceur"));
            assertThat(monde.etablissements).containsKey(AILLEURS);

            VueEpuration executee = monde.epurer.approuver(adminA,
                    monde.propositions.getFirst().consignation().identifiant(), null);
            assertThat(executee.rapport().detruits()).isOne();
        }
    }

    @Test
    @DisplayName("un acte de gel complet sert aussi à la levée (contrat du dépôt en mémoire)")
    void acteDeGel() {
        assertThat(new ActeDeGel("m", "a", "p", HORLOGE.instant()).par()).isEqualTo("p");
    }

    @Nested
    @DisplayName("Pièces jointes d'une catégorie documentaire (ADR-0091)")
    class PiecesJointes {

        private void regleDesPhotos(int mois, LocalDate enVigueur) {
            monde.calendrier.consigner(adminA, new NouvelleRegle(PHOTOS.id().valeur(), mois, false,
                    PointDeDepart.DATE_DU_DEPOT, enVigueur, "Calendrier approuvé, règle 300-04"));
        }

        @Test
        @DisplayName("la catégorie dit quelle catégorie documentaire elle vise, et ne se date que du dépôt")
        void calendrier() {
            monde.categories.add(PHOTOS);
            GererLeCalendrierDeConservation.VueCategorie photos = monde.calendrier.consulter(adminA).categories().getLast();
            assertThat(photos.categorieDePiece()).isEqualTo("PHOTO_CLINIQUE");
            assertThat(photos.objet()).isEqualTo("PIECES_JOINTES");
            assertThat(photos.pointsDeDepartAdmis()).containsExactly("DATE_DU_DEPOT");
            assertThat(monde.calendrier.consulter(adminA).categories().getFirst().categorieDePiece()).isNull();
        }

        @Test
        @DisplayName("US-528 : la règle fixée de la catégorie l'emporte sur le dossier, qui attend ses pièces")
        void lEmporteSurLeDossier() {
            monde.categories.add(PHOTOS);
            assertThat(monde.calendrier.consulter(adminA).categories().getLast().lEmporteSurLeDossier())
                    .as("à fixer : les pièces suivent le dossier").isFalse();
            regleDuDossier(24);
            regleDesPhotos(120, LocalDate.of(2020, 1, 1));
            UUID usager = monde.inscrire(LocalDate.of(2020, 1, 1));
            monde.joindre(usager, LocalDate.of(2024, 6, 1));

            assertThat(monde.calendrier.consulter(adminA).categories().getLast().lEmporteSurLeDossier()).isTrue();
            assertThat(monde.calendrier.consulter(adminA).categories().getFirst().lEmporteSurLeDossier()).isFalse();
            assertThatThrownBy(() -> monde.epurer.proposer(adminA)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("la règle de la catégorie l'emporte sur celle du dossier");
            assertThat(monde.present(usager)).isTrue();
        }

        @Test
        @DisplayName("US-442 : seules les pièces échues s'effacent, par une instruction qui les nomme; le dossier demeure")
        void effacees() {
            monde.categories.add(PHOTOS);
            regleDesPhotos(24, LocalDate.of(2020, 1, 1));
            UUID usager = monde.inscrire(LocalDate.of(2020, 1, 1));
            UUID ancienne = monde.joindre(usager, LocalDate.of(2020, 6, 1));
            UUID recente = monde.joindre(usager, LocalDate.of(2026, 1, 1));

            VueEpuration proposee = monde.epurer.proposer(adminA);
            assertThat(proposee.elements()).singleElement().satisfies(element -> {
                assertThat(element.objet()).isEqualTo("PIECES_JOINTES");
                assertThat(element.usager()).isEqualTo(usager);
                assertThat(element.categorieDePiece()).isEqualTo(PHOTO_CLINIQUE.valeur());
                assertThat(element.volume()).isOne();
                assertThat(element.echeance()).isEqualTo(LocalDate.of(2024, 11, 19));
            });

            VueEpuration executee = monde.epurer.approuver(adminB, proposee.identifiant(), null);

            EpurerSelonLeCalendrier.VueResultat resultat = executee.rapport().resultats().getFirst();
            assertThat(resultat.issue()).isEqualTo("DETRUIT");
            assertThat(resultat.effaces()).containsExactly(ancienne);
            assertThat(resultat.instruction()).isNotNull();
            assertThat(resultat.detail()).contains("1 pièce(s) jointe(s)", "elles seules");
            assertThat(monde.pieces).extracting(piece -> piece.piece()).containsExactly(recente);
            assertThat(monde.present(usager)).as("le dossier de l'usager demeure").isTrue();
            assertThat(monde.instructions).singleElement().satisfies(instruction -> {
                assertThat(instruction.termes().cible().portee()).isEqualTo(PorteeDeLaDestruction.PIECES_JOINTES);
                assertThat(instruction.termes().cible().pieces()).containsExactly(ancienne);
            });
            assertThat(monde.epurer.consulter(adminA, proposee.identifiant()).rapport().resultats().getFirst()
                    .effaces()).containsExactly(ancienne);
        }

        @Test
        @DisplayName("un gel posé sur l'usager depuis la proposition épargne ses pièces; le rapport dit pourquoi")
        void gelEntreTemps() {
            monde.categories.add(PHOTOS);
            regleDesPhotos(24, LocalDate.of(2020, 1, 1));
            UUID usager = monde.inscrire(LocalDate.of(2020, 1, 1));
            monde.joindre(usager, LocalDate.of(2020, 6, 1));
            VueEpuration proposee = monde.epurer.proposer(adminA);
            monde.gelsDeConservation.gelerLUsager(adminA, new IdentifiantUsager(usager), new Motifs("Plainte", "CAP"));

            VueEpuration executee = monde.epurer.approuver(adminB, proposee.identifiant(), null);

            assertThat(executee.rapport().epargnes()).isOne();
            assertThat(executee.rapport().resultats().getFirst().detail()).contains("gel", "pièces jointes");
            assertThat(executee.rapport().resultats().getFirst().effaces()).isEmpty();
            assertThat(monde.pieces).hasSize(1);
            assertThat(monde.instructions).isEmpty();
        }

        @Test
        @DisplayName("des pièces effacées entre-temps, ou un seuil qui les épargne désormais : rien n'est effacé")
        void plusEchues() {
            monde.categories.add(PHOTOS);
            regleDesPhotos(60, LocalDate.of(2020, 1, 1));
            UUID usager = monde.inscrire(LocalDate.of(2020, 1, 1));
            UUID ancienne = monde.joindre(usager, LocalDate.of(2020, 6, 1));
            monde.joindre(usager, LocalDate.of(2023, 6, 1));
            VueEpuration proposee = monde.epurer.proposer(adminA);
            regleDesPhotos(24, LocalDate.of(2026, 11, 19));
            monde.pieces.removeIf(piece -> piece.piece().equals(ancienne));

            VueEpuration executee = monde.epurer.approuver(adminB, proposee.identifiant(), null);

            assertThat(executee.rapport().resultats().getFirst().detail()).contains("n'est plus échue");
            assertThat(monde.instructions).isEmpty();

            monde.pieces.clear();
            monde.joindre(usager, LocalDate.of(2020, 6, 1));
            VueEpuration seconde = monde.epurer.proposer(adminA);
            monde.pieces.clear();
            assertThat(monde.epurer.approuver(adminB, seconde.identifiant(), null).rapport().resultats().getFirst()
                    .detail()).contains("ne sont plus échues");
        }
    }
}
