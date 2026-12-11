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
 * Détail de l'activité clinique par équipe (US-618, critère 11.2) : les interventions consignées qu'une ligne compte.
 *
 * <p>Mêmes faits et même jointure que l'agrégat ({@code RapportRepository.activiteClinique}) — la note, l'épisode de
 * son usager, le type de l'intervention, la période de réalisation —, pour que la liste redonne le nombre de la
 * ligne; l'équipe de la ligne est celle de l'épisode, « SANS_EQUIPE » s'il n'en a pas.
 */
@Repository
public class DetailDeLActiviteCliniqueJdbc implements SourceDuDetail {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DetailDeLActiviteCliniqueJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    public DetailOffert offert() {
        return DetailsDesRapports.ACTIVITE_CLINIQUE;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LigneDeDetail> detail(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                                      Map<String, String> ligne, PorteeDeLecture portee) {
        if (LectureDuDetail.neVoitRien(portee)) {
            return List.of();
        }
        var parametres = LectureDuDetail.parametres(contexte, portefeuille, portee)
                .addValue("equipe", ligne.get("equipe"))
                .addValue("type", ligne.get("type_intervention"));
        return jdbc.query("select n.identifiant, n.usager_id, e.equipe_id, n.realisee_a, n.duree_minutes "
                + "from note_intervention n join episode_suivi e on e.usager_id = n.usager_id "
                + "and e.etablissement = n.etablissement join valeur_referentiel v on v.id = n.type_valeur_id "
                + "where n.etablissement = :etablissement and n.realisee_a >= :debut and n.realisee_a < :fin "
                + "and coalesce(cast(e.equipe_id as varchar), 'SANS_EQUIPE') = :equipe and v.code = :type "
                + "and (:limitee = :non or e.equipe_id in (:equipes)) "
                + "order by n.realisee_a, n.identifiant " + dialecte.limiter(":plafond"), parametres, (lue, rang) ->
                new LigneDeDetail(dialecte.lireUuid(lue, "identifiant").toString(),
                        LectureDuDetail.usager(dialecte, lue),
                        LectureDuDetail.equipe(dialecte, lue), List.of(LectureDuDetail.instant(lue, "realisee_a"),
                        String.valueOf(lue.getInt("duree_minutes")))));
    }
}
