package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.Autorisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.AutorisationsDesServices;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ce qu'autorisent une demande (Liquibase 076) ou un plan (077), dans l'établissement du contexte (critère
 * 7.4, ADR-0043). Port de lecture étroit : la nature et le service d'une demande, l'existence d'une version
 * en vigueur d'un plan, rien d'autre.
 *
 * <p>Une demande refusée ou annulée n'autorise rien; une demande reçue, en cours, en attente ou fermée
 * autorise le service qu'elle nomme. Un plan autorise à partir du jour où sa première version entre en
 * vigueur; il nomme le service de sa demande s'il en a une.
 */
@Repository
public class AutorisationsDesServicesJdbc implements AutorisationsDesServices {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public AutorisationsDesServicesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Autorisation> parLaDemande(ContexteAutorisation contexte, UUID demande) {
        return jdbc.query("select nature, service_valeur_id from demande_service where identifiant = :id "
                + "and etablissement = :etablissement", parametres(contexte, demande), ligne -> {
                    if (!ligne.next()) {
                        return Optional.<Autorisation>empty();
                    }
                    String nature = ligne.getString("nature");
                    return Optional.of(new Autorisation(!"REFUSEE".equals(nature) && !"ANNULEE".equals(nature),
                            Optional.of(new IdentifiantValeur(dialecte.lireUuid(ligne, "service_valeur_id")))));
                });
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Autorisation> parLePlan(ContexteAutorisation contexte, UUID plan, LocalDate jour) {
        return jdbc.query("select p.demande_service_id, (select count(*) from plan_intervention_version v "
                + "where v.plan_id = p.identifiant and v.en_vigueur_le <= :jour) as en_vigueur, "
                + "d.service_valeur_id from plan_intervention p left join demande_service d "
                + "on d.identifiant = p.demande_service_id and d.etablissement = p.etablissement "
                + "where p.identifiant = :id and p.etablissement = :etablissement",
                parametres(contexte, plan).addValue("jour", jour), ligne -> {
                    if (!ligne.next()) {
                        return Optional.<Autorisation>empty();
                    }
                    return Optional.of(new Autorisation(ligne.getLong("en_vigueur") > 0,
                            Optional.ofNullable(dialecte.lireUuid(ligne, "service_valeur_id"))
                                    .map(IdentifiantValeur::new)));
                });
    }

    private static MapSqlParameterSource parametres(ContexteAutorisation contexte, UUID id) {
        return new MapSqlParameterSource("id", id).addValue("etablissement", contexte.etablissement().code());
    }
}
