package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tache.CycleDeVieDesTaches;
import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import ca.vinaitsolution.telesoin.domain.tache.NoteDeRealisation;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.tache.Tache;
import ca.vinaitsolution.telesoin.domain.tache.TransitionDeTache;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Devis 5.7 — sur la vraie base : la note de réalisation est inscrite sur la ligne d'historique de
 * l'achèvement, relue telle quelle, et partage son ajout seul (Liquibase 096 sur 067). La contrainte
 * de la base refuse une note partielle, une note hors d'une transition, une durée hors bornes et une
 * réalisation postérieure à son inscription.
 */
@DisplayName("Note de réalisation des tâches sur PostgreSQL (Devis 5.7)")
class RealisationDesTachesSurPostgresTest extends SurPostgresReel {

    private static final DefinitionDeCycleDeVie PAR_DEFAUT = DefinitionDeCycleDeVie.publier(
            CycleDeVieDesTaches.DECLARATION, CycleDeVieDesTaches.DECLARATION.parDefaut(),
            new DefinitionDeCycleDeVie.Publication(1, "plateforme", Instant.EPOCH, permission -> true));

    @Autowired private DepotTaches taches;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactions;

    private final Instant t0 = Instant.now().truncatedTo(ChronoUnit.MICROS);
    private IdentifiantEtablissement etablissement;
    private ContexteAutorisation contexte;

    @BeforeEach
    void preparer() {
        etablissement = nouvelEtablissement();
        contexte = new ContexteAutorisation("inf.essai", etablissement, Set.of(), EnumSet.of(Role.ROLE_TS_INTERVENANT));
    }

    private Tache achevee(NoteDeRealisation note) {
        Tache tache = Tache.ouvrir(new Tache.Ouverture(new IdentifiantUsager(UUID.randomUUID()), etablissement,
                "Rappeler pour la saturation", t0, "inf.tremblay", null, OrigineTache.MANUELLE, null,
                "inf.tremblay"), PAR_DEFAUT, t0.minusSeconds(3600));
        tache.transiter(PAR_DEFAUT, new Tache.Passage("TERMINER", null, "inf.lavoie", t0, note));
        taches.enregistrer(tache);
        return tache;
    }

    @Test
    @DisplayName("la note est relue telle qu'inscrite, sur la seule ligne de l'achèvement")
    void relue() {
        NoteDeRealisation note = new NoteDeRealisation("Pansement refait, plaie propre", 25, t0.minusSeconds(1800));
        Tache tache = achevee(note);

        List<TransitionDeTache> historique = taches.historique(contexte, tache.identifiant()).transitions();

        assertThat(historique).hasSize(2);
        assertThat(historique.getFirst().noteDeRealisation()).isEmpty();
        assertThat(historique.getLast().noteDeRealisation()).contains(note);
        assertThat(historique.getLast().auteur()).isEqualTo("inf.lavoie");
    }

    @Test
    @DisplayName("une durée non notée reste absente")
    void sansDuree() {
        Tache tache = achevee(new NoteDeRealisation("Usager joint", null, t0));

        assertThat(taches.historique(contexte, tache.identifiant()).transitions().getLast().noteDeRealisation()
                .orElseThrow().duree()).isEmpty();
    }

    /* La base est partagée par tous les essais : une instruction qui passerait serait annulée. */
    private void annule(String instruction, Object... parametres) {
        new TransactionTemplate(transactions).executeWithoutResult(etat -> {
            etat.setRollbackOnly();
            jdbc.update(instruction, parametres);
        });
    }

    @Test
    @DisplayName("la note partage l'ajout seul de l'historique : la base refuse de la modifier ou de l'effacer")
    void ajoutSeul() {
        Tache tache = achevee(new NoteDeRealisation("Usager joint", 10, t0));

        assertThatThrownBy(() -> annule("update tache_transition set realisation_constat = 'Réécrit' where tache_id = ?",
                tache.identifiant())).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> annule("update tache_transition set realisation_constat = null where tache_id = ?",
                tache.identifiant())).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> annule("delete from tache_transition where tache_id = ?", tache.identifiant()))
                .hasMessageContaining("immuable");
    }

    @Test
    @DisplayName("la base refuse une note partielle, hors d'une transition, hors bornes ou postérieure à son inscription")
    void contrainte() {
        Tache tache = achevee(new NoteDeRealisation("Usager joint", null, t0));
        String insertion = """
                insert into tache_transition (identifiant, tache_id, rang, etablissement, usager_id, de, vers,
                    transition, version_du_cycle, auteur, survenue_a, est_reassignation, intervenant_avant,
                    intervenant_apres, realisation_constat, realisation_duree_minutes, realisation_realisee_a)
                values (?, ?, 9, ?, ?, ?, ?, ?, 1, 'essai', ?, ?, ?, ?, ?, ?, ?)""";
        Timestamp inscription = Timestamp.from(t0);

        for (Object[] ligne : List.of(
                ligne(tache, "A_FAIRE", "FAITE", "TERMINER", false, "Fait", null, null, inscription),
                ligne(tache, null, "A_FAIRE", null, false, "Fait", null, inscription, inscription),
                ligne(tache, "A_FAIRE", "A_FAIRE", null, true, "Fait", null, inscription, inscription),
                ligne(tache, "A_FAIRE", "FAITE", "TERMINER", false, "Fait", 0, inscription, inscription),
                ligne(tache, "A_FAIRE", "FAITE", "TERMINER", false, "Fait", 1441, inscription, inscription),
                ligne(tache, "A_FAIRE", "FAITE", "TERMINER", false, "Fait", null,
                        Timestamp.from(t0.plusSeconds(60)), inscription))) {
            assertThatThrownBy(() -> annule(insertion, ligne)).hasMessageContaining("ck_tache_transition_realisation");
        }
    }

    private static Object[] ligne(Tache tache, String de, String vers, String transition, boolean reassignation,
                                  String constat, Integer duree, Timestamp realiseeA, Timestamp inscription) {
        return new Object[] {UUID.randomUUID(), tache.identifiant(), tache.etablissement().code(),
            tache.usager().valeur(), de, vers, transition, inscription, reassignation,
            reassignation ? "inf.a" : null, reassignation ? "inf.b" : null, constat, duree, realiseeA};
    }
}
