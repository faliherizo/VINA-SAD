package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesICLSC;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les statistiques à transmettre à I-CLSC, lues des services rendus (critère 2.6; addenda 1, Q22 et Q23; ADR-0170,
 * Liquibase 108 et 206). Une version de service rendu produit une statistique si elle vaut — la confirmation, ou une
 * correction approuvée —, si le service a été réalisé (au moins en partie) à cette version ou avant, si l'occurrence
 * a un intervenant assigné, et si le service offert n'est pas marqué hors du SAD (attribut {@code prestationSad} à
 * faux). Les événements des demandes n'en produisent aucune. Directe ou indirecte : l'attribut {@code direct} du mode
 * d'intervention planifié. L'intervenant : l'auteur s'il est assigné à l'occurrence, sinon le premier assigné. Seules
 * partent les statistiques d'un usager qui porte un identifiant du système source I-CLSC (référentiel
 * {@code systeme-source}, code ou code externe {@code ICLSC}); le code du service est son code externe, à défaut son
 * code.
 */
@Repository
public class SourcesICLSCJdbc implements SourcesICLSC {

    private static final String EN_ATTENTE = """
            with iclsc as (
                select i.usager_id, min(i.valeur) as valeur from fiche_usager_identifiant_source i
                join valeur_referentiel v on v.id = i.systeme_valeur_id
                where i.etablissement = :etablissement and v.type_cle = 'systeme-source'
                  and (v.code = 'ICLSC' or v.code_externe = 'ICLSC')
                group by i.usager_id),
            effectives as (
                select v.* from service_rendu_version v
                where v.etablissement = :etablissement and v.usager_id is not null
                  and (v.numero = 1 or exists (select 1 from decision_correction_service c
                                               where c.version_id = v.identifiant and c.approuvee))),
            statistiques as (
                select 'SRV-VER:' || cast(v.identifiant as varchar) as cle,
                       case when exists (select 1 from effectives e where e.service_rendu_id = v.service_rendu_id
                                         and e.numero < v.numero and e.nature in ('REALISE', 'PARTIELLEMENT_REALISE'))
                            then 'CORRECTION' else 'INTERVENTION' end as nature,
                       v.usager_id, v.service_rendu_id as objet, coalesce(v.debut, v.signee_a) as survenu,
                       coalesce(s.code_externe, s.code) as service,
                       case when m.valeur = 'true' then 'DIRECTE' else 'INDIRECTE' end as type,
                       coalesce(a.intervenant, (select min(o.intervenant) from participant_occurrence o
                                                where o.occurrence_id = r.occurrence_id)) as intervenant,
                       v.nature as issue, coalesce(v.duree_minutes, 0) as duree
                from effectives v
                join service_rendu r on r.identifiant = v.service_rendu_id
                join intervention_planifiee p on p.identifiant = r.intervention_id
                join valeur_referentiel s on s.id = v.service_valeur_id
                left join attribut_referentiel m on m.valeur_id = p.mode_valeur_id and m.cle = 'direct'
                left join participant_occurrence a on a.occurrence_id = r.occurrence_id and a.intervenant = v.auteur
                where exists (select 1 from effectives e where e.service_rendu_id = v.service_rendu_id
                              and e.numero <= v.numero and e.nature in ('REALISE', 'PARTIELLEMENT_REALISE'))
                  and not exists (select 1 from attribut_referentiel h where h.valeur_id = v.service_valeur_id
                                  and h.cle = 'prestationSad' and h.valeur = 'false'))
            select f.cle, f.nature, f.objet, f.survenu, f.service, f.type, f.intervenant, f.issue, f.duree,
                   i.valeur as identifiant
            from statistiques f join iclsc i on i.usager_id = f.usager_id
            where f.intervenant is not null
              and not exists (select 1 from fait_de_lot_iclsc r
                              where r.etablissement = :etablissement and r.cle = f.cle)
            order by f.survenu, f.cle
            limit :limite
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public SourcesICLSCJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FaitICLSC> enAttente(IdentifiantEtablissement etablissement, int limite) {
        return jdbc.query(EN_ATTENTE, new MapSqlParameterSource("etablissement", etablissement.code())
                .addValue("limite", limite), (ligne, rang) -> fait(ligne));
    }

    private static FaitICLSC fait(ResultSet ligne) throws SQLException {
        return new FaitICLSC(ligne.getString("cle"), FaitICLSC.Nature.valueOf(ligne.getString("nature")),
                ligne.getString("identifiant"), ligne.getObject("objet", UUID.class),
                ligne.getObject("survenu", LocalDateTime.class).toInstant(ZoneOffset.UTC), ligne.getString("service"),
                new FaitICLSC.Prestation(FaitICLSC.TypeDIntervention.valueOf(ligne.getString("type")),
                        ligne.getString("intervenant"), ligne.getString("issue"), ligne.getInt("duree")));
    }

    @Override
    @Transactional
    public void reserver(IdentifiantEtablissement etablissement, FaitICLSC fait, String controle, UUID message) {
        jdbc.update("insert into fait_de_lot_iclsc (etablissement, cle, lot, message_id) values (:etablissement, "
                + ":cle, :lot, :message)", new MapSqlParameterSource("etablissement", etablissement.code())
                .addValue("cle", fait.cle()).addValue("lot", controle).addValue("message", message));
    }
}
