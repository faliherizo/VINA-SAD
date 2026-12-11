package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.FaitsDuPrestataire;
import ca.vinaitsolution.telesoin.domain.facturation.ServicesDeclaresReconnus;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les services déclarés hors plan et reconnus (critère 8.5, ADR-0119, Liquibase 122) : le service est celui du mandat
 * sous lequel le prestataire les a déclarés. Un service rattaché au service rendu d'une occurrence (ADR-0135,
 * Liquibase 182) n'y figure plus : le service rendu le compte déjà, une seule fois.
 */
@Repository
public class ServicesDeclaresReconnusJdbc implements ServicesDeclaresReconnus {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public ServicesDeclaresReconnusJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FaitsDuPrestataire.Realise> duPrestataire(ContexteAutorisation contexte, UUID partenaire, LocalDate du,
                                                          LocalDate au) {
        return jdbc.query("select s.usager_id, m.service_valeur_id, s.rendu, s.duree_minutes "
                        + "from service_declare_partenaire s join decision_service_declare d on d.service_id = "
                        + "s.identifiant join mandat_partenaire m on m.identifiant = s.mandat_id "
                        + "where s.etablissement = :etab and s.partenaire_id = :partenaire and d.reconnu "
                        + "and s.rendu between :du and :au and not exists (select 1 from service_declare_rattache r "
                        + "where r.service_id = s.identifiant) order by s.rendu",
                new MapSqlParameterSource("etab", contexte.etablissement().code()).addValue("partenaire", partenaire)
                        .addValue("du", du).addValue("au", au),
                (ligne, rang) -> new FaitsDuPrestataire.Realise(
                        new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                        new IdentifiantValeur(dialecte.lireUuid(ligne, "service_valeur_id")),
                        ligne.getObject("rendu", LocalDate.class), Duration.ofMinutes(ligne.getInt("duree_minutes")),
                                FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE));
    }
}
