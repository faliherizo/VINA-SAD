package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ChoixDeMoteurIa;
import ca.vinaitsolution.telesoin.domain.plateforme.ChoixDesMoteursIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotChoixDesMoteursIa;
import ca.vinaitsolution.telesoin.domain.plateforme.TraceDeSaisie;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC de l'historique des moteurs d'IA retenus (Liquibase 074, ADR-0027) : ajout seul, aucune
 * mise à jour. Les instants sont écrits et lus en UTC, comme pour les autres historiques.
 */
@Repository
public class DepotChoixDesMoteursIaJdbc implements DepotChoixDesMoteursIa {

    private final NamedParameterJdbcTemplate jdbc;

    public DepotChoixDesMoteursIaJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public ChoixDesMoteursIa de(IdentifiantEtablissement etablissement) {
        return new ChoixDesMoteursIa(etablissement, jdbc.query(
                "select systeme, moteur, effectif_du, motif, saisi_par, saisi_a from choix_moteur_ia "
                        + "where etablissement = :etablissement",
                new MapSqlParameterSource("etablissement", etablissement.code()),
                (ligne, rang) -> new ChoixDeMoteurIa(ligne.getString("systeme"), ligne.getString("moteur"),
                        ligne.getObject("effectif_du", LocalDate.class), ligne.getString("motif"),
                        new TraceDeSaisie(ligne.getString("saisi_par"),
                                ligne.getObject("saisi_a", LocalDateTime.class).toInstant(ZoneOffset.UTC)))));
    }

    @Override
    @Transactional
    public void ajouter(IdentifiantEtablissement etablissement, ChoixDeMoteurIa choix) {
        jdbc.update("insert into choix_moteur_ia (etablissement, systeme, saisi_a, moteur, effectif_du, motif, "
                        + "saisi_par) values (:etablissement, :systeme, :saisi, :moteur, :effectif, :motif, :auteur)",
                new MapSqlParameterSource("etablissement", etablissement.code())
                        .addValue("systeme", choix.systeme())
                        .addValue("saisi", LocalDateTime.ofInstant(choix.saisie().a(), ZoneOffset.UTC))
                        .addValue("moteur", choix.moteur())
                        .addValue("effectif", choix.effectifDu())
                        .addValue("motif", choix.motif())
                        .addValue("auteur", choix.saisie().auteur()));
    }
}
