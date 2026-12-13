package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.conservation.ActeDeGel;
import ca.vinaitsolution.telesoin.domain.conservation.ActionALEcheance;
import ca.vinaitsolution.telesoin.domain.conservation.ConditionsDeLArchive;
import ca.vinaitsolution.telesoin.domain.conservation.DepotArchives;
import ca.vinaitsolution.telesoin.domain.conservation.DepotCalendrierDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.DepotEpurations;
import ca.vinaitsolution.telesoin.domain.conservation.DepotGelsDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.DossierArchive;
import ca.vinaitsolution.telesoin.domain.conservation.DureeDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.ElementDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.FaitsDUnePiece;
import ca.vinaitsolution.telesoin.domain.conservation.FaitsDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.FaitsDeLUsager;
import ca.vinaitsolution.telesoin.domain.conservation.GelDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.LieuDArchivage;
import ca.vinaitsolution.telesoin.domain.conservation.PaquetScelle;
import ca.vinaitsolution.telesoin.domain.conservation.PointDeDepart;
import ca.vinaitsolution.telesoin.domain.conservation.PropositionDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.RapportDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.RegleDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.TermesDeLaRegle;
import ca.vinaitsolution.telesoin.domain.donnees.CibleDeLaDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.donnees.DepotDestructions;
import ca.vinaitsolution.telesoin.domain.donnees.InstructionDeDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.TermesDeLInstruction;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des ports de la conservation portés en JPA au lot h-11 (US-609-h11, ADR-0229) — calendrier de conservation,
 * gels, propositions, décisions et rapports d'épuration, dossiers archivés, faits dont courent les durées —, joué sur
 * chaque SGBD, chaque appel sous la portée de l'établissement qu'il vise : chaque registre en ajout seul se relit à
 * l'identique; un second geste sur un fait déjà inscrit (version de règle, levée, décision, archivage) est un refus
 * métier, et des gestes simultanés n'en gardent qu'un; rien ne franchit l'établissement.
 */
public interface ContratDeLaConservation extends DossierUsagerDuContratJpa {

    /** Un instant de référence, à la microseconde : la précision des deux SGBD. */
    Instant LE = Instant.parse("2026-12-13T15:00:00.123456Z");

    DepotCalendrierDeConservation depotDuCalendrier();

    DepotGelsDeConservation depotDesGels();

    DepotEpurations depotDesEpurations();

    DepotArchives depotDesArchives();

    FaitsDeConservation faitsDeConservation();

    DepotDestructions depotDesDestructions();

    private static Consignation consignation(IdentifiantEtablissement ici, UUID identifiant, int secondes) {
        return new Consignation(identifiant, ici, "admin.h11", LE.plusSeconds(secondes));
    }

    private static RegleDeConservation regle(IdentifiantEtablissement ici, IdentifiantValeur categorie, int version,
                                             ActionALEcheance aLEcheance) {
        return new RegleDeConservation(consignation(ici, UUID.randomUUID(), version), categorie, version,
                new TermesDeLaRegle(DureeDeConservation.enMois(12 * version), PointDeDepart.DERNIERE_ACTIVITE,
                        LocalDate.of(2027, 1, version), "Calendrier approuvé 2026-" + version, aLEcheance));
    }

    private static ActeDeGel acte(String motif, int secondes) {
        return new ActeDeGel(motif, "Cour supérieure, dossier 200-17-000001-261", "admin.h11", LE.plusSeconds(secondes));
    }

    private static PaquetScelle paquet(UUID identifiant, Optional<String> chiffrePour) {
        return new PaquetScelle(identifiant, "dossier-" + identifiant + ".zip", "ARCHIVE", 2048, "d".repeat(64),
                chiffrePour);
    }

    /** Ce geste, et le motif de son refus s'il est refusé. */
    private static String issue(Runnable geste) {
        try {
            geste.run();
            return "fait";
        } catch (RegleMetierViolee refus) {
            return refus.motif().orElseThrow().cle();
        }
    }

    private static String motif(Throwable refus) {
        return ((RegleMetierViolee) refus).motif().orElseThrow().cle();
    }

    private static LocalDateTime enBase(Instant instant) {
        return instant == null ? null : LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private PropositionDEpuration proposee(IdentifiantEtablissement ici, List<ElementDEpuration> elements) {
        PropositionDEpuration proposition = PropositionDEpuration.proposer(consignation(ici, UUID.randomUUID(), 0),
                elements);
        sousLaPortee(DepotEpurations.class, depotDesEpurations()).proposer(proposition);
        return proposition;
    }

    private void journal(IdentifiantEtablissement ici, UUID usager, String acte, Instant survenu, Long rang) {
        jdbcDeLApplication().update("insert into journal_utilisation (id, etablissement, auteur, acte, usager_id, "
                        + "survenu_a, duree_ms, reussi, rang) values (?, ?, 'essai.contrat', ?, ?, ?, 1, ?, ?)",
                dialecte().versBase(UUID.randomUUID()), ici.code(), acte,
                usager == null ? null : dialecte().versBase(usager), enBase(survenu), Boolean.TRUE, rang);
    }

    private void episode(IdentifiantEtablissement ici, UUID usager, Instant cloture) {
        jdbcDeLApplication().update("insert into episode_suivi (id, usager_id, etablissement, etat, active_a, cloture_a) "
                        + "values (?, ?, ?, ?, ?, ?)", dialecte().versBase(UUID.randomUUID()),
                dialecte().versBase(usager), ici.code(), cloture == null ? "ACTIF" : "TERMINE_COMME_PREVU",
                enBase(MAINTENANT), enBase(cloture));
    }

    private UUID piece(IdentifiantEtablissement ici, UUID usager, IdentifiantValeur categorie, Instant deposee) {
        UUID piece = UUID.randomUUID();
        jdbcDeLApplication().update("insert into piece_jointe (identifiant, etablissement, usager_id, "
                        + "categorie_valeur_id, titre, nom_du_fichier, format, taille, empreinte, deposee_par, deposee_le) "
                        + "values (?, ?, ?, ?, 'Photo', 'photo.png', 'PNG', 10, ?, 'essai.contrat', ?)",
                dialecte().versBase(piece), ici.code(), dialecte().versBase(usager),
                dialecte().versBase(categorie.valeur()), "b".repeat(64), enBase(deposee));
        return piece;
    }

    @Test
    @DisplayName("calendrier : les versions d'une règle se relisent dans leur ordre; une version déjà consignée est "
            + "refusée, et des consignations simultanées n'en gardent qu'une")
    default void calendrierEnAjoutSeul() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotCalendrierDeConservation depot = sousLaPortee(DepotCalendrierDeConservation.class, depotDuCalendrier());
        IdentifiantValeur dossiers = valeur(ici, "categorie-de-conservation");
        IdentifiantValeur pieces = valeur(ici, "categorie-de-conservation");
        RegleDeConservation premiere = regle(ici, dossiers, 1, ActionALEcheance.DETRUIRE);
        RegleDeConservation seconde = regle(ici, dossiers, 2, ActionALEcheance.ARCHIVER);
        RegleDeConservation autre = regle(ici, pieces, 1, ActionALEcheance.DETRUIRE);
        depot.ajouter(seconde);
        depot.ajouter(premiere);
        depot.ajouter(autre);

        assertThat(depot.de(ici)).filteredOn(regle -> regle.categorie().equals(dossiers))
                .containsExactly(premiere, seconde);
        assertThat(depot.de(ici)).containsExactlyInAnyOrder(premiere, seconde, autre);
        assertThat(depot.de(ailleurs)).isEmpty();
        assertThatThrownBy(() -> depot.ajouter(regle(ici, dossiers, 2, ActionALEcheance.DETRUIRE)))
                .isInstanceOf(RegleMetierViolee.class).satisfies(refus -> assertThat(motif(refus))
                        .isEqualTo("refus.infrastructure.conservation.autre-version-regle-vient-etre-consignee-relisez"));

        List<String> issues = PlanificationEtTerrainDuContratJpa.ensemble(() -> issue(() ->
                depot.ajouter(regle(ici, dossiers, 3, ActionALEcheance.DETRUIRE))));

        assertThat(issues).containsOnlyOnce("fait").filteredOn(issue -> !issue.equals("fait"))
                .containsOnly("refus.infrastructure.conservation.autre-version-regle-vient-etre-consignee-relisez");
        assertThat(depot.de(ici)).filteredOn(regle -> regle.categorie().equals(dossiers)).hasSize(3);
    }

    @Test
    @DisplayName("gels : posés sur un usager ou une catégorie, relus avec leur levée; une seconde levée est refusée, et "
            + "des levées simultanées n'en gardent qu'une")
    default void gelsEtLevees() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotGelsDeConservation depot = sousLaPortee(DepotGelsDeConservation.class, depotDesGels());
        GelDeConservation surLUsager = GelDeConservation.surLUsager(UUID.randomUUID(), ici, UUID.randomUUID(),
                acte("Litige en cours", 0));
        GelDeConservation surLaCategorie = GelDeConservation.surLaCategorie(UUID.randomUUID(), ici,
                valeur(ici, "categorie-de-conservation"), acte("Enquête du coroner", 10));
        depot.poser(surLUsager);
        depot.poser(surLaCategorie);

        assertThat(depot.gel(ici, surLUsager.identifiant())).contains(surLUsager);
        assertThat(depot.de(ici)).containsExactly(surLaCategorie, surLUsager);
        assertThat(depot.gel(ailleurs, surLUsager.identifiant())).isEmpty();
        assertThat(depot.de(ailleurs)).isEmpty();
        assertThatThrownBy(() -> depot.lever(surLUsager)).isInstanceOf(RegleMetierViolee.class)
                .satisfies(refus -> assertThat(motif(refus)).isEqualTo("refus.infrastructure.conservation.gel-leve"));

        GelDeConservation leve = surLUsager.lever(acte("Litige réglé", 60));
        depot.lever(leve);
        assertThat(depot.gel(ici, surLUsager.identifiant())).contains(leve);
        assertThat(depot.de(ici)).containsExactly(surLaCategorie, leve);
        assertThatThrownBy(() -> depot.lever(surLUsager.lever(acte("Autre levée", 90))))
                .isInstanceOf(RegleMetierViolee.class).satisfies(refus -> assertThat(motif(refus))
                        .isEqualTo("refus.infrastructure.conservation.gel-vient-etre-leve-autre-personne"));

        List<String> issues = PlanificationEtTerrainDuContratJpa.ensemble(() -> issue(() ->
                depot.lever(surLaCategorie.lever(acte("Enquête close", 120)))));

        assertThat(issues).containsOnlyOnce("fait").filteredOn(issue -> !issue.equals("fait"))
                .containsOnly("refus.infrastructure.conservation.gel-vient-etre-leve-autre-personne");
        assertThat(depot.gel(ici, surLaCategorie.identifiant()).orElseThrow().estActif()).isFalse();
    }

    @Test
    @DisplayName("épurations : la proposition et sa décision se relisent; une seconde décision est refusée, et des "
            + "décisions simultanées n'en gardent qu'une")
    default void propositionsEtDecisions() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotEpurations depot = sousLaPortee(DepotEpurations.class, depotDesEpurations());
        UUID usager = UUID.randomUUID();
        IdentifiantValeur categorie = valeur(ici, "categorie-de-piece-jointe");
        PropositionDEpuration proposition = proposee(ici, List.of(
                ElementDEpuration.dossier(usager, LocalDate.of(2026, 12, 1), "Règle 1, version 2"),
                ElementDEpuration.archivage(UUID.randomUUID(), LocalDate.of(2026, 12, 2), "Règle 2, version 1"),
                ElementDEpuration.journal(LocalDate.of(2025, 12, 13), 42, "Journal d'utilisation, 12 mois"),
                ElementDEpuration.pieces(usager, categorie, LocalDate.of(2026, 6, 1), 3, "Photos, 6 mois")));

        assertThat(depot.proposition(ici, proposition.consignation().identifiant())).contains(proposition);
        assertThat(depot.de(ici)).containsExactly(proposition);
        assertThat(depot.proposition(ailleurs, proposition.consignation().identifiant())).isEmpty();
        assertThat(depot.de(ailleurs)).isEmpty();
        assertThatThrownBy(() -> depot.decider(proposition)).isInstanceOf(RegleMetierViolee.class)
                .satisfies(refus -> assertThat(motif(refus))
                        .isEqualTo("refus.infrastructure.conservation.proposition-decidee"));

        PropositionDEpuration approuvee = proposition.approuver("admin.autre", LE.plusSeconds(60),
                Optional.of("Conforme au calendrier")).proposition();
        depot.decider(approuvee);
        assertThat(depot.proposition(ici, proposition.consignation().identifiant())).contains(approuvee);
        assertThatThrownBy(() -> depot.decider(proposition.refuser("admin.autre", LE.plusSeconds(90), "Trop tôt")))
                .isInstanceOf(RegleMetierViolee.class).satisfies(refus -> assertThat(motif(refus))
                        .isEqualTo("refus.infrastructure.conservation.proposition-vient-etre-decidee-autre-personne"));

        PropositionDEpuration disputee = proposee(ici, List.of(ElementDEpuration.journal(LocalDate.of(2025, 1, 1), 7,
                "Journal d'utilisation, 12 mois")));
        List<String> issues = PlanificationEtTerrainDuContratJpa.ensemble(() -> issue(() ->
                depot.decider(disputee.refuser("admin.autre", LE.plusSeconds(120), "Hors calendrier"))));

        assertThat(issues).containsOnlyOnce("fait").filteredOn(issue -> !issue.equals("fait"))
                .containsOnly("refus.infrastructure.conservation.proposition-vient-etre-decidee-autre-personne");
        assertThat(depot.proposition(ici, disputee.consignation().identifiant()).orElseThrow().decision()
                .orElseThrow().motif()).contains("Hors calendrier");
        assertThat(depot.de(ici)).hasSize(2);
    }

    @Test
    @DisplayName("épurations : le rapport se relit avec chaque résultat, ses pièces effacées et son paquet d'archive")
    default void rapportDEpuration() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotEpurations depot = sousLaPortee(DepotEpurations.class, depotDesEpurations());
        UUID usager = UUID.randomUUID();
        UUID archive = UUID.randomUUID();
        IdentifiantValeur categorie = valeur(ici, "categorie-de-piece-jointe");
        PropositionDEpuration proposition = proposee(ici, List.of(
                ElementDEpuration.dossier(usager, LocalDate.of(2026, 12, 1), "Règle 1"),
                ElementDEpuration.archivage(archive, LocalDate.of(2026, 12, 1), "Règle 2"),
                ElementDEpuration.pieces(usager, categorie, LocalDate.of(2026, 6, 1), 2, "Photos"),
                ElementDEpuration.journal(LocalDate.of(2025, 12, 13), 4, "Journal")));
        UUID identifiant = proposition.consignation().identifiant();
        depot.decider(proposition.approuver("admin.autre", LE.plusSeconds(60), Optional.empty()).proposition());
        UUID premiere = UUID.randomUUID();
        UUID seconde = UUID.randomUUID();
        InstructionDeDestruction instruction = new InstructionDeDestruction(consignation(ici, UUID.randomUUID(), 70),
                new TermesDeLInstruction(CibleDeLaDestruction.piecesJointes(usager, Set.of(premiere, seconde)),
                        "Épuration " + identifiant, LocalDate.of(2026, 12, 13), LocalDate.of(2026, 12, 13)));
        sousLaPortee(DepotDestructions.class, depotDesDestructions()).consigner(instruction);
        PaquetScelle scelle = paquet(UUID.randomUUID(), Optional.empty());
        sousLaPortee(DepotArchives.class, depotDesArchives()).archiver(new DossierArchive(
                consignation(ici, scelle.identifiant(), 80), archive, identifiant, 2, scelle));
        RapportDEpuration rapport = new RapportDEpuration(identifiant, ici, "admin.h11", LE.plusSeconds(75),
                LE.plusSeconds(95), List.of(
                RapportDEpuration.Resultat.detruit(1, "Dossier détruit", Optional.empty(), 1),
                RapportDEpuration.Resultat.archive(2, "Dossier archivé", scelle),
                RapportDEpuration.Resultat.piecesEffacees(3, "Pièces effacées", instruction.consignation()
                        .identifiant(), 2, List.of(seconde, premiere)),
                RapportDEpuration.Resultat.epargne(4, "Gelé : litige en cours")));

        depot.consigner(rapport);

        assertThat(depot.rapport(ici, identifiant)).contains(rapport);
        assertThat(depot.rapport(ailleurs, identifiant)).isEmpty();
        assertThat(depot.rapport(ici, UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("archives : le dossier archivé se relit avec ses conditions; un second archivage est refusé, et des "
            + "archivages simultanés n'en gardent qu'un")
    default void dossiersArchives() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        DepotArchives depot = sousLaPortee(DepotArchives.class, depotDesArchives());
        UUID usager = UUID.randomUUID();
        UUID remis = UUID.randomUUID();
        UUID dispute = UUID.randomUUID();
        UUID proposition = proposee(ici, List.of(ElementDEpuration.archivage(usager, LocalDate.of(2026, 12, 1), "R"),
                ElementDEpuration.archivage(remis, LocalDate.of(2026, 12, 1), "R"),
                ElementDEpuration.archivage(dispute, LocalDate.of(2026, 12, 1), "R"))).consignation().identifiant();
        PaquetScelle chiffre = paquet(UUID.randomUUID(), Optional.of("0123456789ABCDEF0123456789ABCDEF01234567"));
        DossierArchive dans = new DossierArchive(consignation(ici, chiffre.identifiant(), 10), usager, proposition, 1,
                chiffre, Optional.of(new ConditionsDeLArchive(DureeDeConservation.enMois(120),
                Optional.of(LocalDate.of(2036, 12, 13)), LieuDArchivage.ENTREPOT_DE_LA_PLATEFORME, Optional.empty())));
        PaquetScelle verse = paquet(UUID.randomUUID(), Optional.empty());
        DossierArchive horsPlateforme = new DossierArchive(consignation(ici, verse.identifiant(), 20), remis,
                proposition, 2, verse, Optional.of(new ConditionsDeLArchive(DureeDeConservation.conservationPermanente(),
                Optional.empty(), LieuDArchivage.REMISE_HORS_PLATEFORME, Optional.of("BAnQ Québec"))));
        depot.archiver(dans);
        depot.archiver(horsPlateforme);

        assertThat(depot.de(ici, usager)).contains(dans);
        assertThat(depot.de(ici)).containsExactly(horsPlateforme, dans);
        assertThat(depot.estArchive(ici, new IdentifiantUsager(usager))).isTrue();
        assertThat(depot.archives(ici)).containsExactlyInAnyOrder(new IdentifiantUsager(usager),
                new IdentifiantUsager(remis));
        assertThat(depot.de(ailleurs, usager)).isEmpty();
        assertThat(depot.de(ailleurs)).isEmpty();
        assertThat(depot.estArchive(ailleurs, new IdentifiantUsager(usager))).isFalse();
        assertThat(depot.archives(ailleurs)).isEmpty();
        PaquetScelle doublon = paquet(UUID.randomUUID(), Optional.empty());
        assertThatThrownBy(() -> depot.archiver(new DossierArchive(consignation(ici, doublon.identifiant(), 30), usager,
                proposition, 1, doublon))).isInstanceOf(RegleMetierViolee.class).satisfies(refus ->
                assertThat(motif(refus)).isEqualTo("refus.infrastructure.conservation.dossier-usager-deja-archive"));

        List<String> issues = PlanificationEtTerrainDuContratJpa.ensemble(() -> {
            PaquetScelle propre = paquet(UUID.randomUUID(), Optional.empty());
            return issue(() -> depot.archiver(new DossierArchive(consignation(ici, propre.identifiant(), 40), dispute,
                    proposition, 3, propre)));
        });

        assertThat(issues).containsOnlyOnce("fait").filteredOn(issue -> !issue.equals("fait"))
                .containsOnly("refus.infrastructure.conservation.dossier-usager-deja-archive");
        assertThat(depot.de(ici, dispute).orElseThrow().conditions()).isEmpty();
        assertThat(depot.de(ici)).hasSize(3);
    }

    @Test
    @DisplayName("faits : dates de chaque usager, hors gestes de la conservation; épisodes clos ou ouverts; pièces "
            + "jointes; présence au registre — de son seul établissement")
    default void faitsDesUsagersEtDesPieces() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        FaitsDeConservation faits = sousLaPortee(FaitsDeConservation.class, faitsDeConservation());
        UUID actif = usagerAuRegistre(ici, "Rose", "Actif").valeur();
        UUID suivi = usagerAuRegistre(ici, "Paul", "Suivi").valeur();
        UUID inactif = usagerAuRegistre(ici, "Jean", "Inactif").valeur();
        Instant consulte = MAINTENANT.plusSeconds(3_600);
        journal(ici, actif, "CONSULTER_DOSSIER", consulte, null);
        journal(ici, actif, "POSER_UN_GEL", MAINTENANT.plusSeconds(7_200), null);
        journal(ici, suivi, "TELECHARGER_UNE_ARCHIVE", MAINTENANT.plusSeconds(7_200), null);
        Instant clos = MAINTENANT.plusSeconds(86_400);
        episode(ici, actif, MAINTENANT.plusSeconds(600));
        episode(ici, actif, clos);
        episode(ici, suivi, clos);
        episode(ici, suivi, null);
        IdentifiantValeur photos = valeur(ici, "categorie-de-piece-jointe");
        Instant deposee = MAINTENANT.plusSeconds(1_800);
        UUID piece = piece(ici, actif, photos, deposee);
        String code = jdbcDeLApplication().queryForObject("select code from valeur_referentiel where id = ?",
                String.class, dialecte().versBase(photos.valeur()));

        assertThat(faits.usagers(ici)).containsExactlyInAnyOrder(
                new FaitsDeLUsager(actif, MAINTENANT, consulte, Optional.of(clos)),
                new FaitsDeLUsager(suivi, MAINTENANT, MAINTENANT, Optional.empty()),
                new FaitsDeLUsager(inactif, MAINTENANT, MAINTENANT, Optional.empty()));
        assertThat(faits.piecesJointes(ici)).containsExactly(new FaitsDUnePiece(piece, actif, photos, code, deposee));
        assertThat(faits.usagerPresent(ici, actif)).isTrue();
        assertThat(faits.usagerPresent(ici, UUID.randomUUID())).isFalse();
        assertThat(faits.usagerPresent(ailleurs, actif)).isFalse();
        assertThat(faits.usagers(ailleurs)).isEmpty();
        assertThat(faits.piecesJointes(ailleurs)).isEmpty();
    }

    @Test
    @DisplayName("faits : les entrées du journal avant un seuil se comptent jusqu'à la première qui désigne un usager "
            + "gelé, sans aucune de ses entrées")
    default void entreesDuJournalRetenues() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        FaitsDeConservation faits = sousLaPortee(FaitsDeConservation.class, faitsDeConservation());
        UUID premier = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        Instant ancien = Instant.parse("2025-01-15T12:00:00Z");
        journal(ici, null, "CONSULTER_DOSSIER", ancien, 1L);
        journal(ici, premier, "CONSULTER_DOSSIER", ancien.plusSeconds(60), 2L);
        journal(ici, second, "CONSULTER_DOSSIER", ancien.plusSeconds(120), 3L);
        journal(ici, null, "CONSULTER_DOSSIER", ancien.plusSeconds(180), 4L);
        journal(ici, null, "CONSULTER_DOSSIER", ancien.plusSeconds(240), null);
        journal(ici, premier, "CONSULTER_DOSSIER", Instant.parse("2026-11-01T12:00:00Z"), 5L);
        journal(ailleurs, null, "CONSULTER_DOSSIER", ancien, 1L);
        Instant seuil = Instant.parse("2026-01-01T00:00:00Z");

        assertThat(faits.entreesDuJournalAvant(ici, seuil, Set.of())).isEqualTo(5);
        assertThat(faits.entreesDuJournalAvant(ici, seuil, Set.of(second))).isEqualTo(3);
        assertThat(faits.entreesDuJournalAvant(ici, seuil, Set.of(premier, second))).isEqualTo(2);
        assertThat(faits.entreesDuJournalAvant(ici, ancien.plusSeconds(61), Set.of(UUID.randomUUID()))).isEqualTo(2);
        assertThat(faits.entreesDuJournalAvant(ailleurs, seuil, Set.of())).isEqualTo(1);
    }
}
