package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.LotICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesICLSC;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les faits à transmettre à I-CLSC, lus des demandes et des services rendus (critère 2.6, ADR-0064, Liquibase 108) :
 * réception (ouverture), transition (statut, ou fermeture si la demande est fermée, refusée ou annulée), assignation;
 * chaque version d'un service rendu (intervention, puis corrections). Seuls partent les faits d'un usager qui porte un
 * identifiant du système source I-CLSC (référentiel {@code systeme-source}, code ou code externe {@code ICLSC}); le
 * code du service est son code externe, à défaut son code.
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
            faits as (
                select 'DEM-EVT:' || cast(e.identifiant as varchar) as cle,
                       case when e.nature = 'RECEPTION' then 'OUVERTURE'
                            when e.nature = 'ASSIGNATION' then 'ASSIGNATION'
                            when e.nature_etat in ('FERMEE', 'REFUSEE', 'ANNULEE') then 'FERMETURE'
                            else 'STATUT' end as nature,
                       e.usager_id, e.demande_id as objet, e.survenue_a as survenu,
                       coalesce(s.code_externe, s.code) as service,
                       case when e.nature = 'ASSIGNATION' then coalesce(e.apres, d.intervenant, '')
                            else e.etat end as detail
                from demande_evenement e
                join demande_service d on d.identifiant = e.demande_id
                join valeur_referentiel s on s.id = d.service_valeur_id
                where e.etablissement = :etablissement and e.nature in ('RECEPTION', 'TRANSITION', 'ASSIGNATION')
                union all
                select 'SRV-VER:' || cast(v.identifiant as varchar),
                       case when v.numero = 1 then 'INTERVENTION' else 'CORRECTION' end,
                       v.usager_id, v.service_rendu_id, coalesce(v.debut, v.signee_a),
                       coalesce(s.code_externe, s.code),
                       v.nature || coalesce(':' || cast(v.duree_minutes as varchar), '')
                from service_rendu_version v
                join valeur_referentiel s on s.id = v.service_valeur_id
                where v.etablissement = :etablissement and v.usager_id is not null)
            select f.cle, f.nature, f.objet, f.survenu, f.service, f.detail, i.valeur as identifiant
            from faits f join iclsc i on i.usager_id = f.usager_id
            where not exists (select 1 from fait_de_lot_iclsc r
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
                .addValue("limite", limite), (ligne, rang) -> new FaitICLSC(ligne.getString("cle"),
                FaitICLSC.Nature.valueOf(ligne.getString("nature")), ligne.getString("identifiant"),
                ligne.getObject("objet", UUID.class),
                ligne.getObject("survenu", LocalDateTime.class).toInstant(ZoneOffset.UTC), ligne.getString("service"),
                ligne.getString("detail")));
    }

    @Override
    @Transactional
    public void reserver(LotICLSC lot, UUID message) {
        jdbc.batchUpdate("insert into fait_de_lot_iclsc (etablissement, cle, lot, message_id) values (:etablissement, "
                        + ":cle, :lot, :message)", lot.faits().stream().map(fait -> new MapSqlParameterSource(
                        "etablissement", lot.etablissement().code()).addValue("cle", fait.cle())
                        .addValue("lot", lot.numero()).addValue("message", message)).toArray(MapSqlParameterSource[]::new));
    }
}
