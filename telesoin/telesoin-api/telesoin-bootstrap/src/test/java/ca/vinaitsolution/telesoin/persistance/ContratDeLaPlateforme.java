package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.incident.EmpreinteDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.EtatDuSignal;
import ca.vinaitsolution.telesoin.domain.incident.GraviteDIncident;
import ca.vinaitsolution.telesoin.domain.incident.JournalDesSignauxDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.SignalDAlerte;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.journal.JournalDeLExploitation;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.ContenuDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotEmpreinteDEnvironnement;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotJoursFeries;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotNotesDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.ElementDeNote;
import ca.vinaitsolution.telesoin.domain.plateforme.EmpreinteDEnvironnement;
import ca.vinaitsolution.telesoin.domain.plateforme.EmpreinteDisparue;
import ca.vinaitsolution.telesoin.domain.plateforme.JourFerie;
import ca.vinaitsolution.telesoin.domain.plateforme.NatureDEnvironnement;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersionInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.PublicDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.RubriqueDeNote;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Contrat des ports de la plateforme portés en JPA au lot h-8 (US-609-h8, ADR-0229) — notes de version, empreinte
 * d'environnement de la base, journal de l'exploitation, registre des incidents et jours fériés —, joué sur chaque
 * SGBD : un brouillon se réécrit, une note publiée garde ses éléments, un numéro annoncé deux fois est un refus
 * métier; l'empreinte ne s'estampille qu'une fois; le journal de l'exploitation ne rend que les actes de
 * l'exploitation, de la période et de l'établissement visé, paginés en base; deux notifications simultanées du même
 * signal n'en consignent qu'une, sans erreur. Les ports communs à la plateforme ne visent aucun établissement :
 * ils sont appelés tels quels; le journal de l'exploitation, lui, se lit sous la portée de l'exploitation.
 */
public interface ContratDeLaPlateforme extends BaseDuContratJpa {

    /** Un instant de référence, à la microseconde : la précision des deux SGBD. */
    Instant A = Instant.parse("2026-12-13T16:00:00.654321Z");

    DepotNotesDeVersion depotDesNotesDeVersion();

    DepotEmpreinteDEnvironnement depotDeLEmpreinte();

    DepotJournal depotDuJournal();

    JournalDeLExploitation journalDeLExploitation();

    JournalDesSignauxDAlerte journalDesSignaux();

    DepotJoursFeries depotDesJoursFeries();

    private static String numeroNeuf() {
        return "9." + UUID.randomUUID().toString().substring(0, 8);
    }

    private static LocalDate jourLointain() {
        return LocalDate.of(ThreadLocalRandom.current().nextInt(2200, 9000), 3, 2);
    }

    private static ContenuDeLaNote contenu(String numero, LocalDate effet, List<ElementDeNote> elements,
                                           String titreAnglais) {
        return new ContenuDeLaNote(numero, "Mise à jour " + numero, effet.minusDays(7), effet, elements, titreAnglais);
    }

    @Test
    @DisplayName("notes de version : un brouillon se réécrit, éléments compris; publiée, la note garde ses éléments; "
            + "un numéro déjà annoncé est un refus métier")
    default void notesDeVersion() {
        DepotNotesDeVersion depot = depotDesNotesDeVersion();
        LocalDate effet = jourLointain();
        String numero = numeroNeuf();
        ElementDeNote nouveaute = new ElementDeNote(RubriqueDeNote.NOUVEAUTE, PublicDeLaNote.UTILISATEURS,
                "Le calendrier se lit à la semaine.", "The calendar reads by week.");
        ElementDeNote impact = new ElementDeNote(RubriqueDeNote.IMPACT_CONNU, PublicDeLaNote.ADMINISTRATEURS,
                "Les réglages de l'agenda sont repris.", null);
        ElementDeNote modification = new ElementDeNote(RubriqueDeNote.MODIFICATION, PublicDeLaNote.UTILISATEURS,
                "Le tri des tâches change.", null);
        NoteDeVersion brouillon = NoteDeVersion.rediger(UUID.randomUUID(),
                contenu(numero, effet, List.of(nouveaute, impact), "Update " + numero),
                new NoteDeVersion.Signature("exploitation", A));
        depot.enregistrer(brouillon);
        assertThat(depot.parIdentifiant(brouillon.identifiant())).get().usingRecursiveComparison().isEqualTo(brouillon);

        NoteDeVersion modifiee = brouillon.modifier(contenu(numero, effet, List.of(modification), null));
        depot.enregistrer(modifiee);
        assertThat(depot.parIdentifiant(brouillon.identifiant())).get().usingRecursiveComparison().isEqualTo(modifiee);

        NoteDeVersion publiee = modifiee.publier(new NoteDeVersion.Signature("diffusion", A.plusSeconds(60)),
                effet.minusDays(10));
        depot.enregistrer(publiee);
        assertThat(depot.parIdentifiant(brouillon.identifiant())).get().usingRecursiveComparison().isEqualTo(publiee);

        NoteDeVersion suivante = NoteDeVersion.rediger(UUID.randomUUID(),
                contenu(numeroNeuf(), effet.plusDays(1), List.of(), null), new NoteDeVersion.Signature("exploitation", A));
        depot.enregistrer(suivante);
        assertThat(depot.toutes()).filteredOn(note -> Set.of(publiee.identifiant(), suivante.identifiant())
                .contains(note.identifiant())).extracting(NoteDeVersion::identifiant)
                .as("la date d'effet la plus récente d'abord").containsExactly(suivante.identifiant(),
                        publiee.identifiant());
        assertThat(depot.toutes()).filteredOn(note -> note.identifiant().equals(publiee.identifiant()))
                .singleElement().usingRecursiveComparison().isEqualTo(publiee);

        NoteDeVersion homonyme = NoteDeVersion.rediger(UUID.randomUUID(), contenu(numero, effet, List.of(), null),
                new NoteDeVersion.Signature("exploitation", A));
        assertThatThrownBy(() -> depot.enregistrer(homonyme)).isInstanceOf(NoteDeVersionInvalide.class)
                .hasMessageContaining(numero);
        assertThat(depot.parIdentifiant(homonyme.identifiant())).isEmpty();
    }

    @Test
    @DisplayName("empreinte : une base en attente est estampillée une fois, par la première; une base qui l'a perdue "
            + "est refusée")
    default void empreinteDEnvironnement() {
        DepotEmpreinteDEnvironnement depot = depotDeLEmpreinte();
        EmpreinteDEnvironnement enVigueur = depot.lire().orElseThrow();
        EmpreinteDEnvironnement premiere = new EmpreinteDEnvironnement(NatureDEnvironnement.FORMATION,
                UUID.randomUUID(), A, "premier démarrage");
        EmpreinteDEnvironnement seconde = new EmpreinteDEnvironnement(NatureDEnvironnement.TEST, UUID.randomUUID(),
                A.plusSeconds(1), "premier démarrage");

        assertThat(depot.estampiller(seconde)).as("une empreinte inscrite n'est jamais réécrite").isEqualTo(enVigueur);
        // La base partagée par les essais est estampillée : chaque cas s'éprouve dans une transaction annulée.
        transactions().executeWithoutResult(statut -> {
            statut.setRollbackOnly();
            jdbcDeLApplication().update("update empreinte_d_environnement set nature = null, identifiant = null, "
                    + "estampillee_le = null, origine = null");
            assertThat(depot.lire()).as("en attente").isEmpty();
            assertThat(depot.estampiller(premiere)).isEqualTo(premiere);
            assertThat(depot.estampiller(seconde)).isEqualTo(premiere);
            assertThat(depot.lire()).contains(premiere);
        });
        transactions().executeWithoutResult(statut -> {
            statut.setRollbackOnly();
            jdbcDeLApplication().update("delete from empreinte_d_environnement");
            assertThatThrownBy(depot::lire).isInstanceOf(EmpreinteDisparue.class);
        });
        assertThat(depot.lire()).contains(enVigueur);
    }

    @Test
    @DisplayName("journal de l'exploitation : les seuls actes d'un super-administrateur venus d'ailleurs, de la période, "
            + "bornes comprises, et de l'établissement visé, le plus récent d'abord, paginés en base")
    default void actesDeLExploitation() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        IdentifiantEtablissement exploitation = etablissementNeuf();
        Instant midi = Instant.parse("1991-01-01T12:00:00.000001Z")
                .plus(Duration.ofDays(ThreadLocalRandom.current().nextInt(3_000)));
        Set<Role> superAdministrateur = Set.of(Role.ROLE_TS_SUPER_ADMIN);
        EntreeJournal aMidi = acte(ici, superAdministrateur, midi, exploitation);
        EntreeJournal avant = acte(ici, superAdministrateur, midi.minusSeconds(60), exploitation);
        EntreeJournal chezLeVoisin = acte(ailleurs, superAdministrateur, midi.minusSeconds(30), exploitation);
        List.of(aMidi, avant, chezLeVoisin,
                acte(ici, superAdministrateur, midi.minusSeconds(10), null),
                acte(ici, Set.of(Role.ROLE_TS_ADMINISTRATION), midi.minusSeconds(20), exploitation),
                acte(ici, superAdministrateur, midi.minus(Duration.ofDays(2)), exploitation),
                acte(ici, superAdministrateur, midi.plusNanos(1_000), exploitation))
                .forEach(depotDuJournal()::consigner);
        FenetreTemporelle jour = new FenetreTemporelle(midi.minus(Duration.ofHours(12)), midi.plusNanos(999));

        Page<EntreeJournal> premiere = lire(jour, Optional.of(ici), new Pagination(0, 1));
        Page<EntreeJournal> suivante = lire(jour, Optional.of(ici), new Pagination(1, 1));
        Page<EntreeJournal> partout = lire(jour, Optional.empty(), new Pagination(0, 10));

        assertThat(premiere.total()).isEqualTo(2);
        assertThat(premiere.elements()).singleElement().satisfies(lu -> {
            assertThat(lu.identifiant()).isEqualTo(aMidi.identifiant());
            assertThat(lu.etablissement()).isEqualTo(ici);
            assertThat(lu.auteur()).isEqualTo("exploitant.h8");
            assertThat(lu.rolesDeLAuteur()).isEqualTo(superAdministrateur);
            assertThat(lu.acte()).isEqualTo(ActeJournalise.ADMINISTRER_UN_ETABLISSEMENT);
            assertThat(lu.usagerConcerne()).isNull();
            assertThat(lu.survenuA()).isEqualTo(midi);
            assertThat(lu.dureeMillisecondes()).isEqualTo(12);
            assertThat(lu.reussi()).isTrue();
            assertThat(lu.provenance()).isEqualTo(exploitation);
        });
        assertThat(suivante.elements()).extracting(EntreeJournal::identifiant).containsExactly(avant.identifiant());
        assertThat(partout.elements()).extracting(EntreeJournal::identifiant)
                .containsExactly(aMidi.identifiant(), chezLeVoisin.identifiant(), avant.identifiant());
        assertThat(partout.total()).isEqualTo(3);
    }

    private Page<EntreeJournal> lire(FenetreTemporelle periode, Optional<IdentifiantEtablissement> vise,
                                     Pagination pagination) {
        return cloisonnement().contourner(MotifDeContournement.EXPLOITATION,
                () -> journalDeLExploitation().actesSurLesEtablissements(periode, vise, pagination));
    }

    private static EntreeJournal acte(IdentifiantEtablissement vise, Set<Role> roles, Instant survenuA,
                                      IdentifiantEtablissement provenance) {
        return new EntreeJournal(UUID.randomUUID(), vise, "exploitant.h8", roles,
                ActeJournalise.ADMINISTRER_UN_ETABLISSEMENT, null, survenuA, 12, true, provenance);
    }

    @Test
    @DisplayName("incidents : deux notifications simultanées du même signal n'en consignent qu'une, sans erreur")
    default void signauxSimultanes() throws Exception {
        JournalDesSignauxDAlerte journal = journalDesSignaux();
        Instant debut = Instant.parse("2300-01-01T00:00:00.000001Z")
                .plus(Duration.ofHours(ThreadLocalRandom.current().nextInt(500_000)));
        SignalDAlerte signal = new SignalDAlerte(new EmpreinteDAlerte(UUID.randomUUID().toString().replace("-", "").substring(0, 16)),
                "TelesoinInstanceInjoignable", GraviteDIncident.P1, EtatDuSignal.DECLENCHE, "Une instance ne répond plus.",
                debut, Optional.empty(), debut);

        List<Boolean> simultanees = PlanificationEtTerrainDuContratJpa.ensemble(() -> journal.consigner(signal));

        assertThat(simultanees).containsOnlyOnce(true).hasSize(PlanificationEtTerrainDuContratJpa.FILS);
        assertThat(journal.consigner(signal)).isFalse();
    }

    @Test
    @DisplayName("jours fériés : un jour déjà inscrit est refusé par la base, sans toucher au premier")
    default void jourFerieEnDouble() {
        DepotJoursFeries depot = depotDesJoursFeries();
        LocalDate jour = jourLointain();
        JourFerie premier = new JourFerie(jour, "Congé du contrat", null, new JourFerie.Inscription("exploitant", A));
        depot.inscrire(premier);
        try {
            assertThatThrownBy(() -> depot.inscrire(new JourFerie(jour, "Doublon", "Duplicate",
                    new JourFerie.Inscription("intrus", A)))).isInstanceOf(DataIntegrityViolationException.class);
            assertThat(depot.le(jour)).contains(premier);
        } finally {
            depot.retirer(jour);
        }
    }
}
