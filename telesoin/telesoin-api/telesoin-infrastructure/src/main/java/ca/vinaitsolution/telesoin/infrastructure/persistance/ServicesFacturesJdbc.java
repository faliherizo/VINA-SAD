package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.EcartDeFacture;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceFacture;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServicesFactures;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur du port {@link ServicesFactures} (critère 7.4, ADR-0071, Liquibase 111), du côté de la facturation : les
 * lignes des factures de prestataires dont le jour tombe sur la période, l'usager reconnu par son NAM et le service
 * par son code (ou code externe), comme au rapprochement de la facture, avec les écarts que ce rapprochement a notés.
 */
@Repository
public class ServicesFacturesJdbc implements ServicesFactures {

    private static final String LIGNES = """
            select f.numero, l.rang, l.jour, l.service, l.ecarts, u.identifiant as usager_id,
                   (select v.id from valeur_referentiel v where v.etablissement = l.etablissement
                      and v.type_cle = 'service-offert' and (v.code = l.service or v.code_externe = l.service)
                    order by v.code = l.service desc limit 1) as service_id,
                   (select p.nom from partenaire_version p where p.partenaire_id = f.partenaire_id
                    order by p.numero desc limit 1) as prestataire
            from ligne_de_facture l
            join facture_de_prestataire f on f.identifiant = l.facture_id
            left join usager u on u.etablissement = l.etablissement and u.nam = l.nam
            where l.etablissement = :etablissement and l.jour between :du and :au
            order by l.jour, f.numero, l.rang
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public ServicesFacturesJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceFacture> du(ContexteAutorisation contexte, LocalDate du, LocalDate au) {
        return jdbc.query(LIGNES, new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("du", du).addValue("au", au), ServicesFacturesJdbc::lire);
    }

    private static ServiceFacture lire(ResultSet ligne, int rang) throws SQLException {
        String ecarts = ligne.getString("ecarts");
        return new ServiceFacture(ligne.getString("numero"), ligne.getString("prestataire"), ligne.getInt("rang"),
                Optional.ofNullable(ligne.getObject("usager_id", UUID.class)).map(IdentifiantUsager::new),
                ligne.getObject("jour", LocalDate.class),
                Optional.ofNullable(ligne.getObject("service_id", UUID.class)).map(IdentifiantValeur::new),
                ligne.getString("service"), ecarts.isBlank() ? List.of() : Arrays.stream(ecarts.split(","))
                        .map(String::strip).map(code -> EcartDeFacture.valueOf(code).enClair()).toList());
    }
}
