package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.rapport.DetailOffert;
import ca.vinaitsolution.telesoin.domain.rapport.DetailsDesRapports;
import ca.vinaitsolution.telesoin.domain.rapport.LigneDeDetail;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.SourceDuDetail;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Détail de l'utilisation de la plateforme (US-618, critère 11.2) : les exécutions d'un acte journalisé sur la
 * période. Mêmes faits que l'agrégat ({@code RapportRepository.utilisation}); la colonne « clinique » de la ligne
 * découle de l'acte et ne filtre rien de plus.
 *
 * <p>L'usager qu'un acte a pu viser n'est pas montré : ce détail répond à « qui a fait quoi, quand », sous le droit
 * de consulter le journal, et non à une question sur un dossier.
 */
@Repository
public class DetailDeLUtilisationJdbc implements SourceDuDetail {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DetailDeLUtilisationJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    public DetailOffert offert() {
        return DetailsDesRapports.UTILISATION;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LigneDeDetail> detail(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                                      Map<String, String> ligne, PorteeDeLecture portee) {
        var parametres = LectureDuDetail.parametres(contexte, portefeuille, portee)
                .addValue("acte", ligne.get("acte"));
        return jdbc.query("select j.id, j.survenu_a, j.auteur, j.reussi, j.duree_ms, j.provenance "
                + "from journal_utilisation j "
                + "where j.etablissement = :etablissement and j.survenu_a >= :debut and j.survenu_a < :fin "
                + "and j.acte = :acte order by j.survenu_a, j.id "
                + dialecte.limiter(":plafond"), parametres, (lue, rang) ->
                LigneDeDetail.anonyme(dialecte.lireUuid(lue, "id").toString(), List.of(
                        LectureDuDetail.instant(lue, "survenu_a"), lue.getString("auteur"),
                        String.valueOf(lue.getBoolean("reussi")), String.valueOf(lue.getLong("duree_ms")),
                        Optional.ofNullable(lue.getString("provenance")).orElse(""))));
    }
}
