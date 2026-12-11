package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.demarrage.DepotRapportsDeDemarrage;
import ca.vinaitsolution.telesoin.domain.demarrage.IssueDeLigne;
import ca.vinaitsolution.telesoin.domain.demarrage.IssueDuSuivi;
import ca.vinaitsolution.telesoin.domain.demarrage.RapportDeDemarrage;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Rapports des imports de démarrage exécutés (critère 19.13, ADR-0128, Liquibase 170). */
@Repository
public class DepotRapportsDeDemarrageJdbc implements DepotRapportsDeDemarrage {

    private static final String RAPPORTS = "select identifiant, etablissement, auteur, execute_le, nom_fichier, empreinte, "
            + "lues, nouveaux, existants, a_trancher, refusees, suivis_ouverts, suivis_deja from import_de_demarrage "
            + "where etablissement = :etablissement ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotRapportsDeDemarrageJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void enregistrer(RapportDeDemarrage rapport) {
        RapportDeDemarrage.Comptes comptes = rapport.comptes();
        jdbc.update("insert into import_de_demarrage (identifiant, etablissement, auteur, execute_le, nom_fichier, "
                + "empreinte, lues, nouveaux, existants, a_trancher, refusees, suivis_ouverts, suivis_deja) values "
                + "(:identifiant, :etablissement, :auteur, :le, :nom, :empreinte, :lues, :nouveaux, :existants, "
                + ":aTrancher, :refusees, :ouverts, :deja)", new MapSqlParameterSource("identifiant", rapport.identifiant())
                .addValue("etablissement", rapport.etablissement().code()).addValue("auteur", rapport.auteur())
                .addValue("le", LocalDateTime.ofInstant(rapport.le(), ZoneOffset.UTC))
                .addValue("nom", rapport.nomFichier()).addValue("empreinte", rapport.empreinte())
                .addValue("lues", comptes.lues()).addValue("nouveaux", comptes.nouveaux())
                .addValue("existants", comptes.existants()).addValue("aTrancher", comptes.aTrancher())
                .addValue("refusees", comptes.refusees()).addValue("ouverts", comptes.suivisOuverts())
                .addValue("deja", comptes.suivisDejaOuverts()));
        jdbc.batchUpdate("insert into ligne_d_import_de_demarrage (import_id, numero, etablissement, issue, suivi, "
                + "usager_id, raison, ecarts) values (:import, :numero, :etablissement, :issue, :suivi, :usager, :raison, "
                + ":ecarts)", rapport.lignes().stream().map(ligne -> new MapSqlParameterSource("import",
                        rapport.identifiant()).addValue("numero", ligne.numero())
                .addValue("etablissement", rapport.etablissement().code()).addValue("issue", ligne.issue().name())
                .addValue("suivi", ligne.suivi().name())
                .addValue("usager", ligne.usager() == null ? null : ligne.usager().valeur())
                .addValue("raison", ligne.raison())
                .addValue("ecarts", ligne.ecarts().isEmpty() ? null : String.join(",", ligne.ecarts())))
                .toArray(MapSqlParameterSource[]::new));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Resume> recents(ContexteAutorisation contexte, int limite) {
        return jdbc.query(RAPPORTS + "order by execute_le desc, identifiant " + dialecte.limiter(":limite"),
                new MapSqlParameterSource("etablissement", contexte.etablissement().code()).addValue("limite", limite),
                (ligne, rang) -> resume(ligne));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RapportDeDemarrage> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        MapSqlParameterSource parametres = new MapSqlParameterSource("etablissement",
                contexte.etablissement().code()).addValue("identifiant", identifiant);
        return jdbc.query(RAPPORTS + "and identifiant = :identifiant", parametres, (ligne, rang) -> resume(ligne))
                .stream().findFirst().map(resume -> new RapportDeDemarrage(resume.identifiant(),
                        contexte.etablissement(), resume.auteur(), resume.le(), resume.nomFichier(), resume.empreinte(),
                        false, lignes(parametres)));
    }

    private List<RapportDeDemarrage.Ligne> lignes(MapSqlParameterSource parametres) {
        return jdbc.query("select numero, issue, suivi, usager_id, raison, ecarts from ligne_d_import_de_demarrage "
                + "where etablissement = :etablissement and import_id = :identifiant order by numero", parametres,
                (ligne, rang) -> new RapportDeDemarrage.Ligne(ligne.getInt("numero"),
                        IssueDeLigne.valueOf(ligne.getString("issue")), IssueDuSuivi.valueOf(ligne.getString("suivi")),
                        Optional.ofNullable(dialecte.lireUuid(ligne, "usager_id")).map(IdentifiantUsager::new)
                                .orElse(null), ligne.getString("raison"),
                        Optional.ofNullable(ligne.getString("ecarts")).map(ecarts -> Arrays.asList(ecarts.split(",")))
                                .orElse(List.of())));
    }

    private Resume resume(ResultSet ligne) throws SQLException {
        return new Resume(dialecte.lireUuid(ligne, "identifiant"), ligne.getString("auteur"),
                instant(ligne, "execute_le"), ligne.getString("nom_fichier"), ligne.getString("empreinte"),
                new RapportDeDemarrage.Comptes(ligne.getInt("lues"), ligne.getInt("nouveaux"),
                        ligne.getInt("existants"), ligne.getInt("a_trancher"), ligne.getInt("refusees"),
                        ligne.getInt("suivis_ouverts"), ligne.getInt("suivis_deja")));
    }

    private static Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }
}
