package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.analytique.AgregatDeMesure;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeRapport;
import ca.vinaitsolution.telesoin.domain.analytique.DepotTableauxDeBord;
import ca.vinaitsolution.telesoin.domain.analytique.GranulariteDeRegroupement;
import ca.vinaitsolution.telesoin.domain.analytique.MesureDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.RegroupementDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.TableauDeBord;
import ca.vinaitsolution.telesoin.domain.analytique.TuileDeTableau;
import ca.vinaitsolution.telesoin.domain.analytique.TypeDeGraphique;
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
 * Adaptateur JDBC des tableaux de bord (critère 11.3, ADR-0139; Liquibase 188). Les tuiles sont rangées en JSON :
 * elles n'ont pas d'histoire propre, seul le tableau en a une; relues, elles repassent par les constructeurs du
 * domaine, qui en vérifient la forme.
 */
@Repository
public class DepotTableauxDeBordJdbc implements DepotTableauxDeBord {

    private static final String COLONNES = "select identifiant, etablissement, proprietaire, nom, tuiles, partage, "
            + "cree_a, modifie_a from tableau_de_bord ";
    private static final TypeReference<List<TuileEnregistree>> TUILES = new TypeReference<>() {
    };

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;
    private final ObjectMapper json = new ObjectMapper();

    public DepotTableauxDeBordJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    /** Un filtre tel qu'il est rangé. */
    record FiltreEnregistre(String colonne, String operateur, String valeur) {
    }

    /** Une tuile telle qu'elle est rangée; le regroupement est absent pour un indicateur. */
    record TuileEnregistree(String titre, String vue, String type, String agregat, String colonneMesuree,
                            String colonneRegroupee, String granularite, List<FiltreEnregistre> filtres) {

        static TuileEnregistree de(TuileDeTableau tuile) {
            DefinitionDeGraphique graphique = tuile.graphique();
            Optional<RegroupementDeGraphique> regroupement = graphique.regroupementChoisi();
            return new TuileEnregistree(tuile.titre(), graphique.vue(), graphique.type().name(),
                    graphique.mesure().agregat().name(), graphique.mesure().colonne(),
                    regroupement.map(RegroupementDeGraphique::colonne).orElse(null),
                    regroupement.map(choisi -> choisi.granularite().name()).orElse(null),
                    graphique.filtres().stream().map(filtre -> new FiltreEnregistre(filtre.colonne(),
                            filtre.operateur().name(), filtre.valeur())).toList());
        }

        TuileDeTableau versLeDomaine() {
            RegroupementDeGraphique regroupement = colonneRegroupee == null ? null
                    : new RegroupementDeGraphique(colonneRegroupee, GranulariteDeRegroupement.valueOf(granularite));
            List<DefinitionDeRapport.Filtre> lus = filtres == null ? List.of() : filtres.stream()
                    .map(filtre -> new DefinitionDeRapport.Filtre(filtre.colonne(),
                            OperateurDeFiltre.valueOf(filtre.operateur()), filtre.valeur())).toList();
            return new TuileDeTableau(titre, new DefinitionDeGraphique(vue, TypeDeGraphique.valueOf(type),
                    new MesureDeGraphique(AgregatDeMesure.valueOf(agregat), colonneMesuree), regroupement, lus));
        }
    }

    @Override
    @Transactional
    public void enregistrer(TableauDeBord tableau) {
        MapSqlParameterSource valeurs = new MapSqlParameterSource("identifiant", tableau.identifiant())
                .addValue("etablissement", tableau.etablissement().code())
                .addValue("proprietaire", tableau.proprietaire()).addValue("nom", tableau.nom())
                .addValue("tuiles", ecrire(tableau.tuiles().stream().map(TuileEnregistree::de).toList()))
                .addValue("partage", tableau.partage().name())
                .addValue("creeA", InstantsEnBase.versBase(tableau.creeA()))
                .addValue("modifieA", InstantsEnBase.versBase(tableau.modifieA()));
        int modifies = jdbc.update("update tableau_de_bord set nom = :nom, tuiles = :tuiles, partage = :partage, "
                + "modifie_a = :modifieA where identifiant = :identifiant and etablissement = :etablissement", valeurs);
        if (modifies == 0) {
            jdbc.update("insert into tableau_de_bord (identifiant, etablissement, proprietaire, nom, tuiles, partage, "
                    + "cree_a, modifie_a) values (:identifiant, :etablissement, :proprietaire, :nom, :tuiles, "
                    + ":partage, :creeA, :modifieA)", valeurs);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TableauDeBord> tableau(IdentifiantEtablissement etablissement, UUID identifiant) {
        return jdbc.query(COLONNES + "where etablissement = :etablissement and identifiant = :identifiant",
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("identifiant", identifiant),
                (ligne, rang) -> tableau(ligne)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TableauDeBord> visibles(IdentifiantEtablissement etablissement, String utilisateur) {
        return jdbc.query(COLONNES + "where etablissement = :etablissement and (proprietaire = :utilisateur "
                        + "or partage = 'ETABLISSEMENT') "
                        + "order by case when proprietaire = :utilisateur then 0 else 1 end, lower(nom), identifiant",
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("utilisateur", utilisateur),
                (ligne, rang) -> tableau(ligne));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean nomPris(IdentifiantEtablissement etablissement, String proprietaire, String nom, UUID sauf) {
        Long nombre = jdbc.queryForObject("select count(*) from tableau_de_bord where etablissement = :etablissement "
                        + "and proprietaire = :proprietaire and nom = :nom and identifiant <> :sauf",
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("proprietaire", proprietaire)
                        .addValue("nom", nom).addValue("sauf", sauf == null ? new UUID(0, 0) : sauf), Long.class);
        return nombre != null && nombre > 0;
    }

    @Override
    @Transactional
    public void supprimer(IdentifiantEtablissement etablissement, UUID identifiant) {
        jdbc.update("delete from tableau_de_bord where identifiant = :identifiant and etablissement = :etablissement",
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("identifiant", identifiant));
    }

    private TableauDeBord tableau(ResultSet ligne) throws SQLException {
        return new TableauDeBord(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")), ligne.getString("proprietaire"),
                ligne.getString("nom"), lire(ligne.getString("tuiles")).stream().map(TuileEnregistree::versLeDomaine)
                        .toList(), PorteeDuPartage.valueOf(ligne.getString("partage")),
                InstantsEnBase.lire(ligne, "cree_a"), InstantsEnBase.lire(ligne, "modifie_a"));
    }

    private String ecrire(Object valeur) {
        return json.valueToTree(valeur).toString();
    }

    private List<TuileEnregistree> lire(String texte) {
        try {
            return json.readValue(texte, TUILES);
        } catch (JsonProcessingException illisible) {
            throw new IllegalStateException("Tuiles de tableau de bord illisibles en base.", illisible);
        }
    }
}
