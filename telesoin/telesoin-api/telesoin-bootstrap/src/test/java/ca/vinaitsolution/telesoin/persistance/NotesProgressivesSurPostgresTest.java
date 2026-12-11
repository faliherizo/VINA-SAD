package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.intervention.BrouillonDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.DepotBrouillonsDeNotes;
import ca.vinaitsolution.telesoin.domain.intervention.DepotGabaritsDeNotes;
import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.intervention.DepotRetraitsDeGabarits;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritUtilise;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.intervention.StatutDeBrouillon;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Devis 4.5 et 4.9 — sur la vraie base (Liquibase 100, ADR-0057) : les adaptateurs relisent ce qu'ils écrivent,
 * la version la plus récente d'un gabarit fait foi, l'inscription écrit la note et ferme le brouillon ensemble,
 * et la base refuse de réécrire un brouillon clos, d'effacer un brouillon ou de réécrire une version de gabarit.
 */
@DisplayName("Brouillons de notes et gabarits sur PostgreSQL (Liquibase 100, 101)")
class NotesProgressivesSurPostgresTest extends SurPostgresReel {

    @Autowired private DepotBrouillonsDeNotes brouillons;
    @Autowired private DepotGabaritsDeNotes gabarits;
    @Autowired private DepotRetraitsDeGabarits retraits;
    @Autowired private DepotInterventions interventions;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ConsulterLesReferentiels referentiels;

    private final Instant t0 = Instant.now().truncatedTo(ChronoUnit.MICROS);
    private final IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
    private final IdentifiantValeur type = new IdentifiantValeur(UUID.randomUUID());
    private IdentifiantEtablissement ici;
    private ContexteAutorisation contexte;

    @BeforeEach
    void preparer() {
        ici = nouvelEtablissement();
        contexte = new ContexteAutorisation("inf.essai", ici, Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT));
    }

    private BrouillonDeNote ouvert(String auteur, Instant le) {
        BrouillonDeNote brouillon = BrouillonDeNote.ouvrir(new BrouillonDeNote.Ouverture(UUID.randomUUID(), ici, usager,
                auteur, new GabaritUtilise("VISITE", 2), le), new BrouillonDeNote.Contenu(null, "Constat :", null, null));
        brouillons.enregistrer(brouillon);
        return brouillon;
    }

    @Test
    @DisplayName("le brouillon se relit tel qu'enregistré; « mes brouillons » ne liste que ceux en cours de l'auteur")
    void brouillonRelu() {
        BrouillonDeNote premier = ouvert("inf.essai", t0);
        BrouillonDeNote second = ouvert("inf.essai", t0.plusSeconds(5));
        ouvert("autre.essai", t0);
        // Critère 3.6 : le service choisi se garde avec le brouillon (vérifié seulement à l'inscription).
        premier.enregistrer("inf.essai", new BrouillonDeNote.Contenu(type, "Pansement refait", 20, t0.minusSeconds(60),
                new IdentifiantValeur(UUID.randomUUID())), t0.plusSeconds(10));
        brouillons.enregistrer(premier);

        assertThat(brouillons.parIdentifiant(contexte, premier.identifiant())).hasValueSatisfying(relu -> {
            assertThat(relu.contenu()).isEqualTo(premier.contenu());
            assertThat(relu.gabarit()).contains(new GabaritUtilise("VISITE", 2));
            assertThat(relu.modifieA()).isEqualTo(t0.plusSeconds(10));
            assertThat(relu.statut()).isEqualTo(StatutDeBrouillon.EN_COURS);
        });
        assertThat(brouillons.enCoursDe(contexte, usager, "inf.essai", 10)).extracting(BrouillonDeNote::identifiant)
                .containsExactly(premier.identifiant(), second.identifiant());
        assertThat(brouillons.parIdentifiant(new ContexteAutorisation("x", nouvelEtablissement(), Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT)), premier.identifiant())).isEmpty();
    }

    @Test
    @DisplayName("une sauvegarde concurrente d'un brouillon clos entre-temps reçoit le refus métier, et non l'erreur de la base")
    void sauvegardeApresFermetureConcurrente() {
        BrouillonDeNote supprime = ouvert("inf.essai", t0);
        BrouillonDeNote perime = brouillons.parIdentifiant(contexte, supprime.identifiant()).orElseThrow();
        supprime.supprimer("inf.essai", t0.plusSeconds(5));
        brouillons.enregistrer(supprime);
        perime.enregistrer("inf.essai", new BrouillonDeNote.Contenu(null, "Sauvegarde automatique", null, null),
                t0.plusSeconds(6));

        assertThatThrownBy(() -> brouillons.enregistrer(perime))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("supprimé");
        assertThat(brouillons.parIdentifiant(contexte, supprime.identifiant()).orElseThrow().statut())
                .isEqualTo(StatutDeBrouillon.SUPPRIME);
    }

    @Test
    @DisplayName("l'inscription écrit la note et ferme le brouillon; clos, il ne se réécrit plus")
    void inscription() {
        BrouillonDeNote brouillon = ouvert("inf.essai", t0);
        // La note, elle, référence une vraie valeur du référentiel (clé étrangère).
        IdentifiantValeur appel = new IdentifiantValeur(UUID.fromString(referentiels.options(contexte,
                NoteIntervention.REFERENTIEL_DU_TYPE, null, "fr").stream()
                .filter(vue -> vue.code().equals("APPEL_TELEPHONIQUE")).findFirst().orElseThrow().id()));
        IdentifiantValeur service = new IdentifiantValeur(UUID.fromString(referentiels.options(contexte,
                NoteIntervention.REFERENTIEL_DU_SERVICE, null, "fr").getFirst().id()));
        NoteIntervention note = NoteIntervention.consigner(usager, ici, appel, "Pansement refait", Duration.ofMinutes(20),
                null, "inf.essai", t0, t0.plusSeconds(30)).auService(service);
        BrouillonDeNote perime = brouillons.parIdentifiant(contexte, brouillon.identifiant()).orElseThrow();
        brouillon.marquerInscrit("inf.essai", note, t0.plusSeconds(30));

        brouillons.inscrire(brouillon, note);
        perime.enregistrer("inf.essai", new BrouillonDeNote.Contenu(null, "Sauvegarde automatique", null, null),
                t0.plusSeconds(31));
        assertThatThrownBy(() -> brouillons.enregistrer(perime))
                .as("la sauvegarde automatique concurrente d'un brouillon inscrit est un refus métier")
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà inscrit");

        assertThat(interventions.note(contexte, note.identifiant())).hasValueSatisfying(relue ->
                assertThat(relue.service()).as("critère 3.6 : le service de la note se relit").contains(service));
        NoteIntervention sansService = NoteIntervention.consigner(usager, ici, appel, "Appel", Duration.ofMinutes(5),
                null, "inf.essai", t0, t0.plusSeconds(40));
        interventions.consigner(sansService);
        assertThat(interventions.note(contexte, sansService.identifiant()).orElseThrow().service()).isEmpty();
        NoteIntervention serviceInconnu = NoteIntervention.consigner(usager, ici, appel, "Appel", Duration.ofMinutes(5),
                null, "inf.essai", t0, t0.plusSeconds(50)).auService(new IdentifiantValeur(UUID.randomUUID()));
        assertThatThrownBy(() -> interventions.consigner(serviceInconnu))
                .as("la clé étrangère refuse un service hors du référentiel")
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        assertThat(brouillons.parIdentifiant(contexte, brouillon.identifiant())).hasValueSatisfying(relu -> {
            assertThat(relu.statut()).isEqualTo(StatutDeBrouillon.INSCRIT);
            assertThat(relu.note()).contains(note.identifiant());
            assertThat(relu.contenu().texte()).isEmpty();
            assertThat(relu.closA()).contains(t0.plusSeconds(30));
        });
        assertThat(brouillons.enCoursDe(contexte, usager, "inf.essai", 10)).isEmpty();
        assertThatThrownBy(() -> jdbc.update("update note_brouillon set modifie_a = modifie_a where identifiant = ?",
                brouillon.identifiant())).hasMessageContaining("une fois clos");
    }

    @Test
    @DisplayName("un brouillon en cours ne change pas d'auteur, et aucun brouillon ne s'efface")
    void verrous() {
        BrouillonDeNote brouillon = ouvert("inf.essai", t0);

        assertThatThrownBy(() -> jdbc.update("update note_brouillon set auteur = 'autre' where identifiant = ?",
                brouillon.identifiant())).hasMessageContaining("ne se supprime pas");
        assertThatThrownBy(() -> jdbc.update("update note_brouillon set gabarit_version = 1 where identifiant = ?",
                brouillon.identifiant())).as("US-615 : la version citée ne change pas")
                .hasMessageContaining("ne se supprime pas");
        assertThatThrownBy(() -> jdbc.update("insert into note_brouillon (identifiant, etablissement, usager_id, "
                + "auteur, gabarit, ouvert_a, modifie_a, texte, statut) values (?, ?, ?, 'a', 'VISITE', now(), now(), "
                + "'', 'EN_COURS')", UUID.randomUUID(), ici.code(), usager.valeur()))
                .as("US-615 : un gabarit cité l'est avec sa version").hasMessageContaining("ck_note_brouillon_gabarit_version");
        assertThatThrownBy(() -> jdbc.update("delete from note_brouillon where identifiant = ?",
                brouillon.identifiant())).hasMessageContaining("ne se supprime pas");
        assertThatThrownBy(() -> jdbc.update("update note_brouillon set statut = 'INSCRIT', clos_a = ? "
                + "where identifiant = ?", java.sql.Timestamp.from(t0), brouillon.identifiant()))
                .hasMessageContaining("ck_note_brouillon_cloture");
    }

    @Test
    @DisplayName("la version la plus récente de chaque gabarit fait foi; aucune version ne se réécrit")
    void gabaritsEnVersions() {
        Applicabilite domicile = new Applicabilite(Set.of("INFIRMIERE"), Set.of(), Set.of(), Set.of(), Set.of("T1"),
                Set.of("DOMICILE"));
        GabaritDeNote v1 = GabaritDeNote.definir(UUID.randomUUID(), ici, "VISITE", new GabaritDeNote.Definition(
                "Visite", type, "Constat :", domicile, true), Optional.empty(), "pilote", t0);
        gabarits.definir(v1);
        GabaritDeNote v2 = GabaritDeNote.definir(UUID.randomUUID(), ici, "VISITE", new GabaritDeNote.Definition(
                "Visite à domicile", null, "Constat :\nSuite :", null, false), Optional.of(v1), "pilote",
                t0.plusSeconds(5));
        gabarits.definir(v2);
        GabaritDeNote appel = GabaritDeNote.definir(UUID.randomUUID(), ici, "APPEL", new GabaritDeNote.Definition(
                "Appel", null, "Motif :", null, true), Optional.empty(), "pilote", t0);
        gabarits.definir(appel);

        assertThat(gabarits.enVigueur(ici)).containsExactly(appel, v2);
        assertThat(gabarits.enVigueur(ici, "VISITE")).contains(v2);
        assertThat(gabarits.enVigueur(ici, "INCONNU")).isEmpty();
        assertThat(gabarits.enVigueur(nouvelEtablissement())).isEmpty();
        assertThat(jdbc.queryForObject("select applicabilite from gabarit_de_note where identifiant = ?", String.class,
                v1.identifiant())).contains("DOMICILE", "INFIRMIERE", "T1");
        assertThatThrownBy(() -> jdbc.update("update gabarit_de_note set libelle = 'x' where identifiant = ?",
                v1.identifiant())).hasMessageContaining("immuable");
        assertThatThrownBy(() -> jdbc.update("delete from gabarit_de_note where identifiant = ?", v1.identifiant()))
                .hasMessageContaining("immuable");
        assertThat(gabarits.versions(ici, "VISITE")).containsExactly(v2, v1);
        assertThat(gabarits.versions(ici, "INCONNU")).isEmpty();
    }

    @Test
    @DisplayName("US-615 — un retrait de version se relit, une fois par version, en ajout seul et borné à l'établissement")
    void retraitsDeVersions() {
        GabaritDeNote v1 = GabaritDeNote.definir(UUID.randomUUID(), ici, "VISITE", new GabaritDeNote.Definition(
                "Visite", null, "Constat :", null, true), Optional.empty(), "pilote", t0);
        gabarits.definir(v1);
        RetraitDeVersion retrait = v1.retirer(t0.plus(Duration.ofDays(1)), "pilote", "Fin du programme", t0);
        RetraitDeVersion autre = GabaritDeNote.definir(UUID.randomUUID(), ici, "APPEL", new GabaritDeNote.Definition(
                "Appel", null, "Motif :", null, true), Optional.empty(), "pilote", t0).retirer(null, "pilote", "Doublon",
                t0);

        retraits.consigner(retrait);
        retraits.consigner(autre);

        assertThat(retraits.retraits(ici, "VISITE")).containsExactly(retrait);
        assertThat(retraits.retraits(ici)).containsExactly(autre, retrait);
        assertThat(retraits.retraits(nouvelEtablissement())).isEmpty();
        assertThatThrownBy(() -> retraits.consigner(retrait))
                .as("une version ne se retire qu'une fois").isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("update gabarit_de_note_retrait set motif = 'x' where etablissement = ?",
                ici.code())).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from gabarit_de_note_retrait where etablissement = ?",
                ici.code())).hasMessageContaining("ajout seul");
    }
}
