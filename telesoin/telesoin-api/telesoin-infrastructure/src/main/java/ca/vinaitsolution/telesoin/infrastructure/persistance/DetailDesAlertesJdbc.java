package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.rapport.DetailOffert;
import ca.vinaitsolution.telesoin.domain.rapport.DetailsDesRapports;
import ca.vinaitsolution.telesoin.domain.rapport.LigneDeDetail;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.SourceDuDetail;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Détail des alertes et délais de prise en charge (US-618, critère 11.2) : les alertes d'un niveau générées sur la
 * période, avec leur prise en charge. Mêmes faits que l'agrégat ({@code RapportRepository.alertesParNiveau}); le
 * délai est en minutes entières, comme celui dont la ligne prend la médiane.
 */
@Repository
public class DetailDesAlertesJdbc implements SourceDuDetail {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DetailDesAlertesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    public DetailOffert offert() {
        return DetailsDesRapports.ALERTES;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LigneDeDetail> detail(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                                      Map<String, String> ligne, PorteeDeLecture portee) {
        if (LectureDuDetail.neVoitRien(portee)) {
            return List.of();
        }
        var parametres = LectureDuDetail.parametres(contexte, portefeuille, portee)
                .addValue("niveau", ligne.get("niveau"));
        return jdbc.query("select a.id, a.usager_id, a.equipe_id, a.generee_a, a.etat, a.prise_en_charge_a, "
                + "a.faux_positif from alerte a "
                + "where a.etablissement = :etablissement and a.generee_a >= :debut and a.generee_a < :fin "
                + "and a.niveau = :niveau and (:limitee = :non or a.equipe_id in (:equipes)) "
                + "order by a.generee_a, a.id " + dialecte.limiter(":plafond"), parametres, (lue, rang) -> {
                    Instant generee = InstantsEnBase.lire(lue, "generee_a");
                    Instant prise = InstantsEnBase.lireFacultatif(lue, "prise_en_charge_a");
                    return new LigneDeDetail(dialecte.lireUuid(lue, "id").toString(),
                            LectureDuDetail.usager(dialecte, lue),
                            LectureDuDetail.equipe(dialecte, lue), List.of(generee.toString(), lue.getString("etat"),
                            prise == null ? "" : prise.toString(),
                            prise == null ? "" : String.valueOf(Duration.between(generee, prise).toMinutes()),
                            String.valueOf(lue.getBoolean("faux_positif"))));
                });
    }
}
