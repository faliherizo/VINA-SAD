package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesICLSC;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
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
 * d'intervention planifié. L'intervenant : l'auteur s'il est assigné à l'occurrence, sinon le premier assigné non
 * retiré. Une visite à plusieurs (addenda 2, Q25) produit en plus un fait par autre intervenant assigné et non retiré,
 * avec la durée et les actes du service : la clé {@code SRV-PAR:<participant_occurrence>:<numéro de version>} laisse
 * intacte celle du premier, {@code SRV-VER:<version>}, déjà transmise avant l'addenda. Seules
 * partent les statistiques d'un usager qui porte un identifiant du système source I-CLSC (référentiel
 * {@code systeme-source}, code ou code externe {@code ICLSC}); le code du service est son code externe, à défaut son
 * code. Addenda 3, Q19 (Liquibase 340, ADR-0233) : le mode de réalisation de la version, par le code externe de sa
 * valeur — à défaut son code —, non précisé s'il manque.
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
            presents as (
                select o.identifiant, o.occurrence_id, o.intervenant from participant_occurrence o
                where o.etablissement = :etablissement
                  and not exists (select 1 from retrait_participant x where x.occurrence_id = o.occurrence_id
                                  and x.intervenant = o.intervenant)),
            premiers as (
                select 'SRV-VER:' || cast(v.identifiant as varchar) as cle, v.numero, r.occurrence_id,
                       case when exists (select 1 from effectives e where e.service_rendu_id = v.service_rendu_id
                                         and e.numero < v.numero and e.nature in ('REALISE', 'PARTIELLEMENT_REALISE'))
                            then 'CORRECTION' else 'INTERVENTION' end as nature,
                       v.usager_id, v.service_rendu_id as objet, coalesce(v.debut, v.signee_a) as survenu,
                       coalesce(s.code_externe, s.code) as service,
                       case when m.valeur = 'true' then 'DIRECTE' else 'INDIRECTE' end as type,
                       coalesce(a.intervenant, (select min(o.intervenant) from presents o
                                                where o.occurrence_id = r.occurrence_id)) as intervenant,
                       v.nature as issue, coalesce(v.duree_minutes, 0) as duree,
                       coalesce(mr.code_externe, mr.code) as mode_de_realisation
                from effectives v
                join service_rendu r on r.identifiant = v.service_rendu_id
                join intervention_planifiee p on p.identifiant = r.intervention_id
                join valeur_referentiel s on s.id = v.service_valeur_id
                left join attribut_referentiel m on m.valeur_id = p.mode_valeur_id and m.cle = 'direct'
                left join valeur_referentiel mr on mr.id = v.mode_realisation_valeur_id
                left join presents a on a.occurrence_id = r.occurrence_id and a.intervenant = v.auteur
                where exists (select 1 from effectives e where e.service_rendu_id = v.service_rendu_id
                              and e.numero <= v.numero and e.nature in ('REALISE', 'PARTIELLEMENT_REALISE'))
                  and not exists (select 1 from attribut_referentiel h where h.valeur_id = v.service_valeur_id
                                  and h.cle = 'prestationSad' and h.valeur = 'false')),
            statistiques as (
                select cle, nature, usager_id, objet, survenu, service, type, intervenant, issue, duree,
                       mode_de_realisation from premiers
                union all
                select 'SRV-PAR:' || cast(o.identifiant as varchar) || ':' || cast(p.numero as varchar), p.nature,
                       p.usager_id, p.objet, p.survenu, p.service, p.type, o.intervenant, p.issue, p.duree,
                       p.mode_de_realisation
                from premiers p join presents o on o.occurrence_id = p.occurrence_id
                where p.intervenant is not null and o.intervenant <> p.intervenant)
            select f.cle, f.nature, f.objet, f.survenu, f.service, f.type, f.intervenant, f.issue, f.duree,
                   f.mode_de_realisation, i.valeur as identifiant
            from statistiques f join iclsc i on i.usager_id = f.usager_id
            where f.intervenant is not null
              and not exists (select 1 from fait_de_lot_iclsc r
                              where r.etablissement = :etablissement and r.cle = f.cle)
            order by f.survenu, f.cle
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public SourcesICLSCJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FaitICLSC> enAttente(IdentifiantEtablissement etablissement, int limite) {
        return jdbc.query(EN_ATTENTE + dialecte.limiter(":limite"),
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("limite", limite),
                (ligne, rang) -> fait(ligne));
    }

    private FaitICLSC fait(ResultSet ligne) throws SQLException {
        return new FaitICLSC(ligne.getString("cle"), FaitICLSC.Nature.valueOf(ligne.getString("nature")),
                ligne.getString("identifiant"), dialecte.lireUuid(ligne, "objet"),
                ligne.getObject("survenu", LocalDateTime.class).toInstant(ZoneOffset.UTC), ligne.getString("service"),
                new FaitICLSC.Prestation(FaitICLSC.TypeDIntervention.valueOf(ligne.getString("type")),
                        ligne.getString("intervenant"), ligne.getString("issue"), ligne.getInt("duree"),
                        ligne.getString("mode_de_realisation")));
    }

    @Override
    @Transactional
    public void reserver(IdentifiantEtablissement etablissement, FaitICLSC fait, String controle, UUID message) {
        jdbc.update("insert into fait_de_lot_iclsc (etablissement, cle, lot, message_id) values (:etablissement, "
                + ":cle, :lot, :message)", new MapSqlParameterSource("etablissement", etablissement.code())
                .addValue("cle", fait.cle()).addValue("lot", controle).addValue("message", message));
    }
}
