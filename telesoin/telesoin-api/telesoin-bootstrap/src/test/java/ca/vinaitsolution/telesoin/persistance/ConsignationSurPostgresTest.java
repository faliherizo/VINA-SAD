package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.intervention.DocumenterUneIntervention;
import ca.vinaitsolution.telesoin.application.intervention.SeuilDeNoteTardive;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.exercice.DepotChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.DepotReglesDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.MouvementDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.RegleDeConsignation;
import ca.vinaitsolution.telesoin.domain.intervention.AddendaDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotParametres;
import ca.vinaitsolution.telesoin.domain.plateforme.ValeurDeParametre;
import ca.vinaitsolution.telesoin.domain.questionnaire.CorrectionDeFiche;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotCorrectionsDeFiches;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Devis 4.1, 4.6 et 4.7 — sur la vraie base (Liquibase 085, ADR-0039) : les adaptateurs relisent ce qu'ils
 * écrivent, la règle la plus récente fait foi, le registre des champs se rejoue dans son ordre, et la base
 * refuse de réécrire ou d'effacer une règle, un mouvement, un addenda ou une correction.
 */
@DisplayName("Consignation par champ d'exercice sur PostgreSQL (Liquibase 085)")
class ConsignationSurPostgresTest extends SurPostgresReel {

    @Autowired private DepotReglesDeConsignation regles;
    @Autowired private DepotChampsDExercice champs;
    @Autowired private DepotInterventions interventions;
    @Autowired private DepotCorrectionsDeFiches corrections;
    @Autowired private DocumenterUneIntervention documenter;
    @Autowired private ConsulterLesReferentiels referentiels;
    @Autowired private DepotParametres parametres;
    @Autowired private JdbcTemplate jdbc;

    private final Instant t0 = Instant.now().truncatedTo(ChronoUnit.MICROS);
    private IdentifiantEtablissement ici;
    private ContexteAutorisation contexte;

    @BeforeEach
    void preparer() {
        ici = nouvelEtablissement();
        contexte = new ContexteAutorisation("inf.essai", ici, Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT));
    }

    private IdentifiantValeur valeur(String type, String code) {
        return new IdentifiantValeur(UUID.fromString(referentiels.options(contexte, type, null, "fr").stream()
                .filter(vue -> vue.code().equals(code)).findFirst().orElseThrow().id()));
    }

    @Test
    @DisplayName("la définition la plus récente fait foi, champs compris; une règle sans champ se relit vide")
    void reglesEnVigueur() {
        IdentifiantValeur infirmiere = valeur("profession", "INFIRMIERE");
        IdentifiantValeur medecin = valeur("profession", "MEDECIN");
        regles.definir(new RegleDeConsignation(ici, NatureDeConsignation.TYPE_DE_NOTE, "T1", Set.of(infirmiere), true,
                Optional.of(new SignatureDeVersion("admin", t0))));
        regles.definir(new RegleDeConsignation(ici, NatureDeConsignation.TYPE_DE_NOTE, "T1", Set.of(infirmiere, medecin),
                false, Optional.of(new SignatureDeVersion("admin", t0.plusSeconds(5)))));
        regles.definir(new RegleDeConsignation(ici, NatureDeConsignation.FICHE_DE_FORMULAIRE, "GRILLE", Set.of(), true,
                Optional.of(new SignatureDeVersion("admin", t0))));

        assertThat(regles.enVigueur(ici, NatureDeConsignation.TYPE_DE_NOTE, "T1")).hasValueSatisfying(regle -> {
            assertThat(regle.champsAutorises()).containsExactlyInAnyOrder(infirmiere, medecin);
            assertThat(regle.motifDeCorrectionExige()).isFalse();
            assertThat(regle.definition()).contains(new SignatureDeVersion("admin", t0.plusSeconds(5)));
        });
        assertThat(regles.enVigueur(ici)).extracting(RegleDeConsignation::reference).containsExactly("GRILLE", "T1");
        assertThat(regles.enVigueur(ici, NatureDeConsignation.FICHE_DE_FORMULAIRE, "GRILLE"))
                .hasValueSatisfying(regle -> assertThat(regle.champsAutorises()).isEmpty());
        assertThat(regles.enVigueur(nouvelEtablissement())).isEmpty();
    }

    @Test
    @DisplayName("le registre des champs se rejoue dans l'ordre de son inscription, compte par compte")
    void registreDesChamps() {
        IdentifiantValeur infirmiere = valeur("profession", "INFIRMIERE");
        IdentifiantValeur medecin = valeur("profession", "MEDECIN");
        SignatureDeVersion admin = new SignatureDeVersion("admin", t0);
        champs.inscrire(new MouvementDExercice(ici, "inf.essai", infirmiere, true, admin));
        champs.inscrire(new MouvementDExercice(ici, "inf.essai", medecin, true, admin));
        champs.inscrire(new MouvementDExercice(ici, "inf.essai", infirmiere, false, admin));
        champs.inscrire(new MouvementDExercice(ici, "autre.essai", infirmiere, true, admin));

        assertThat(champs.mouvements(ici, "inf.essai")).extracting(MouvementDExercice::champ,
                MouvementDExercice::attribution).containsExactly(org.assertj.core.groups.Tuple.tuple(infirmiere, true),
                org.assertj.core.groups.Tuple.tuple(medecin, true), org.assertj.core.groups.Tuple.tuple(infirmiere, false));
        assertThat(champs.mouvements(ici, "inf.essai").getFirst().signature()).isEqualTo(admin);
        assertThat(jdbc.queryForList("select rang from champ_d_exercice_mouvement where etablissement = ? "
                + "and compte = 'inf.essai' order by rang", Long.class, ici.code())).containsExactly(1L, 2L, 3L);
    }

    @Test
    @DisplayName("addenda et corrections se relisent; une liste de notes vide ne lit rien")
    void addendaEtCorrections() {
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        NoteIntervention note = NoteIntervention.consigner(usager, ici,
                valeur(NoteIntervention.REFERENTIEL_DU_TYPE, "APPEL_TELEPHONIQUE"), "Appel", Duration.ofMinutes(5), null,
                "inf.essai", t0, t0);
        interventions.consigner(note);
        AddendaDeNote addenda = note.completer("Précision reçue.", "inf.essai", t0.plusSeconds(60));
        interventions.ajouterAddenda(addenda);

        assertThat(interventions.addendaDe(contexte, List.of(note.identifiant()))).containsExactly(addenda);
        assertThat(interventions.addendaDe(contexte, List.of())).isEmpty();
        assertThat(interventions.addendaDe(new ContexteAutorisation("x", nouvelEtablissement(), Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT)), List.of(note.identifiant()))).isEmpty();

        UUID corrigee = fiche(usager, t0);
        UUID corrective = fiche(usager, t0.plusSeconds(60));
        CorrectionDeFiche correction = new CorrectionDeFiche(UUID.randomUUID(), ici, usager, corrigee, corrective, null,
                "inf.essai", t0.plusSeconds(60));
        corrections.consigner(correction);
        assertThat(corrections.correctionsDe(contexte, usager)).containsExactly(correction);
        assertThat(corrections.correctionsDe(contexte, new IdentifiantUsager(UUID.randomUUID()))).isEmpty();
    }

    @Test
    @DisplayName("la base refuse de modifier ou d'effacer une règle, son champ, un mouvement, un addenda ou une correction")
    void ajoutSeul() {
        ConsignationDEssai.peupler(jdbc, ici, UUID.randomUUID(), "ajout-seul");
        for (String table : List.of("regle_de_consignation", "regle_de_consignation_champ",
                "champ_d_exercice_mouvement", "note_intervention_addenda", "fiche_correction")) {
            assertThatThrownBy(() -> jdbc.update("update " + table + " set etablissement = etablissement "
                    + "where etablissement = ?", ici.code())).as("modification de " + table)
                    .hasMessageContaining("refusé");
            assertThatThrownBy(() -> jdbc.update("delete from " + table + " where etablissement = ?", ici.code()))
                    .as("suppression de " + table).hasMessageContaining("refusé");
        }
    }

    @Test
    @DisplayName("le seuil de la note tardive se lit au paramètre de l'établissement, et l'addenda est journalisé")
    void seuilEtJournal() {
        parametres.ajouter(ici, new ValeurDeParametre(new CleDeModule(SeuilDeNoteTardive.MODULE),
                SeuilDeNoteTardive.PARAMETRE, "60", LocalDate.of(2000, 1, 1), "essai", t0));
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        NoteIntervention note = NoteIntervention.consigner(usager, ici,
                valeur(NoteIntervention.REFERENTIEL_DU_TYPE, "APPEL_TELEPHONIQUE"), "Appel", Duration.ofMinutes(5), null,
                "inf.essai", t0.minus(Duration.ofHours(2)), t0);
        interventions.consigner(note);

        documenter.completer(contexte, note.identifiant().toString(), "Précision.");

        assertThat(documenter.notesDe(contexte, usager, Pagination.premiere()).elements()).singleElement()
                .satisfies(vue -> {
                    assertThat(vue.tardive()).as("deux heures au-delà d'un seuil d'une heure").isTrue();
                    assertThat(vue.addenda()).hasSize(1);
                });
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = ? "
                + "and reussi = true", Integer.class, ici.code(), "AJOUTER_UN_ADDENDA")).isOne();
    }

    private UUID fiche(IdentifiantUsager usager, Instant le) {
        UUID fiche = UUID.randomUUID();
        jdbc.update("insert into reponse_questionnaire (id, usager_id, etablissement, code_questionnaire, numero_version, "
                + "repondue_a, auteur, mode_collecte) values (?, ?, ?, 'EVAL-D2', 1, ?, 'inf.essai', 'SAISIE_INTERVENANT')",
                fiche, usager.valeur(), ici.code(), LocalDateTime.ofInstant(le, java.time.ZoneOffset.UTC));
        return fiche;
    }
}
