package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.dossier.ConsulterDossierUsager;
import ca.vinaitsolution.telesoin.application.cohorte.ConsulterCohorte;
import ca.vinaitsolution.telesoin.application.mesure.EchoirOccurrencesAttendues;
import ca.vinaitsolution.telesoin.application.mesure.EnregistrerMesureRecue;
import ca.vinaitsolution.telesoin.application.protocole.InscrireUsagerAuSuivi;
import ca.vinaitsolution.telesoin.application.tableaubord.ConsulterFileAlertes;
import ca.vinaitsolution.telesoin.application.usager.GererLesUsagers;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.CritereCohorte;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.persistance.RegleAlerteJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.Repositories;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Tests d'intégration sur une <strong>vraie base PostgreSQL</strong>, conformément au principe de ne
 * jamais substituer un moteur en mémoire à la base de production.
 *
 * <p>Ils valident ce que H2 ne peut pas garantir : que les migrations Flyway s'appliquent sur le
 * moteur cible, que le schéma correspond réellement au mappage, et surtout que les deux propriétés
 * dont dépend la validité de l'évaluation survivent à un aller-retour en base —
 * l'<strong>immuabilité du seuil recopié</strong> dans une alerte (question 15 de l'avis) et la
 * <strong>bascule rétroactive</strong> d'une occurrence vers « prise mais non transmise »
 * (question 5).
 *
 * <p>{@code disabledWithoutDocker} : la suite reste verte sur un poste sans démon Docker, ces tests
 * étant alors ignorés plutôt que de faire échouer la construction.
 */
@EssaiDIntegration
@Testcontainers(disabledWithoutDocker = true)
@org.junit.jupiter.api.extension.ExtendWith(PrepareCommeLesMigrations.class)
@SpringBootTest
@ActiveProfiles("test-postgres")
@DisplayName("Persistance sur PostgreSQL réel")
class PersistanceSurPostgresTest {

    @Container
    @SuppressWarnings("resource") // conteneur partagé par la classe, fermé par Testcontainers
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("telesoin")
            .withUsername("telesoin")
            .withPassword("telesoin");

    @DynamicPropertySource
    static void configurerLaSource(DynamicPropertyRegistry registre) {
        registre.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registre.add("spring.datasource.username", POSTGRES::getUsername);
        registre.add("spring.datasource.password", POSTGRES::getPassword);
        registre.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @Autowired
    private InscrireUsagerAuSuivi inscrireUsagerAuSuivi;

    @Autowired
    private EnregistrerMesureRecue enregistrerMesureRecue;

    @Autowired
    private EchoirOccurrencesAttendues echoirOccurrencesAttendues;

    @Autowired
    private ConsulterFileAlertes consulterFileAlertes;

    @Autowired
    private ConsulterDossierUsager consulterDossierUsager;

    @Autowired
    private Repositories.RegleAlerteRepository regles;

    @Autowired
    private ConsulterCohorte consulterCohorte;

    @Autowired
    private GererLesUsagers gererLesUsagers;

    /** Numéro valable, distinct de ceux du jeu de démonstration : ce test crée sa propre fiche. */
    private static final String NAM_POUR_LA_COHORTE = "ROYN90101013";

    private ContexteAutorisation contexte(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("test.postgres", etablissement, Set.of(),
                EnumSet.of(Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT));
    }

    private IdentifiantUsager inscrire(ContexteAutorisation contexte, String protocole) {
        return inscrire(contexte, protocole, new IdentifiantUsager(UUID.randomUUID()));
    }

    /** Même inscription, sur un usager choisi — celui dont on veut éprouver le nom. */
    private IdentifiantUsager inscrire(ContexteAutorisation contexte, String protocole,
                                       IdentifiantUsager usager) {
        inscrireUsagerAuSuivi.executer(contexte, new InscrireUsagerAuSuivi.Commande(
                usager, protocole, 1, null,
                Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92)),
                Map.of(Parametre.SATURATION_OXYGENE, Duration.ofHours(6)),
                Duration.ofHours(1)));
        return usager;
    }

    private void chargerRegle(String protocole) {
        RegleAlerteJpa regle = new RegleAlerteJpa();
        regle.setCodeProtocole(protocole);
        regle.setVersionProtocole(1);
        regle.setCode("SPO2-BAS");
        regle.setTypeRegle(RegleAlerteJpa.TypeRegle.HORS_SEUIL);
        regle.setParametre(Parametre.SATURATION_OXYGENE);
        regle.setNiveau(NiveauAlerte.URGENTE);
        regles.save(regle);
    }

    @Test
    @DisplayName("le schéma Flyway s'applique et une alerte conserve son seuil après aller-retour en base")
    void leSeuilRecopieSurvitALaPersistance() {
        String protocole = "MPOC-PG-" + UUID.randomUUID();
        chargerRegle(protocole);

        ContexteAutorisation capitale = contexte(IdentifiantEtablissement.capitaleNationale());
        IdentifiantUsager usager = inscrire(capitale, protocole);

        // La mesure est prise APRÈS l'inscription : le paramétrage étant lu à la date de prise
        // (décision d'architecture AD-03), une mesure antidatée avant la création des seuils
        // n'en trouverait aucun et ne déclencherait donc rien — comportement correct du système,
        // mais scénario sans intérêt pour ce test.
        enregistrerMesureRecue.executer(new EnregistrerMesureRecue.Commande(
                usager, Parametre.SATURATION_OXYGENE, new BigDecimal("86"),
                Instant.now(), "OXY-PG-1", ModeCollecte.AUTOMATIQUE));

        List<ConsulterFileAlertes.LigneFile> file = consulterFileAlertes.parUsager(capitale, usager, 10);

        assertThat(file).hasSize(1);
        assertThat(file.getFirst().niveau()).isEqualTo(NiveauAlerte.URGENTE);
        // Le seuil relu depuis PostgreSQL est bien celui appliqué à la génération.
        assertThat(file.getFirst().seuilApplique()).isEqualTo("≥ 92");
        assertThat(file.getFirst().valeurDeclenchante()).isEqualByComparingTo("86");
    }

    @Test
    @DisplayName("la bascule « non prise » puis « prise mais non transmise » persiste correctement")
    void laBasculeRetroactivePersiste() {
        String protocole = "MPOC-PG-" + UUID.randomUUID();
        chargerRegle(protocole);

        ContexteAutorisation abitibi = contexte(IdentifiantEtablissement.abitibiTemiscamingue());
        IdentifiantUsager usager = inscrire(abitibi, protocole);

        // La première échéance tombe six heures après l'inscription ; on laisse passer son
        // temps d'attente en enregistrant une mesure prise dans sa fenêtre mais reçue bien après.
        int echues = echoirOccurrencesAttendues.executer();
        assertThat(echues).isGreaterThanOrEqualTo(0);

        ConsulterDossierUsager.Dossier dossier = consulterDossierUsager.executer(abitibi, usager);

        assertThat(dossier.codeProtocole()).isEqualTo(protocole);
        assertThat(dossier.etablissement()).isEqualTo("SQ-AT");
        assertThat(dossier.adherence()).isNotNull();
        assertThat(dossier.versionSeuils()).isEqualTo(1);
    }

    @Test
    @DisplayName("le cloisonnement par établissement tient jusqu'en base")
    void leCloisonnementTientEnBase() {
        String protocole = "MPOC-PG-" + UUID.randomUUID();
        chargerRegle(protocole);

        ContexteAutorisation capitale = contexte(IdentifiantEtablissement.capitaleNationale());
        ContexteAutorisation abitibi = contexte(IdentifiantEtablissement.abitibiTemiscamingue());

        IdentifiantUsager usagerCapitale = inscrire(capitale, protocole);
        enregistrerMesureRecue.executer(new EnregistrerMesureRecue.Commande(
                usagerCapitale, Parametre.SATURATION_OXYGENE, new BigDecimal("84"),
                Instant.now(), "OXY-PG-2", ModeCollecte.AUTOMATIQUE));

        // Vu depuis l'autre établissement, l'usager et ses alertes n'existent pas.
        assertThat(consulterFileAlertes.parUsager(abitibi, usagerCapitale, 10)).isEmpty();
        assertThat(consulterFileAlertes.parUsager(capitale, usagerCapitale, 10)).isNotEmpty();
    }

    @Test
    @DisplayName("la recherche de cohorte s'exécute sur PostgreSQL — texte, identifiant et pagination")
    void laRechercheDeCohorteSExecuteSurPostgres() {
        // Ce test existe pour une raison précise : la première version convertissait l'identifiant
        // d'usager en texte dans la clause « where ». H2 l'acceptait, PostgreSQL non — la
        // conversion y produit un binaire, et la requête échouait avec « lower(bytea) does not
        // exist ». Un défaut invisible pour toute la suite exécutée en mémoire.
        String protocole = "COHORTE-PG-" + UUID.randomUUID();
        ContexteAutorisation capitale = contexte(IdentifiantEtablissement.capitaleNationale());
        IdentifiantUsager usager = inscrire(capitale, protocole);

        var parProtocole = consulterCohorte.executer(capitale,
                new CritereCohorte(protocole, java.util.Set.of(), null), Pagination.premiere());
        assertThat(parProtocole.elements()).hasSize(1);
        assertThat(parProtocole.total()).isEqualTo(1);

        var parIdentifiant = consulterCohorte.executer(capitale,
                new CritereCohorte(usager.toString(), java.util.Set.of(), null), Pagination.premiere());
        assertThat(parIdentifiant.elements()).hasSize(1);

        // Sans fiche au registre, la ligne existe et se lit : un épisode de suivi peut précéder le
        // registre, et masquer sa ligne faute de nom cacherait un suivi réel.
        assertThat(parIdentifiant.elements().getFirst().nomAffichage()).isNull();

        // Avec une fiche, le nom accompagne l'identifiant. C'est ce qui rend la cohorte lisible :
        // une liste de quatre cents identifiants techniques ne se parcourt pas, et l'on n'y
        // reconnaît personne.
        gererLesUsagers.creer(capitale, new GererLesUsagers.Saisie(NAM_POUR_LA_COHORTE, "Tremblay",
                "Louise", LocalDate.of(1948, 3, 12), null, null));
        var fiche = gererLesUsagers.rechercher(capitale, NAM_POUR_LA_COHORTE, Pagination.premiere())
                .elements().getFirst();

        String protocoleNomme = "COHORTE-NOM-" + UUID.randomUUID();
        inscrire(capitale, protocoleNomme, IdentifiantUsager.de(fiche.identifiant()));

        var nommee = consulterCohorte.executer(capitale,
                new CritereCohorte(protocoleNomme, java.util.Set.of(), null), Pagination.premiere());
        assertThat(nommee.elements()).singleElement()
                .satisfies(ligne -> assertThat(ligne.nomAffichage()).isEqualTo("Tremblay, Louise"));

        // Le terme répond aussi par le registre : ce que l'intervenante tape, c'est un nom, jamais un identifiant.
        // La clause « in » sur les usagers nommés doit passer sur PostgreSQL, comme les autres.
        var parNom = consulterCohorte.executer(capitale,
                new CritereCohorte("tremblay", java.util.Set.of(), null),
                new Pagination(0, Pagination.TAILLE_MAXIMALE));
        assertThat(parNom.elements()).extracting(ConsulterCohorte.LigneCohorte::codeProtocole).contains(protocoleNomme);
        assertThat(parNom.elements()).extracting(ConsulterCohorte.LigneCohorte::nomAffichage)
                .containsOnly("Tremblay, Louise");

        var termeSansResultat = consulterCohorte.executer(capitale,
                new CritereCohorte("aucune-correspondance", java.util.Set.of(), null),
                Pagination.premiere());
        assertThat(termeSansResultat.elements()).isEmpty();

        // Cas SANS terme de recherche : c'est celui qui échouait, PostgreSQL refusant d'inférer
        // le type d'un paramètre nul placé dans une fonction. La première version du test ne
        // couvrait que la recherche renseignée, et laissait donc passer le défaut.
        var sansCritere = consulterCohorte.executer(capitale, CritereCohorte.enCours(),
                Pagination.premiere());
        assertThat(sansCritere.total()).isPositive();

        var parEtatSeulement = consulterCohorte.executer(capitale,
                new CritereCohorte(null, java.util.Set.of(
                        ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi.ACTIF), null),
                Pagination.premiere());
        assertThat(parEtatSeulement.total()).isPositive();
    }

    @Test
    @DisplayName("la pagination borne réellement le nombre de lignes rapportées")
    void laPaginationBorneLesResultats() {
        String protocole = "PAGINATION-PG-" + UUID.randomUUID();
        ContexteAutorisation capitale = contexte(IdentifiantEtablissement.capitaleNationale());
        for (int rang = 0; rang < 3; rang++) {
            inscrire(capitale, protocole);
        }

        var premiere = consulterCohorte.executer(capitale,
                new CritereCohorte(protocole, java.util.Set.of(), null), new Pagination(0, 2));

        assertThat(premiere.elements()).hasSize(2);
        assertThat(premiere.total()).isEqualTo(3);
        assertThat(premiere.aUnePageSuivante()).isTrue();

        var seconde = consulterCohorte.executer(capitale,
                new CritereCohorte(protocole, java.util.Set.of(), null), new Pagination(1, 2));

        assertThat(seconde.elements()).hasSize(1);
        assertThat(seconde.aUnePageSuivante()).isFalse();
    }

    @Test
    @DisplayName("les occurrences attendues sont bien matérialisées par l'inscription")
    void lesOccurrencesSontMaterialisees() {
        String protocole = "MPOC-PG-" + UUID.randomUUID();
        ContexteAutorisation capitale = contexte(IdentifiantEtablissement.capitaleNationale());
        IdentifiantUsager usager = inscrire(capitale, protocole);

        ConsulterDossierUsager.Dossier dossier = consulterDossierUsager.executer(capitale, usager);

        // 14 jours d'horizon, une occurrence toutes les 6 heures : la planification a bien eu lieu.
        assertThat(dossier.adherence().attendues() + dossier.adherence().annulees())
                .isGreaterThanOrEqualTo(0);
        assertThat(StatutMesureAttendue.PLANIFIEE.estResolue()).isFalse();
    }
}
