package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.RattachementsDeLUsager;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Vérifie qu'une demande (Liquibase 076) ou un plan (077) cité par une intervention planifiée est celui de
 * son usager, dans l'établissement du contexte (ADR-0040). Une seule ligne comptée, rien n'est lu d'autre.
 */
@Repository
public class RattachementsDeLUsagerJdbc implements RattachementsDeLUsager {

    private final NamedParameterJdbcTemplate jdbc;

    public RattachementsDeLUsagerJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean demandeDe(ContexteAutorisation contexte, UUID demande, IdentifiantUsager usager) {
        return existe("select count(*) from demande_service where identifiant = :id and etablissement = "
                + ":etablissement and usager_id = :usager", contexte, demande, usager);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean planDe(ContexteAutorisation contexte, UUID plan, IdentifiantUsager usager) {
        return existe("select count(*) from plan_intervention where identifiant = :id and etablissement = "
                + ":etablissement and usager_id = :usager", contexte, plan, usager);
    }

    private boolean existe(String requete, ContexteAutorisation contexte, UUID id, IdentifiantUsager usager) {
        Long nombre = jdbc.queryForObject(requete, new MapSqlParameterSource("id", id)
                .addValue("etablissement", contexte.etablissement().code())
                .addValue("usager", usager.valeur()), Long.class);
        return nombre != null && nombre > 0;
    }
}
