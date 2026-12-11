package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.GardeDuCloisonnement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.SourceDeDonneesCloisonnee;
import ca.vinaitsolution.telesoin.infrastructure.securite.UtilisateurTelesoin;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Critère 13.9 (ADR-0090) : le cloisonnement des établissements tient dans la base elle-même, sous l'application.
 *
 * <p>Chaque démonstration exécute du SQL <strong>sans filtre sur l'établissement</strong> — la requête qu'un oubli
 * produirait — par la source de données de l'application, et constate que PostgreSQL la cloisonne quand même.
 */
@DisplayName("Cloisonnement en profondeur par la sécurité au niveau des lignes de PostgreSQL")
class CloisonnementEnProfondeurSurPostgresTest extends SurPostgresReel {

    private static final String POLITIQUE = "cloisonnement_par_etablissement";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private CloisonnementDeLaBase cloisonnement;
    @Autowired private DataSource source;
    @Autowired private PlatformTransactionManager transactions;
    @Value("${spring.datasource.url}") private String adresse;
    @Value("${spring.datasource.username}") private String proprietaire;
    @Value("${spring.datasource.password}") private String motDePasse;

    private IdentifiantEtablissement a;
    private IdentifiantEtablissement b;

    @BeforeEach
    void deuxEtablissementsAvecChacunUnUsager() {
        a = nouvelEtablissement();
        b = nouvelEtablissement();
        inscrireUnUsager(a);
        inscrireUnUsager(b);
    }

    private void inscrireUnUsager(IdentifiantEtablissement etablissement) {
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, "
                        + "creee_a, creee_par) values (?, ?, ?, 'Tremblay', 'Rose', ?, 'DOSSIER_CLINIQUE', ?, 'essai')",
                UUID.randomUUID(), etablissement.code(), "NAM" + UUID.randomUUID().toString().substring(0, 8),
                Date.valueOf(LocalDate.of(1948, 3, 4)), Timestamp.from(Instant.now()));
    }

    private List<String> etablissementsDesUsagers() {
        return jdbc.queryForList("select distinct etablissement from usager where etablissement in (?, ?)",
                String.class, a.code(), b.code());
    }

    private List<String> etablissementsVisiblesSansFiltre() {
        return jdbc.queryForList("select distinct etablissement from usager", String.class);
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
    @DisplayName("toute table qui porte une colonne etablissement a la sécurité au niveau des lignes et sa politique")
    void chaqueTableCloisonneeASaPolitique() {
        List<String> sansPolitique = jdbc.queryForList("""
                select classe.relname from pg_class classe
                join pg_namespace espace on espace.oid = classe.relnamespace
                join pg_attribute colonne on colonne.attrelid = classe.oid
                where espace.nspname = current_schema() and classe.relkind in ('r', 'p')
                  and colonne.attname = 'etablissement' and not colonne.attisdropped
                  and (not classe.relrowsecurity or not exists (
                      select 1 from pg_policy politique where politique.polrelid = classe.oid
                        and politique.polname = ?))
                order by 1""", String.class, POLITIQUE);
        Integer cloisonnees = jdbc.queryForObject("""
                select count(*) from pg_policy politique join pg_class classe on classe.oid = politique.polrelid
                join pg_namespace espace on espace.oid = classe.relnamespace
                where espace.nspname = current_schema() and politique.polname = ?""", Integer.class, POLITIQUE);

        assertThat(sansPolitique).as("tables à cloisonner par « select telesoin_cloisonner('…') »").isEmpty();
        assertThat(cloisonnees).isGreaterThan(190);
    }

    @Test
    @DisplayName("le rôle applicatif n'est ni super-utilisateur, ni BYPASSRLS, ni propriétaire d'une table")
    void leRoleApplicatifEstSoumisALaSecurite() {
        assertThat(jdbc.queryForObject("select rolsuper or rolbypassrls from pg_roles where rolname = ?",
                Boolean.class, "telesoin_application")).isFalse();
        assertThat(jdbc.queryForObject("select count(*) from pg_class where relowner = "
                + "(select oid from pg_roles where rolname = 'telesoin_application')", Integer.class)).isZero();
        String roleEffectif = cloisonnement.restreindreA(a, () ->
                jdbc.queryForObject("select current_user", String.class));
        assertThat(roleEffectif).isEqualTo("telesoin_application");
    }

    @Test
    @DisplayName("une requête sans filtre exécutée pour l'établissement A ne voit aucune ligne de B")
    void sansFiltreSousAOnNeVoitQueA() {
        assertThat(etablissementsDesUsagers()).as("le propriétaire, lui, voit les deux").hasSize(2);

        List<String> visibles = cloisonnement.restreindreA(a, this::etablissementsVisiblesSansFiltre);

        assertThat(visibles).containsExactly(a.code());
    }

    @Test
    @DisplayName("une insertion pour B sous le contexte de A est refusée par la base")
    void insertionPourBSousARefusee() {
        assertThatThrownBy(() -> cloisonnement.restreindreA(a, () -> {
            inscrireUnUsager(b);
            return null;
        })).isInstanceOf(DataAccessException.class).hasStackTraceContaining("row-level security");
    }

    @Test
    @DisplayName("sous A, une mise à jour ou une suppression sans filtre ne touche aucune ligne de B")
    void modificationsSansFiltreLimiteesAA() {
        Integer modifiees = cloisonnement.restreindreA(a, () ->
                jdbc.update("update usager set creee_par = creee_par where etablissement = ?", b.code()));
        Integer deplacees = cloisonnement.restreindreA(a, () -> {
            try {
                return jdbc.update("update usager set etablissement = ? where etablissement = ?", b.code(), a.code());
            } catch (DataAccessException refus) {
                return -1;
            }
        });

        assertThat(modifiees).isZero();
        assertThat(deplacees).as("déplacer une ligne de A vers B est refusé").isEqualTo(-1);
    }

    @Test
    @DisplayName("l'oubli du contexte ne rend rien, au lieu de tout rendre, et n'écrit rien")
    void oubliDuContexte() throws Exception {
        Integer visibles = surUnFilNeuf(() -> jdbc.queryForObject("select count(*) from usager", Integer.class));
        Throwable ecriture = surUnFilNeuf(() -> {
            try {
                inscrireUnUsager(a);
                return null;
            } catch (DataAccessException refus) {
                return refus;
            }
        });

        assertThat(visibles).isZero();
        assertThat(ecriture).isInstanceOf(DataAccessException.class).hasStackTraceContaining("row-level security");
    }

    @Test
    @DisplayName("une identité authentifiée porte son établissement; la super-administration contourne, nommément")
    void porteeDeLIdentite() throws Exception {
        List<String> intervenant = surUnFilNeuf(() -> sous(new UtilisateurTelesoin("inf.a", a,
                Set.of(Role.ROLE_TS_INTERVENANT))));
        List<String> exploitation = surUnFilNeuf(() -> sous(new UtilisateurTelesoin("exploitant",
                new IdentifiantEtablissement("EXPLOITATION"), Set.of(Role.ROLE_TS_SUPER_ADMIN))));

        assertThat(intervenant).containsExactly(a.code());
        assertThat(exploitation).containsExactlyInAnyOrder(a.code(), b.code());
    }

    private List<String> sous(UtilisateurTelesoin utilisateur) {
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                utilisateur, null, utilisateur.autorites()));
        try {
            return etablissementsDesUsagers();
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    @DisplayName("un contournement de l'inventaire voit tout; une valeur hors inventaire ne voit rien")
    void contournementsNommes() throws Exception {
        for (MotifDeContournement motif : MotifDeContournement.values()) {
            assertThat(surUnFilNeuf(() -> cloisonnement.contourner(motif, this::etablissementsDesUsagers)))
                    .as(motif.valeur()).containsExactlyInAnyOrder(a.code(), b.code());
        }
        List<String> ordonnanceur = surUnFilNeuf(() ->
                cloisonnement.contourner(MotifDeContournement.ORDONNANCEUR, () -> jdbc.queryForList(
                        "select distinct etablissement from usager where etablissement in (?, ?) "
                                + "and current_user = 'telesoin_application'", String.class, a.code(), b.code())));
        Integer horsInventaire = surUnFilNeuf(() -> cloisonnement.restreindreA(a, () ->
                new TransactionTemplate(transactions).execute(etat -> {
                    jdbc.queryForMap("select set_config('telesoin.etablissement', '', true), "
                            + "set_config('telesoin.contournement', 'tout-voir', true)");
                    return jdbc.queryForObject("select count(*) from usager", Integer.class);
                })));

        assertThat(ordonnanceur).containsExactlyInAnyOrder(a.code(), b.code());
        assertThat(horsInventaire).isZero();
    }

    @Test
    @DisplayName("une restriction posée pendant une transaction s'applique à sa connexion, puis se lève")
    void restrictionDansUneTransaction() {
        List<List<String>> vues = new TransactionTemplate(transactions).execute(etat -> List.of(
                cloisonnement.restreindreA(a, this::etablissementsVisiblesSansFiltre).stream().sorted().toList(),
                etablissementsDesUsagers().stream().sorted().toList()));

        assertThat(vues.get(0)).containsExactly(a.code());
        assertThat(vues.get(1)).containsExactlyInAnyOrder(a.code(), b.code());
    }

    @Test
    @DisplayName("sous un autre établissement, une restriction ne fait pas changer d'établissement")
    void uneRestrictionNeChangePasDEtablissement() {
        List<String> visibles = cloisonnement.restreindreA(a, () ->
                cloisonnement.restreindreA(b, this::etablissementsVisiblesSansFiltre));

        assertThat(visibles).containsExactly(a.code());
    }

    @Test
    @DisplayName("l'application refuse de démarrer si sa connexion échappe à la sécurité au niveau des lignes")
    void gardeAuDemarrage() throws Exception {
        DataSource proprietaireSansRole = new SourceDeDonneesCloisonnee(
                new DriverManagerDataSource(adresse, proprietaire, motDePasse), new CloisonnementDeLaBase(new ca.vinaitsolution.telesoin.infrastructure.cloisonnement.ContexteSessionPostgres("")));

        surUnFilNeuf(() -> {
            new GardeDuCloisonnement(source).run(null);
            return null;
        });
        assertThatThrownBy(() -> new GardeDuCloisonnement(proprietaireSansRole).run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("échappe");
    }
}
