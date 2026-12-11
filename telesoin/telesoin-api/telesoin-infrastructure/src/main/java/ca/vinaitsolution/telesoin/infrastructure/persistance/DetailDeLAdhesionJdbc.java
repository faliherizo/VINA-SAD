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
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Détail de l'adhésion au protocole (US-618, critère 11.2) : les occurrences attendues échues sur la période qu'une
 * ligne compte, avec leur devenir. Mêmes faits et même jointure que l'agrégat ({@code RapportRepository.adhesion}).
 */
@Repository
public class DetailDeLAdhesionJdbc implements SourceDuDetail {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DetailDeLAdhesionJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    public DetailOffert offert() {
        return DetailsDesRapports.ADHESION;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LigneDeDetail> detail(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                                      Map<String, String> ligne, PorteeDeLecture portee) {
        if (LectureDuDetail.neVoitRien(portee)) {
            return List.of();
        }
        var parametres = LectureDuDetail.parametres(contexte, portefeuille, portee)
                .addValue("protocole", ligne.get("code_protocole"));
        return jdbc.query("select o.id, o.usager_id, e.equipe_id, o.parametre, o.echeance, o.statut "
                + "from mesure_attendue o join episode_suivi e on e.usager_id = o.usager_id "
                + "and e.etablissement = o.etablissement "
                + "where o.etablissement = :etablissement and o.echeance >= :debut and o.echeance < :fin "
                + "and coalesce(e.code_protocole, '') = :protocole "
                + "and (:limitee = :non or e.equipe_id in (:equipes)) "
                + "order by o.echeance, o.id " + dialecte.limiter(":plafond"), parametres, (lue, rang) ->
                new LigneDeDetail(dialecte.lireUuid(lue, "id").toString(), LectureDuDetail.usager(dialecte, lue),
                        LectureDuDetail.equipe(dialecte, lue), List.of(lue.getString("parametre"),
                        LectureDuDetail.instant(lue, "echeance"), lue.getString("statut"))));
    }
}
