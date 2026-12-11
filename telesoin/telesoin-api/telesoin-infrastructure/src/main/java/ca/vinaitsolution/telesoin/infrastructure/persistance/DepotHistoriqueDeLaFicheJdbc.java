package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.ChangementDeChamp;
import ca.vinaitsolution.telesoin.domain.usager.DepotHistoriqueDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.ModificationDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.VersionDeLaFiche;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC de l'historique de la fiche usager (critère 3.4, Liquibase 073). On n'y fait
 * qu'insérer : la base refuse toute réécriture (déclencheurs en ajout seul). Le rang suivant se lit
 * dans la même transaction, et l'unicité (usager, numéro) refuse deux modifications concurrentes qui
 * prétendraient au même rang.
 */
@Repository
public class DepotHistoriqueDeLaFicheJdbc implements DepotHistoriqueDeLaFiche {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotHistoriqueDeLaFicheJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void ajouter(ModificationDeLaFiche modification) {
        UUID version = UUID.randomUUID();
        MapSqlParameterSource parametres = new MapSqlParameterSource("version", version)
                .addValue("usager", modification.usager().valeur())
                .addValue("etablissement", modification.etablissement().code())
                .addValue("auteur", modification.auteur())
                .addValue("survenueA", LocalDateTime.ofInstant(modification.survenueA(), ZoneOffset.UTC));
        jdbc.update("insert into fiche_usager_version (identifiant, usager_id, etablissement, numero, auteur, "
                + "survenue_a) values (:version, :usager, :etablissement, (select coalesce(max(numero), 0) + 1 "
                + "from fiche_usager_version where usager_id = :usager), :auteur, :survenueA)", parametres);
        for (ChangementDeChamp changement : modification.changements()) {
            jdbc.update("insert into fiche_usager_changement (version_id, usager_id, etablissement, champ, avant, "
                    + "apres) values (:version, :usager, :etablissement, :champ, :avant, :apres)",
                    new MapSqlParameterSource(parametres.getValues()).addValue("champ", changement.champ())
                            .addValue("avant", changement.avant(), java.sql.Types.VARCHAR)
                            .addValue("apres", changement.apres(), java.sql.Types.VARCHAR));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<VersionDeLaFiche> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        MapSqlParameterSource parametres = new MapSqlParameterSource("usager", usager.valeur())
                .addValue("etablissement", contexte.etablissement().code());
        Map<UUID, List<ChangementDeChamp>> changements = new HashMap<>();
        jdbc.query("select version_id, champ, avant, apres from fiche_usager_changement "
                + "where usager_id = :usager and etablissement = :etablissement", parametres, ligne -> {
                    changements.computeIfAbsent(dialecte.lireUuid(ligne, "version_id"), cle -> new ArrayList<>())
                            .add(new ChangementDeChamp(ligne.getString("champ"), ligne.getString("avant"),
                                    ligne.getString("apres")));
                });
        return jdbc.query("select identifiant, numero, auteur, survenue_a from fiche_usager_version "
                + "where usager_id = :usager and etablissement = :etablissement order by numero desc", parametres,
                (ligne, rang) -> new VersionDeLaFiche(ligne.getInt("numero"), new ModificationDeLaFiche(usager,
                        contexte.etablissement(), ligne.getString("auteur"),
                        ligne.getObject("survenue_a", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                        ordonnes(changements.get(dialecte.lireUuid(ligne, "identifiant"))))));
    }

    /* Dans l'ordre où la fiche présente ses champs, non dans celui de la base. */
    private static List<ChangementDeChamp> ordonnes(List<ChangementDeChamp> changements) {
        List<String> ordre = List.copyOf(ChangementDeChamp.LIBELLES.keySet());
        return changements.stream().sorted(java.util.Comparator.comparingInt(changement -> ordre.indexOf(
                changement.champ()))).toList();
    }
}
