package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDEvaluationRsipa;
import ca.vinaitsolution.telesoin.domain.usager.DepotEvaluationsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EvaluationRsipa;
import ca.vinaitsolution.telesoin.domain.usager.ProfilIsoSmaf;
import ca.vinaitsolution.telesoin.domain.usager.ScoreSmaf;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Upsert;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des évaluations du RSIPA versées au dossier (addenda 1, Q13; Liquibase 220; ADR-0177). Une
 * évaluation s'insère et ne se réécrit jamais; l'index unique de son empreinte dans l'établissement rend un second
 * versement sans effet, même concurrent ({@code on conflict do nothing}).
 */
@Repository
public class DepotEvaluationsRsipaJdbc implements DepotEvaluationsRsipa {

    /** Les empreintes cherchées par paquets : un fichier en porte jusqu'à cinq mille. */
    private static final int PAQUET = 1_000;

    private static final Upsert VERSER = Upsert.dans("evaluation_rsipa").colonne("identifiant", ":identifiant")
            .colonne("etablissement", ":etablissement").colonne("usager_id", ":usager").colonne("evaluee_le", ":evalueeLe")
            .colonne("profil_iso_smaf", ":profil").colonne("score_smaf", ":score").colonne("type_evaluation", ":type")
            .colonne("numero_evaluation", ":numero").colonne("sommaire_oemc", ":sommaire")
            .colonne("empreinte", ":empreinte").colonne("nom_du_fichier", ":fichier")
            .colonne("empreinte_du_fichier", ":empreinteDuFichier").colonne("ligne", ":ligne")
            .colonne("version_du_format", ":version").colonne("importee_par", ":par").colonne("importee_le", ":le")
            .surLaCle("etablissement", "empreinte").neRienFaire();

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotEvaluationsRsipaJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
    }

    @Override
    @Transactional
    public Set<String> verser(List<EvaluationRsipa> evaluations) {
        Set<String> versees = new LinkedHashSet<>();
        for (EvaluationRsipa evaluation : evaluations) {
            if (jdbc.update(dialecte.upsert(VERSER), parametres(evaluation)) == 1) {
                versees.add(evaluation.provenance().empreinte());
            }
        }
        return versees;
    }

    private static MapSqlParameterSource parametres(EvaluationRsipa evaluation) {
        ContenuDEvaluationRsipa contenu = evaluation.contenu();
        EvaluationRsipa.Provenance provenance = evaluation.provenance();
        EvaluationRsipa.Origine origine = provenance.origine();
        return new MapSqlParameterSource("identifiant", evaluation.identifiant())
                .addValue("etablissement", evaluation.etablissement().code())
                .addValue("usager", evaluation.usager().valeur())
                .addValue("evalueeLe", contenu.evalueeLe())
                .addValue("profil", contenu.profil().rang())
                .addValue("score", contenu.score().map(ScoreSmaf::valeur).orElse(null), Types.NUMERIC)
                .addValue("type", contenu.precisions().type().orElse(null), Types.VARCHAR)
                .addValue("numero", contenu.precisions().numero().orElse(null), Types.VARCHAR)
                .addValue("sommaire", contenu.precisions().sommaire().orElse(null), Types.VARCHAR)
                .addValue("empreinte", provenance.empreinte())
                .addValue("fichier", origine.nomDuFichier())
                .addValue("empreinteDuFichier", origine.empreinteDuFichier())
                .addValue("ligne", origine.ligne())
                .addValue("version", origine.versionDuFormat())
                .addValue("par", provenance.importePar())
                .addValue("le", LocalDateTime.ofInstant(provenance.importeLe(), ZoneOffset.UTC));
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvaluationRsipa> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return jdbc.query("select identifiant, usager_id, evaluee_le, profil_iso_smaf, score_smaf, type_evaluation, "
                + "numero_evaluation, sommaire_oemc, empreinte, nom_du_fichier, empreinte_du_fichier, ligne, "
                + "version_du_format, importee_par, importee_le from evaluation_rsipa "
                + "where etablissement = :etablissement and usager_id = :usager "
                + "order by evaluee_le desc, importee_le desc, identifiant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("usager", usager.valeur()), lecture(contexte.etablissement()));
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> dejaVersees(ContexteAutorisation contexte, Collection<String> empreintes) {
        List<String> cherchees = new ArrayList<>(new HashSet<>(empreintes));
        Set<String> trouvees = new HashSet<>();
        for (int debut = 0; debut < cherchees.size(); debut += PAQUET) {
            trouvees.addAll(jdbc.queryForList("select empreinte from evaluation_rsipa "
                    + "where etablissement = :etablissement and empreinte in (:empreintes)",
                    new MapSqlParameterSource("etablissement", contexte.etablissement().code()).addValue("empreintes",
                            cherchees.subList(debut, Math.min(debut + PAQUET, cherchees.size()))), String.class));
        }
        return trouvees;
    }

    private RowMapper<EvaluationRsipa> lecture(IdentifiantEtablissement etablissement) {
        return (ligne, rang) -> new EvaluationRsipa(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")), etablissement, contenu(ligne),
                new EvaluationRsipa.Provenance(new EvaluationRsipa.Origine(ligne.getString("nom_du_fichier"),
                        ligne.getString("empreinte_du_fichier"), ligne.getInt("ligne"),
                        ligne.getInt("version_du_format")), ligne.getString("empreinte"),
                        ligne.getString("importee_par"),
                        ligne.getObject("importee_le", LocalDateTime.class).toInstant(ZoneOffset.UTC)));
    }

    private static ContenuDEvaluationRsipa contenu(ResultSet ligne) throws SQLException {
        BigDecimal score = ligne.getBigDecimal("score_smaf");
        return new ContenuDEvaluationRsipa(ligne.getObject("evaluee_le", LocalDate.class),
                new ProfilIsoSmaf(ligne.getInt("profil_iso_smaf")), Optional.ofNullable(score).map(ScoreSmaf::new),
                new ContenuDEvaluationRsipa.Precisions(Optional.ofNullable(ligne.getString("type_evaluation")),
                        Optional.ofNullable(ligne.getString("numero_evaluation")),
                        Optional.ofNullable(ligne.getString("sommaire_oemc"))));
    }
}
