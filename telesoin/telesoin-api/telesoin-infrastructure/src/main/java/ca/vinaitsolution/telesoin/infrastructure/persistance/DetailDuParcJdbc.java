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
 * Détail de l'état du parc d'appareils (US-618, critère 11.2) : les appareils d'une famille et d'un état. Comme
 * l'agrégat ({@code RapportRepository.parc}), un instantané de l'établissement, sans période.
 *
 * <p>Un appareil ne nomme personne : le détail dit s'il est attribué, jamais à qui — l'inventaire du parc le dit, sous
 * son propre droit.
 */
@Repository
public class DetailDuParcJdbc implements SourceDuDetail {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DetailDuParcJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    public DetailOffert offert() {
        return DetailsDesRapports.PARC;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LigneDeDetail> detail(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                                      Map<String, String> ligne, PorteeDeLecture portee) {
        var parametres = LectureDuDetail.parametres(contexte, portefeuille, portee)
                .addValue("famille", ligne.get("famille"))
                .addValue("etat", ligne.get("etat"));
        return jdbc.query("select p.numero_de_serie, p.modele, p.entre_en_parc_a, p.usager_courant is not null as "
                + "attribue, p.reattributions from appareil p "
                + "where p.etablissement = :etablissement and p.famille = :famille and p.etat = :etat "
                + "order by p.numero_de_serie " + dialecte.limiter(":plafond"), parametres, (lue, rang) -> {
                    String numero = lue.getString("numero_de_serie");
                    return LigneDeDetail.anonyme(numero, List.of(numero,
                            Optional.ofNullable(lue.getString("modele")).orElse(""),
                            LectureDuDetail.instant(lue, "entre_en_parc_a"),
                            String.valueOf(lue.getBoolean("attribue")), String.valueOf(lue.getInt("reattributions"))));
                });
    }
}
