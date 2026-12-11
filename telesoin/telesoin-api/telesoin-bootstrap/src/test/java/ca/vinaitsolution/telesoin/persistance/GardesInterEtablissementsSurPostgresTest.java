package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.donnees.PorteeDeLaDestruction;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.objetconnecte.DepotObjetsConnectes;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.donnees.CodesDesAutresEtablissements;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLExport;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLaDestruction;
import ca.vinaitsolution.telesoin.infrastructure.donnees.SchemaDeLaBase;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Critère 13.9 (ADR-0090, Liquibase 133) : les gardes qui doivent savoir ce que possèdent les autres établissements
 * le savent encore sous la sécurité au niveau des lignes — sans rien en voir d'autre que des codes.
 *
 * <p>B a publié le protocole X (version 1); A en a publié une autre version, et possède seul le protocole Y. Les règles
 * d'alerte ne portent pas d'établissement : elles suivent le code de leur protocole. Un code que B possède aussi n'est
 * pas à A seul : l'export de A n'en emporte pas les règles, la destruction de A ne les efface pas.
 */
@DisplayName("Gardes inter-établissements sous la sécurité au niveau des lignes (critère 13.9, ADR-0090)")
class GardesInterEtablissementsSurPostgresTest extends SurPostgresReel {

    private static final String RELATIONS = """
            select fille.relname as table_fille, colonne.attname as colonne,
                   parente.relname as table_parente, cle.attname as colonne_parente
            from pg_constraint contrainte
            join pg_class fille on fille.oid = contrainte.conrelid
            join pg_class parente on parente.oid = contrainte.confrelid
            join pg_namespace espace on espace.oid = fille.relnamespace
            join pg_attribute colonne on colonne.attrelid = contrainte.conrelid and colonne.attnum = contrainte.conkey[1]
            join pg_attribute cle on cle.attrelid = contrainte.confrelid and cle.attnum = contrainte.confkey[1]
            where contrainte.contype = 'f' and cardinality(contrainte.conkey) = 1 and espace.nspname = current_schema()
            """;

    @Autowired private JdbcTemplate jdbc;
    @Autowired private NamedParameterJdbcTemplate requetes;
    @Autowired private CloisonnementDeLaBase cloisonnement;
    @Autowired private SchemaDeLaBase schema;
    @Autowired private PlatformTransactionManager transactions;
    @Autowired private DepotComptes comptes;
    @Autowired private DepotObjetsConnectes objets;

    private IdentifiantEtablissement a;
    private IdentifiantEtablissement b;
    private String partage;
    private String propreAA;

    @BeforeEach
    void unCodePartageEtUnCodePropre() {
        a = nouvelEtablissement();
        b = nouvelEtablissement();
        String suffixe = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        partage = "RLS-X-" + suffixe;
        propreAA = "RLS-Y-" + suffixe;
        publier(b, partage, 1);
        publier(a, partage, 2);
        publier(a, propreAA, 1);
        regle(partage, 1);
        regle(partage, 2);
        regle(propreAA, 1);
        jdbc.update("insert into questionnaire_brouillon (code, etablissement, titre, modifie_par, modifie_a) "
                + "values (?, ?, 'Brouillon de B', 'essai', now())", "Q-" + partage, b.code());
    }

    private void publier(IdentifiantEtablissement etablissement, String code, int version) {
        jdbc.update("insert into protocole_version (id, code, numero_version, etablissement, libelle, publiee_a, "
                + "publiee_par) values (?, ?, ?, ?, 'Protocole d''essai', ?, 'essai')", UUID.randomUUID(), code, version,
                etablissement.code(), Timestamp.from(Instant.now()));
    }

    private void regle(String code, int version) {
        jdbc.update("insert into regle_alerte (id, code_protocole, version_protocole, code, type_regle, parametre, "
                + "niveau) values (?, ?, ?, 'SPO2-BAS', 'HORS_SEUIL', 'SATURATION_OXYGENE', 'URGENTE')",
                UUID.randomUUID(), code, version);
    }

    /* Les codes possédés ailleurs, lus comme l'export et la destruction les lisent (ADR-0230). */
    private Map<String, Object> parametresDeA() {
        return Map.of("etablissement", a.code(),
                "protocolesDAutresEtablissements", CodesDesAutresEtablissements.protocoles(requetes, cloisonnement, a),
                "questionnairesDAutresEtablissements",
                CodesDesAutresEtablissements.questionnaires(requetes, cloisonnement, a));
    }

    @Test
    @DisplayName("sous A, une sous-requête « etablissement <> A » ne voit rien : c'est le piège que la fonction évite")
    void lePiege() {
        List<String> parSousRequete = cloisonnement.restreindreA(a, () -> jdbc.queryForList(
                "select code from protocole_version where etablissement <> ? and code = ?", String.class, a.code(),
                partage));
        List<String> parLaFonction = cloisonnement.restreindreA(a, () -> jdbc.queryForList(
                "select telesoin_protocoles_d_autres_etablissements(?) as code", String.class, a.code()));
        List<String> questionnaires = cloisonnement.restreindreA(a, () -> jdbc.queryForList(
                "select telesoin_questionnaires_d_autres_etablissements(?) as code", String.class, a.code()));

        assertThat(parSousRequete).isEmpty();
        assertThat(parLaFonction).contains(partage).doesNotContain(propreAA);
        assertThat(questionnaires).contains("Q-" + partage);
        assertThat(cloisonnement.restreindreA(a, () -> CodesDesAutresEtablissements.protocoles(requetes, cloisonnement,
                a))).as("la lecture portable, sous le contournement de la vérification d'unicité")
                .contains(partage).doesNotContain(propreAA);
        assertThat(cloisonnement.restreindreA(a, () -> CodesDesAutresEtablissements.questionnaires(requetes,
                cloisonnement, a))).contains("Q-" + partage);
    }

    @Test
    @DisplayName("l'export de A n'emporte aucune règle d'un protocole que B possède aussi")
    void exportDeA() {
        PerimetreDeLExport.TableExportee regles = new PerimetreDeLExport().selectionner(schema.tables()).stream()
                .filter(table -> table.table().nom().equals("regle_alerte")).findFirst().orElseThrow();

        List<String> exportees = cloisonnement.restreindreA(a, () -> requetes.query(regles.requete(),
                parametresDeA(), (ligne, rang) -> ligne.getString("code_protocole")));

        assertThat(exportees).contains(propreAA).doesNotContain(partage);
    }

    @Test
    @DisplayName("la destruction de A laisse intactes les règles d'un protocole que B possède aussi")
    void destructionDeA() {
        List<PerimetreDeLaDestruction.Relation> relations = jdbc.query(RELATIONS, (ligne, rang) ->
                new PerimetreDeLaDestruction.Relation(ligne.getString("table_fille"), ligne.getString("colonne"),
                        ligne.getString("table_parente"), ligne.getString("colonne_parente")));
        String filtre = new PerimetreDeLaDestruction().planifier(PorteeDeLaDestruction.ETABLISSEMENT, schema.tables(),
                        relations).effacees().stream().filter(table -> table.nom().equals("regle_alerte"))
                .findFirst().orElseThrow().filtre();
        TransactionTemplate annulee = new TransactionTemplate(transactions);

        List<Long> apres = cloisonnement.restreindreA(a, () -> annulee.execute(etat -> {
            etat.setRollbackOnly();
            requetes.update("delete from regle_alerte where " + filtre, parametresDeA());
            return List.of(compter(partage), compter(propreAA));
        }));

        assertThat(apres.get(0)).as("règles du code partagé, dont celle de B").isEqualTo(2L);
        assertThat(apres.get(1)).as("règle du protocole propre à A").isZero();
    }

    private long compter(String code) {
        return jdbc.queryForObject("select count(*) from regle_alerte where code_protocole = ?", Long.class, code);
    }

    @Test
    @DisplayName("sous A, un identifiant de connexion ou un appareil pris dans B reste pris, sans rien en montrer")
    void unicitesSurToutLaPlateforme() {
        String identifiant = "rls." + UUID.randomUUID().toString().substring(0, 8);
        jdbc.update("insert into compte_utilisateur (identifiant, identifiant_metier, etablissement, nom_affichage, "
                + "empreinte_mot_de_passe, creee_a) values (?, ?, ?, 'Compte de B', 'x', now())", identifiant,
                identifiant, b.code());
        String serie = "RLS-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        jdbc.update("insert into appairage_appareil (identifiant, numero_de_serie, code_modele, usager_id, "
                + "etablissement, appaire_par, appaire_a) values (?, ?, 'ESSAI', ?, ?, 'essai', now())",
                UUID.randomUUID(), serie, UUID.randomUUID(), b.code());

        assertThat(cloisonnement.restreindreA(a, () -> comptes.parIdentifiantDeConnexion(identifiant))).isEmpty();
        assertThat(cloisonnement.restreindreA(a, () -> comptes.identifiantDeConnexionPris(identifiant))).isTrue();
        assertThat(cloisonnement.restreindreA(a, () -> comptes.identifiantDeConnexionPris(identifiant + ".libre")))
                .isFalse();
        assertThat(cloisonnement.restreindreA(a, () -> objets.appairageActif(serie))).isEmpty();
        assertThat(cloisonnement.restreindreA(a, () -> objets.appareilApparie(serie))).isTrue();
        assertThat(cloisonnement.restreindreA(a, () -> objets.appareilApparie(serie + "-LIBRE"))).isFalse();
    }
}
