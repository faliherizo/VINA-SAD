package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.EcartDeFacture;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceFacture;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServicesFactures;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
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

    /** {@code %1$s} : la borne « une ligne » du dialecte, la seule chose que le gabarit reçoit. */
    private static final String LIGNES = """
            select f.numero, l.rang, l.jour, l.service, l.ecarts, u.identifiant as usager_id,
                   (select v.id from valeur_referentiel v where v.etablissement = l.etablissement
                      and v.type_cle = 'service-offert' and (v.code = l.service or v.code_externe = l.service)
                    order by case when v.code = l.service then 0 else 1 end %1$s) as service_id,
                   (select p.nom from partenaire_version p where p.partenaire_id = f.partenaire_id
                    order by p.numero desc %1$s) as prestataire
            from ligne_de_facture l
            join facture_de_prestataire f on f.identifiant = l.facture_id
            left join usager u on u.etablissement = l.etablissement and u.nam = l.nam
            where l.etablissement = :etablissement and l.jour between :du and :au
            order by l.jour, f.numero, l.rang
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;
    private final String lignes;

    public ServicesFacturesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
        this.lignes = LIGNES.formatted(dialecte.limiter("1"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceFacture> du(ContexteAutorisation contexte, LocalDate du, LocalDate au) {
        return jdbc.query(lignes, new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("du", du).addValue("au", au), this::lire);
    }

    private ServiceFacture lire(ResultSet ligne, int rang) throws SQLException {
        String ecarts = ligne.getString("ecarts");
        return new ServiceFacture(ligne.getString("numero"), ligne.getString("prestataire"), ligne.getInt("rang"),
                Optional.ofNullable(dialecte.lireUuid(ligne, "usager_id")).map(IdentifiantUsager::new),
                ligne.getObject("jour", LocalDate.class),
                Optional.ofNullable(dialecte.lireUuid(ligne, "service_id")).map(IdentifiantValeur::new),
                ligne.getString("service"), ecarts.isBlank() ? List.of() : Arrays.stream(ecarts.split(","))
                        .map(String::strip).map(code -> EcartDeFacture.valueOf(code).enClair()).toList());
    }
}
