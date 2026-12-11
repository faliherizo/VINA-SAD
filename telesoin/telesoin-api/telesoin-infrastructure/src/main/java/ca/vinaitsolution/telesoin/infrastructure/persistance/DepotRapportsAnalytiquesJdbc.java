package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeRapport;
import ca.vinaitsolution.telesoin.domain.analytique.DepotRapportsAnalytiques;
import ca.vinaitsolution.telesoin.domain.analytique.RapportAnalytique;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des rapports composés dans le constructeur (critère 11.3, ADR-0098; Liquibase 139). Colonnes et
 * filtres sont rangés en JSON : ils n'ont pas d'histoire propre, seul le rapport en a une.
 */
@Repository
public class DepotRapportsAnalytiquesJdbc implements DepotRapportsAnalytiques {

    private static final String COLONNES = "select identifiant, etablissement, proprietaire, nom, vue, colonnes, "
            + "filtres, compter, partage, cree_a, modifie_a from rapport_analytique ";
    private static final TypeReference<List<String>> NOMS = new TypeReference<>() {
    };
    private static final TypeReference<List<FiltreEnregistre>> FILTRES = new TypeReference<>() {
    };

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;
    private final ObjectMapper json = new ObjectMapper();

    public DepotRapportsAnalytiquesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    /** Un filtre tel qu'il est rangé. */
    record FiltreEnregistre(String colonne, String operateur, String valeur) {
    }

    @Override
    @Transactional
    public void enregistrer(RapportAnalytique rapport) {
        DefinitionDeRapport definition = rapport.definition();
        MapSqlParameterSource valeurs = new MapSqlParameterSource("identifiant", rapport.identifiant())
                .addValue("etablissement", rapport.etablissement().code())
                .addValue("proprietaire", rapport.proprietaire()).addValue("nom", rapport.nom())
                .addValue("vue", definition.vue()).addValue("colonnes", ecrire(definition.colonnes()))
                .addValue("filtres", ecrire(definition.filtres().stream().map(filtre -> new FiltreEnregistre(
                        filtre.colonne(), filtre.operateur().name(), filtre.valeur())).toList()))
                .addValue("compter", definition.compter()).addValue("partage", rapport.partage().name())
                .addValue("creeA", InstantsEnBase.versBase(rapport.creeA()))
                .addValue("modifieA", InstantsEnBase.versBase(rapport.modifieA()));
        int modifies = jdbc.update("update rapport_analytique set nom = :nom, vue = :vue, colonnes = :colonnes, "
                + "filtres = :filtres, compter = :compter, partage = :partage, modifie_a = :modifieA "
                + "where identifiant = :identifiant and etablissement = :etablissement", valeurs);
        if (modifies == 0) {
            jdbc.update("insert into rapport_analytique (identifiant, etablissement, proprietaire, nom, vue, colonnes, "
                    + "filtres, compter, partage, cree_a, modifie_a) values (:identifiant, :etablissement, :proprietaire, "
                    + ":nom, :vue, :colonnes, :filtres, :compter, :partage, :creeA, :modifieA)", valeurs);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RapportAnalytique> rapport(IdentifiantEtablissement etablissement, UUID identifiant) {
        return jdbc.query(COLONNES + "where etablissement = :etablissement and identifiant = :identifiant",
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("identifiant", identifiant),
                (ligne, rang) -> rapport(ligne)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RapportAnalytique> visibles(IdentifiantEtablissement etablissement, String utilisateur) {
        return jdbc.query(COLONNES + "where etablissement = :etablissement and (proprietaire = :utilisateur "
                        + "or partage = 'ETABLISSEMENT') "
                        + "order by case when proprietaire = :utilisateur then 0 else 1 end, lower(nom), identifiant",
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("utilisateur", utilisateur),
                (ligne, rang) -> rapport(ligne));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean nomPris(IdentifiantEtablissement etablissement, String proprietaire, String nom, UUID sauf) {
        Long nombre = jdbc.queryForObject("select count(*) from rapport_analytique where etablissement = :etablissement "
                        + "and proprietaire = :proprietaire and nom = :nom and identifiant <> :sauf",
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("proprietaire", proprietaire)
                        .addValue("nom", nom).addValue("sauf", sauf == null ? new UUID(0, 0) : sauf), Long.class);
        return nombre != null && nombre > 0;
    }

    @Override
    @Transactional
    public void supprimer(IdentifiantEtablissement etablissement, UUID identifiant) {
        jdbc.update("delete from rapport_analytique where identifiant = :identifiant and etablissement = :etablissement",
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("identifiant", identifiant));
    }

    private RapportAnalytique rapport(ResultSet ligne) throws SQLException {
        List<DefinitionDeRapport.Filtre> filtres = lire(ligne.getString("filtres"), FILTRES).stream()
                .map(filtre -> new DefinitionDeRapport.Filtre(filtre.colonne(),
                        OperateurDeFiltre.valueOf(filtre.operateur()), filtre.valeur())).toList();
        return new RapportAnalytique(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")), ligne.getString("proprietaire"),
                ligne.getString("nom"), new DefinitionDeRapport(ligne.getString("vue"),
                        lire(ligne.getString("colonnes"), NOMS), filtres, ligne.getBoolean("compter")),
                PorteeDuPartage.valueOf(ligne.getString("partage")), InstantsEnBase.lire(ligne, "cree_a"),
                InstantsEnBase.lire(ligne, "modifie_a"));
    }

    private String ecrire(Object valeur) {
        return json.valueToTree(valeur).toString();
    }

    private <T> T lire(String texte, TypeReference<T> type) {
        try {
            return json.readValue(texte, type);
        } catch (JsonProcessingException illisible) {
            throw new IllegalStateException("Définition de rapport illisible en base.", illisible);
        }
    }
}
