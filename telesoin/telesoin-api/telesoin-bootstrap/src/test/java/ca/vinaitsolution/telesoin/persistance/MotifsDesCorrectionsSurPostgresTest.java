package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;


import ca.vinaitsolution.telesoin.application.cyclevie.CyclesDeVie;
import ca.vinaitsolution.telesoin.application.intervention.DocumenterUneIntervention;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.application.tache.GererLesTaches;
import ca.vinaitsolution.telesoin.application.tache.MotifDeReassignation;
import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotParametres;
import ca.vinaitsolution.telesoin.domain.plateforme.ValeurDeParametre;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.tache.CycleDeVieDesTaches;
import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.tache.Tache;
import ca.vinaitsolution.telesoin.domain.tache.TransitionDeTache;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Devis 2.7, 4.6, 4.7 et 5.5 — sur la vraie base : la réassignation d'une tâche et la rectification
 * d'une note sont tracées, motivées et journalisées (Liquibase 070).
 *
 * <p>Ce qui est éprouvé de bout en bout, cas d'utilisation, aspect de journalisation et schéma
 * compris : le motif exigé et son refus, la ligne d'historique en ajout seul et sa contrainte de
 * nature, la règle levée par le paramètre de l'établissement, le cloisonnement par établissement,
 * l'original d'une note intact et la rectification antérieure relue sans motif inventé.
 */
@DisplayName("Motifs de réassignation et de rectification sur PostgreSQL (Liquibase 070)")
class MotifsDesCorrectionsSurPostgresTest extends SurPostgresReel {

    @Autowired private GererLesTaches gererLesTaches;
    @Autowired private DocumenterUneIntervention documenter;
    @Autowired private DepotTaches taches;
    @Autowired private DepotInterventions interventions;
    @Autowired private DepotParametres parametres;
    @Autowired private CyclesDeVie cycles;
    @Autowired private ConsulterLesReferentiels referentiels;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotComptes comptes;

    private final Instant t0 = Instant.now().truncatedTo(ChronoUnit.MICROS);
    private IdentifiantEtablissement etablissement;
    private ContexteAutorisation contexte;
    /** La collègue à qui la tâche se confie : un compte de l'établissement qui gère les tâches (ADR-0203). */
    private String lavoie;

    @BeforeEach
    void preparer() {
        etablissement = nouvelEtablissement();
        lavoie = ouvrirUnCompte("inf.lavoie.", Role.ROLE_TS_INTERVENANT);
        contexte = new ContexteAutorisation("inf.essai", etablissement, Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT));
    }

    private Tache tacheEnregistree() {
        Tache tache = Tache.ouvrir(new Tache.Ouverture(new IdentifiantUsager(UUID.randomUUID()), etablissement,
                "Rappeler pour la saturation", t0.plus(Duration.ofDays(1)), "inf.gagnon", null,
                OrigineTache.MANUELLE, null, "inf.gagnon"), cycles.enVigueur(etablissement, CycleDeVieDesTaches.OBJET), t0);
        taches.enregistrer(tache);
        return tache;
    }

    private int actes(String acte, boolean reussi) {
        return jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = ? "
                + "and reussi = ?", Integer.class, etablissement.code(), acte, reussi);
    }

    @Test
    @DisplayName("réassignation : refusée sans motif et journalisée en échec; motivée, une ligne en ajout seul et l'acte au journal")
    void reassignationTracee() {
        Tache tache = tacheEnregistree();
        String identifiant = tache.identifiant().toString();

        assertThatThrownBy(() -> gererLesTaches.reassigner(contexte, identifiant,
                new GererLesTaches.Reassignation(lavoie, " ")))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("exige un motif");
        assertThat(actes("REASSIGNER_UNE_TACHE", false)).isEqualTo(1);
        assertThat(taches.historique(contexte, tache.identifiant()).transitions()).hasSize(1);

        gererLesTaches.reassigner(contexte, identifiant,
                new GererLesTaches.Reassignation(lavoie, "Congé de l'infirmière"));

        assertThat(actes("REASSIGNER_UNE_TACHE", true)).isEqualTo(1);
        assertThat(taches.tache(contexte, tache.identifiant()).orElseThrow().assigneA()).contains(lavoie);
        TransitionDeTache ligne = taches.historique(contexte, tache.identifiant()).transitions().getLast();
        assertThat(ligne.estReassignation()).isTrue();
        assertThat(ligne.de()).isEqualTo("A_FAIRE");
        assertThat(ligne.vers()).isEqualTo("A_FAIRE");
        assertThat(ligne.transition()).isNull();
        assertThat(ligne.auteur()).isEqualTo("inf.essai");
        assertThat(ligne.motif()).isEqualTo("Congé de l'infirmière");
        assertThat(ligne.reassignation()).isEqualTo(new TransitionDeTache.ChangementDePorteur("inf.gagnon", lavoie));
        assertThat(gererLesTaches.historique(contexte, identifiant).complet()).isTrue();

        assertThatThrownBy(() -> jdbc.update("update tache_transition set motif = 'x' where identifiant = ?",
                ligne.identifiant())).as("la ligne de réassignation est en ajout seul, comme toute autre")
                .hasMessageContaining("ajout seul");
    }

    private String ouvrirUnCompte(String prefixe, Role role) {
        String identifiant = prefixe + etablissement.code().toLowerCase();
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, etablissement,
                identifiant, Set.of(role), "empreinte", false), t0));
        return identifiant;
    }

    @Test
    @DisplayName("réassignation : l'usager et son proche, comptes de l'établissement, ne reçoivent pas de tâche")
    void porteurNonAdmissible() {
        Tache tache = tacheEnregistree();
        String usager = ouvrirUnCompte("usager.", Role.ROLE_TS_USAGER);
        String proche = ouvrirUnCompte("proche.", Role.ROLE_TS_PROCHE);

        for (String porteur : List.of(usager, proche, "inconnu.total")) {
            assertThatThrownBy(() -> gererLesTaches.reassigner(contexte, tache.identifiant().toString(),
                    new GererLesTaches.Reassignation(porteur, "Absence")))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ne peut pas recevoir de tâche");
        }
        assertThat(taches.tache(contexte, tache.identifiant()).orElseThrow().assigneA()).contains("inf.gagnon");
        assertThat(taches.historique(contexte, tache.identifiant()).transitions()).hasSize(1);
    }

    @Test
    @DisplayName("réassignation : le paramètre de l'établissement lève l'exigence du motif, sans lever la trace")
    void motifFacultatifSelonLEtablissement() {
        parametres.ajouter(etablissement, new ValeurDeParametre(new CleDeModule(MotifDeReassignation.MODULE),
                MotifDeReassignation.PARAMETRE, "false", LocalDate.of(2000, 1, 1), "essai", t0));
        Tache tache = tacheEnregistree();

        gererLesTaches.reassigner(contexte, tache.identifiant().toString(),
                new GererLesTaches.Reassignation(lavoie, null));

        TransitionDeTache ligne = taches.historique(contexte, tache.identifiant()).transitions().getLast();
        assertThat(ligne.estReassignation()).isTrue();
        assertThat(ligne.motif()).isNull();
        assertThat(gererLesTaches.file(contexte, null, Pagination.premiere()).elements())
                .allSatisfy(vue -> assertThat(vue.motifDeReassignationExige()).isFalse());
    }

    @Test
    @DisplayName("réassignation : la tâche d'un autre établissement est introuvable, et rien n'est écrit")
    void reassignationCloisonnee() {
        Tache tache = tacheEnregistree();
        ContexteAutorisation ailleurs = new ContexteAutorisation("inf.ailleurs", nouvelEtablissement(), Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));

        assertThatThrownBy(() -> gererLesTaches.reassigner(ailleurs, tache.identifiant().toString(),
                new GererLesTaches.Reassignation(lavoie, "Absence")))
                .isInstanceOf(RessourceIntrouvable.class);
        assertThat(taches.historique(contexte, tache.identifiant()).transitions()).hasSize(1);
    }

    @Test
    @DisplayName("la base refuse une réassignation qui changerait l'état, et des porteurs sur une transition")
    void contrainteDeNature() {
        Tache tache = tacheEnregistree();
        String insertion = """
                insert into tache_transition (identifiant, tache_id, rang, etablissement, usager_id, de, vers,
                    transition, version_du_cycle, auteur, survenue_a, motif, est_reassignation,
                    intervenant_avant, intervenant_apres)
                values (?, ?, 9, ?, ?, ?, ?, ?, 1, 'essai', current_timestamp, null, ?, ?, ?)""";
        Object[] changeLEtat = {UUID.randomUUID(), tache.identifiant(), etablissement.code(), tache.usager().valeur(),
            "A_FAIRE", "FAITE", null, true, "a", "b"};
        Object[] transitionAvecPorteurs = {UUID.randomUUID(), tache.identifiant(), etablissement.code(),
            tache.usager().valeur(), "A_FAIRE", "FAITE", "TERMINER", false, "a", null};

        assertThatThrownBy(() -> jdbc.update(insertion, changeLEtat)).hasMessageContaining("ck_tache_transition_nature");
        assertThatThrownBy(() -> jdbc.update(insertion, transitionAvecPorteurs))
                .hasMessageContaining("ck_tache_transition_nature");
    }

    private NoteIntervention noteConsignee(IdentifiantUsager usager) {
        UUID appel = UUID.fromString(referentiels.options(contexte, NoteIntervention.REFERENTIEL_DU_TYPE, null, "fr")
                .stream().filter(valeur -> valeur.code().equals("APPEL_TELEPHONIQUE")).findFirst().orElseThrow().id());
        NoteIntervention note = NoteIntervention.consigner(usager, etablissement, new IdentifiantValeur(appel),
                "Appel de suivi : saturation stable.", Duration.ofMinutes(12), null, "inf.gagnon", t0, t0);
        interventions.consigner(note);
        return note;
    }

    private Map<String, Object> ligneDeNote(UUID identifiant) {
        return jdbc.queryForMap("select resume, auteur, note_rectifiee, motif_rectification from note_intervention "
                + "where identifiant = ?", identifiant);
    }

    @Test
    @DisplayName("rectification : refusée sans motif; motivée, l'original reste intact, le motif se relit et l'acte est journalisé")
    void rectificationMotivee() {
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        NoteIntervention originale = noteConsignee(usager);
        Map<String, Object> avant = ligneDeNote(originale.identifiant());

        assertThatThrownBy(() -> documenter.rectifier(contexte, originale.identifiant().toString(),
                new DocumenterUneIntervention.Rectification("Correction", null)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("motif est obligatoire");
        assertThat(actes("RECTIFIER_UNE_INTERVENTION", false)).isEqualTo(1);

        String rectification = documenter.rectifier(contexte, originale.identifiant().toString(),
                new DocumenterUneIntervention.Rectification("Correction : dyspnée signalée.", "Symptôme omis"));

        assertThat(actes("RECTIFIER_UNE_INTERVENTION", true)).isEqualTo(1);
        assertThat(ligneDeNote(originale.identifiant())).as("l'original n'est pas touché").isEqualTo(avant);
        assertThat(ligneDeNote(UUID.fromString(rectification)))
                .containsEntry("motif_rectification", "Symptôme omis")
                .containsEntry("note_rectifiee", originale.identifiant())
                .containsEntry("auteur", "inf.essai");
        List<DocumenterUneIntervention.VueNote> notes = documenter.notesDe(contexte, usager, Pagination.premiere())
                .elements();
        assertThat(notes).hasSize(2).filteredOn(vue -> vue.identifiant().equals(rectification)).singleElement()
                .satisfies(vue -> assertThat(vue.motifRectification()).isEqualTo("Symptôme omis"));
    }

    @Test
    @DisplayName("rectification antérieure : relue sans motif, rien n'est inventé; un motif sur une note originale est refusé")
    void rectificationAnterieure() {
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        NoteIntervention originale = noteConsignee(usager);
        UUID anterieure = UUID.randomUUID();
        jdbc.update("""
                insert into note_intervention (identifiant, usager_id, etablissement, type_valeur_id, resume,
                    duree_minutes, note_rectifiee, auteur, realisee_a, consignee_a)
                select ?, usager_id, etablissement, type_valeur_id, 'Correction d''avant 070', duree_minutes,
                       identifiant, 'inf.ancienne', realisee_a, consignee_a
                  from note_intervention where identifiant = ?""", anterieure, originale.identifiant());

        assertThat(documenter.notesDe(contexte, usager, Pagination.premiere()).elements())
                .filteredOn(vue -> vue.identifiant().equals(anterieure.toString())).singleElement()
                .satisfies(vue -> {
                    assertThat(vue.noteRectifiee()).isEqualTo(originale.identifiant().toString());
                    assertThat(vue.motifRectification()).isNull();
                });
        assertThatThrownBy(() -> jdbc.update("""
                insert into note_intervention (identifiant, usager_id, etablissement, type_valeur_id, resume,
                    duree_minutes, auteur, realisee_a, consignee_a, motif_rectification)
                select ?, usager_id, etablissement, type_valeur_id, resume, duree_minutes, auteur, realisee_a,
                       consignee_a, 'Motif égaré'
                  from note_intervention where identifiant = ?""", UUID.randomUUID(), originale.identifiant()))
                .hasMessageContaining("ck_note_intervention_motif_de_rectification");
    }
}
