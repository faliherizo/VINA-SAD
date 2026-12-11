package ca.vinaitsolution.telesoin.infrastructure.cloisonnement;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.securite.UtilisateurTelesoin;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlParameterValue;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Contrat du cloisonnement de la base (critère 13.9, ADR-0090, ADR-0223), exécuté sur chaque SGBD réel : la RLS de
 * PostgreSQL et la Security Policy de SQL Server rendent la même isolation, par le {@link ContexteSession} de leur
 * SGBD, derrière le même {@link CloisonnementDeLaBase}.
 *
 * <p>Chaque démonstration exécute du SQL <strong>sans filtre sur l'établissement</strong> — la requête qu'un oubli
 * produirait — par la source de données de l'application, et constate que le SGBD la cloisonne quand même. La table
 * {@code essai_cloisonnement.element} (identifiant, établissement, libellé) est créée par chaque implantation et
 * cloisonnée par la procédure même que les migrations du SGBD appliquent à leurs tables. Chaque essai tire ses propres
 * établissements : les essais partagent la table sans se voir.
 */
public interface ContratDuCloisonnementDeLaBase {

    String TABLE = "essai_cloisonnement.element";

    /** Cloisonnement branché sur le contexte de session du SGBD de cette implantation. */
    CloisonnementDeLaBase cloisonnement();

    /**
     * Source de données de l'application : connexion non propriétaire des politiques, enveloppée par
     * {@link SourceDeDonneesCloisonnee} et surveillée par {@link #cloisonnement()}; {@value #TABLE} y est cloisonnée.
     */
    DataSource sourceDeLApplication();

    /**
     * Instruction propre au SGBD qui, sur la connexion courante, efface l'établissement et pose comme contournement la
     * valeur liée — ce que ferait un code qui contournerait {@link MotifDeContournement}.
     */
    String contournementLibre();

    private JdbcTemplate jdbc() {
        return new JdbcTemplate(sourceDeLApplication());
    }

    private static IdentifiantEtablissement unEtablissement() {
        return new IdentifiantEtablissement("C-" + UUID.randomUUID().toString().substring(0, 8));
    }

    private void inserer(IdentifiantEtablissement etablissement, String libelle) {
        jdbc().update("insert into " + TABLE + " (id, etablissement, libelle) values (?, ?, ?)",
                UUID.randomUUID().toString(),
                new SqlParameterValue(Types.VARCHAR, etablissement == null ? null : etablissement.code()), libelle);
    }

    private IdentifiantEtablissement avecUneLigne() {
        IdentifiantEtablissement etablissement = unEtablissement();
        cloisonnement().restreindreA(etablissement, () -> {
            inserer(etablissement, "ligne de " + etablissement.code());
            return null;
        });
        return etablissement;
    }

    private String uneLigneCommune() {
        String libelle = "commune " + UUID.randomUUID();
        cloisonnement().contourner(MotifDeContournement.EXPLOITATION, () -> {
            inserer(null, libelle);
            return null;
        });
        return libelle;
    }

    private List<String> etablissementsVisiblesSansFiltre() {
        return jdbc().queryForList("select distinct etablissement from " + TABLE + " where etablissement is not null",
                String.class);
    }

    private List<String> etablissementsParmi(IdentifiantEtablissement a, IdentifiantEtablissement b) {
        return jdbc().queryForList("select distinct etablissement from " + TABLE + " where etablissement in (?, ?)",
                String.class, a.code(), b.code());
    }

    private Integer lignesDe(IdentifiantEtablissement etablissement) {
        return cloisonnement().contourner(MotifDeContournement.EXPLOITATION, () -> jdbc().queryForObject(
                "select count(*) from " + TABLE + " where etablissement = ?", Integer.class, etablissement.code()));
    }

    private static Throwable refus(Runnable ecriture) {
        try {
            ecriture.run();
            return null;
        } catch (DataAccessException refus) {
            return refus;
        }
    }

    /** Sur un fil neuf : ni portée posée, ni identité — l'état d'un traitement qui a oublié son contexte. */
    private static <T> T surUnFilNeuf(Callable<T> traitement) throws Exception {
        ExecutorService fil = Executors.newSingleThreadExecutor();
        try {
            return fil.submit(traitement).get();
        } finally {
            fil.shutdownNow();
        }
    }

    @Test
    @DisplayName("contrat : une lecture sans filtre pour A ne voit que A, et les lignes communes")
    default void sousAOnNeVoitQueA() {
        IdentifiantEtablissement a = avecUneLigne();
        IdentifiantEtablissement b = avecUneLigne();
        String commune = uneLigneCommune();

        List<String> visibles = cloisonnement().restreindreA(a, this::etablissementsVisiblesSansFiltre);
        Integer communesVues = cloisonnement().restreindreA(a, () -> jdbc().queryForObject(
                "select count(*) from " + TABLE + " where libelle = ?", Integer.class, commune));

        assertThat(visibles).containsExactly(a.code());
        assertThat(communesVues).isOne();
        assertThat(lignesDe(b)).as("la ligne de B existe bel et bien").isOne();
    }

    @Test
    @DisplayName("contrat : une insertion pour B sous A est refusée par la base")
    default void insertionPourBSousARefusee() {
        IdentifiantEtablissement a = avecUneLigne();
        IdentifiantEtablissement b = avecUneLigne();

        Throwable insertion = cloisonnement().restreindreA(a, () -> refus(() -> inserer(b, "intrusion")));

        assertThat(insertion).isInstanceOf(DataAccessException.class);
        assertThat(lignesDe(b)).isOne();
    }

    @Test
    @DisplayName("contrat : sous A, modifier ou supprimer sans filtre ne touche aucune ligne de B, ni ne l'y déplace")
    default void modificationsSansFiltreLimiteesAA() {
        IdentifiantEtablissement a = avecUneLigne();
        IdentifiantEtablissement b = avecUneLigne();

        Integer modifiees = cloisonnement().restreindreA(a, () -> jdbc().update(
                "update " + TABLE + " set libelle = 'altérée' where etablissement = ?", b.code()));
        Integer supprimees = cloisonnement().restreindreA(a, () -> jdbc().update(
                "delete from " + TABLE + " where etablissement = ?", b.code()));
        Throwable deplacement = cloisonnement().restreindreA(a, () -> refus(() -> jdbc().update(
                "update " + TABLE + " set etablissement = ? where etablissement = ?", b.code(), a.code())));

        assertThat(modifiees).isZero();
        assertThat(supprimees).isZero();
        assertThat(deplacement).as("déplacer une ligne de A vers B est refusé").isInstanceOf(DataAccessException.class);
        assertThat(lignesDe(a)).isOne();
        assertThat(lignesDe(b)).isOne();
    }

    @Test
    @DisplayName("contrat : une ligne commune se lit, mais seul un contournement l'écrit")
    default void ligneCommuneNonInscriptible() {
        IdentifiantEtablissement a = unEtablissement();
        String commune = uneLigneCommune();

        Throwable insertion = cloisonnement().restreindreA(a, () -> refus(() -> inserer(null, "commune de A")));
        Throwable modification = cloisonnement().restreindreA(a, () -> refus(() -> jdbc().update(
                "update " + TABLE + " set libelle = libelle where libelle = ?", commune)));

        assertThat(insertion).isInstanceOf(DataAccessException.class);
        assertThat(modification).isInstanceOf(DataAccessException.class);
    }

    @Test
    @DisplayName("contrat : l'oubli du contexte ne rend aucune ligne d'établissement, au lieu de tout rendre, et n'écrit rien")
    default void oubliDuContexte() throws Exception {
        IdentifiantEtablissement a = avecUneLigne();

        List<String> visibles = surUnFilNeuf(this::etablissementsVisiblesSansFiltre);
        Throwable ecriture = surUnFilNeuf(() -> refus(() -> inserer(a, "sans contexte")));

        assertThat(visibles).isEmpty();
        assertThat(ecriture).isInstanceOf(DataAccessException.class);
        assertThat(lignesDe(a)).isOne();
    }

    @Test
    @DisplayName("contrat : chaque contournement de l'inventaire voit tous les établissements")
    default void contournementsDeLInventaire() throws Exception {
        IdentifiantEtablissement a = avecUneLigne();
        IdentifiantEtablissement b = avecUneLigne();

        for (MotifDeContournement motif : MotifDeContournement.values()) {
            assertThat(surUnFilNeuf(() -> cloisonnement().contourner(motif, () -> etablissementsParmi(a, b))))
                    .as(motif.valeur()).containsExactlyInAnyOrder(a.code(), b.code());
        }
    }

    @Test
    @DisplayName("contrat : un contournement hors inventaire, posé à la main, ne voit rien")
    default void contournementHorsInventaire() {
        IdentifiantEtablissement a = avecUneLigne();
        IdentifiantEtablissement b = avecUneLigne();

        Integer visibles = cloisonnement().restreindreA(a, () -> jdbc().execute((ConnectionCallback<Integer>) c -> {
            try (var instruction = c.prepareStatement(contournementLibre())) {
                instruction.setString(1, "tout-voir");
                instruction.execute();
            }
            try (var lecture = c.prepareStatement("select count(*) from " + TABLE + " where etablissement in (?, ?)")) {
                lecture.setString(1, a.code());
                lecture.setString(2, b.code());
                try (var resultat = lecture.executeQuery()) {
                    resultat.next();
                    return resultat.getInt(1);
                }
            }
        }));

        assertThat(visibles).isZero();
    }

    @Test
    @DisplayName("contrat : une connexion rendue au pool ne transmet pas sa portée à l'emprunt suivant")
    default void connexionRendueAuPool() throws Exception {
        IdentifiantEtablissement a = avecUneLigne();

        List<String> pendant = surUnFilNeuf(() -> cloisonnement().restreindreA(a,
                this::etablissementsVisiblesSansFiltre));
        List<String> apres = surUnFilNeuf(this::etablissementsVisiblesSansFiltre);

        assertThat(pendant).containsExactly(a.code());
        assertThat(apres).isEmpty();
    }

    @Test
    @DisplayName("contrat : une restriction posée pendant une transaction s'applique à sa connexion, puis se lève")
    default void restrictionDansUneTransaction() {
        IdentifiantEtablissement a = avecUneLigne();
        IdentifiantEtablissement b = avecUneLigne();
        TransactionTemplate transaction = new TransactionTemplate(
                new DataSourceTransactionManager(sourceDeLApplication()));

        List<List<String>> vues = cloisonnement().contourner(MotifDeContournement.ORDONNANCEUR, () ->
                transaction.execute(etat -> List.of(
                        cloisonnement().restreindreA(a, () -> etablissementsParmi(a, b)),
                        etablissementsParmi(a, b))));

        assertThat(vues.get(0)).containsExactly(a.code());
        assertThat(vues.get(1)).containsExactlyInAnyOrder(a.code(), b.code());
    }

    @Test
    @DisplayName("contrat : une identité authentifiée porte son établissement; la super-administration contourne")
    default void porteeDeLIdentite() throws Exception {
        IdentifiantEtablissement a = avecUneLigne();
        IdentifiantEtablissement b = avecUneLigne();

        List<String> intervenant = surUnFilNeuf(() -> sous(new UtilisateurTelesoin("inf.a", a,
                Set.of(Role.ROLE_TS_INTERVENANT)), () -> etablissementsParmi(a, b)));
        List<String> exploitation = surUnFilNeuf(() -> sous(new UtilisateurTelesoin("exploitant",
                new IdentifiantEtablissement("EXPLOITATION"), Set.of(Role.ROLE_TS_SUPER_ADMIN)),
                () -> etablissementsParmi(a, b)));

        assertThat(intervenant).containsExactly(a.code());
        assertThat(exploitation).containsExactlyInAnyOrder(a.code(), b.code());
    }

    private static <T> T sous(UtilisateurTelesoin utilisateur, Supplier<T> traitement) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                utilisateur, null, utilisateur.autorites()));
        try {
            return traitement.get();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    @DisplayName("contrat : sous des emprunts concurrents, chaque établissement ne voit jamais que lui-même")
    default void empruntsConcurrents() throws Exception {
        List<IdentifiantEtablissement> etablissements = List.of(avecUneLigne(), avecUneLigne(), avecUneLigne(),
                avecUneLigne());
        ExecutorService fils = Executors.newFixedThreadPool(8);
        try {
            List<Future<List<String>>> vues = new ArrayList<>();
            for (int rang = 0; rang < 64; rang++) {
                IdentifiantEtablissement etablissement = etablissements.get(rang % etablissements.size());
                vues.add(fils.submit(() -> cloisonnement().restreindreA(etablissement,
                        this::etablissementsVisiblesSansFiltre)));
            }
            for (int rang = 0; rang < vues.size(); rang++) {
                assertThat(vues.get(rang).get()).containsExactly(etablissements.get(rang % etablissements.size()).code());
            }
        } finally {
            fils.shutdownNow();
        }
    }

    @Test
    @DisplayName("contrat : la portée ne fait jamais changer d'établissement")
    default void uneRestrictionNeChangePasDEtablissement() {
        IdentifiantEtablissement a = avecUneLigne();
        IdentifiantEtablissement b = avecUneLigne();

        List<String> visibles = cloisonnement().restreindreA(a, () ->
                cloisonnement().restreindreA(b, () -> etablissementsParmi(a, b)));

        assertThat(visibles).containsExactly(a.code());
    }
}
