package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDeRealisation;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Dépôt Spring Data des statistiques à transmettre à I-CLSC et de leurs réservations (critère 2.6; addenda 1, Q22 et
 * Q23; addenda 2, Q25; addenda 3, Q19; ADR-0170, ADR-0233; ADR-0229, ADR-0259), consommé par {@link SourcesICLSCJpa}
 * seul.
 *
 * <p>L'extraction est une suite de CTE en HQL 6, sans SQL propre à un SGBD : {@code iclsc} (l'identifiant I-CLSC de
 * l'usager), {@code effectives} (les versions qui valent — la confirmation, ou une correction approuvée),
 * {@code presents} (les intervenants assignés et non retirés), {@code premiers} (une statistique par version réalisée,
 * au nom de l'auteur s'il est présent, sinon du premier assigné), {@code statistiques} (plus une par autre présent,
 * addenda 2, Q25). Les clés s'écrivent avec la forme textuelle minuscule des identifiants, la même sur les deux SGBD
 * (SQL Server rend un {@code uniqueidentifier} en majuscules).
 *
 * <p>Le premier assigné est celui dont l'assignation est la plus ancienne, départagée par la forme textuelle de son
 * identifiant : un ordre d'instants et de chiffres hexadécimaux, que la collation des deux SGBD range de même — ce que
 * l'ordre alphabétique des comptes ne garantit pas (la ponctuation d'un nom de compte s'y range autrement).
 */
public interface StatistiquesICLSCRepository extends Repository<FaitDeLotICLSCJpa, FaitDeLotICLSCJpa.Cle> {

    /** Une statistique lue, telle que la base l'assemble. */
    record StatistiqueLue(String cle, String nature, UUID objet, Instant survenu, String service, String type,
                          String intervenant, NatureDeRealisation issue, int duree, String modeDeRealisation,
                          String identifiant) {
    }

    FaitDeLotICLSCJpa save(FaitDeLotICLSCJpa reservation);

    /** Les statistiques de l'établissement pas encore réservées, de la plus ancienne à la plus récente, puis par clé. */
    @Query("""
            with iclsc as (
                select i.usagerId as usager, min(i.valeur) as valeur
                  from IdentifiantSourceDeLaFicheJpa i
                  join ValeurReferentielJpa s on s.id = i.systeme
                 where i.etablissement = :etablissement and s.typeCle = 'systeme-source'
                   and (s.code = 'ICLSC' or s.codeExterne = 'ICLSC')
                 group by i.usagerId),
            effectives as (
                select v.identifiant as identifiant, v.serviceRenduId as serviceRendu, v.numero as numero,
                       v.nature as nature, v.usagerId as usager, v.debut as debut, v.signeeA as signeeA,
                       v.serviceValeurId as service, v.dureeMinutes as duree, v.auteur as auteur,
                       v.modeRealisationValeurId as modeDeRealisation
                  from VersionDuServiceRenduJpa v
                 where v.etablissement = :etablissement and v.usagerId is not null
                   and (v.numero = 1 or exists (select 1 from DecisionSurCorrectionJpa c
                                                where c.versionId = v.identifiant and c.approuvee))),
            presents as (
                select o.identifiant as identifiant, o.occurrence as occurrence, o.intervenant as intervenant,
                       o.assigneA as assigneA
                  from ParticipantDOccurrenceJpa o
                 where o.etablissement = :etablissement
                   and not exists (select 1 from RetraitDeParticipantJpa x where x.occurrence = o.occurrence
                                   and x.intervenant = o.intervenant)),
            premiers as (
                select 'SRV-VER:' || lower(cast(v.identifiant as String)) as cle, v.numero as numero,
                       r.occurrenceId as occurrence,
                       case when exists (select 1 from effectives e where e.serviceRendu = v.serviceRendu
                                         and e.numero < v.numero and e.nature in :realisees)
                            then 'CORRECTION' else 'INTERVENTION' end as nature,
                       v.usager as usager, v.serviceRendu as objet, coalesce(v.debut, v.signeeA) as survenu,
                       coalesce(s.codeExterne, s.code) as service,
                       case when exists (select 1 from ValeurReferentielJpa d join d.attributs m
                                         where d.id = p.mode and key(m) = 'direct' and value(m) = 'true')
                            then 'DIRECTE' else 'INDIRECTE' end as type,
                       coalesce(a.intervenant,
                                (select min(o.intervenant) from presents o where o.occurrence = r.occurrenceId
                                    and not exists (select 1 from presents q where q.occurrence = o.occurrence
                                                    and (q.assigneA < o.assigneA or q.assigneA = o.assigneA
                                                         and lower(cast(q.identifiant as String))
                                                             < lower(cast(o.identifiant as String)))))) as intervenant,
                       v.nature as issue, coalesce(v.duree, 0) as duree,
                       coalesce(mr.codeExterne, mr.code) as modeDeRealisation
                  from effectives v
                  join ServiceRenduJpa r on r.identifiant = v.serviceRendu
                  join InterventionPlanifieeJpa p on p.identifiant = r.interventionId
                  join ValeurReferentielJpa s on s.id = v.service
                  left join ValeurReferentielJpa mr on mr.id = v.modeDeRealisation
                  left join presents a on a.occurrence = r.occurrenceId and a.intervenant = v.auteur
                 where exists (select 1 from effectives e where e.serviceRendu = v.serviceRendu
                               and e.numero <= v.numero and e.nature in :realisees)
                   and not exists (select 1 from ValeurReferentielJpa h join h.attributs b
                                   where h.id = v.service and key(b) = 'prestationSad' and value(b) = 'false')),
            statistiques as (
                select f.cle as cle, f.nature as nature, f.usager as usager, f.objet as objet, f.survenu as survenu,
                       f.service as service, f.type as type, f.intervenant as intervenant, f.issue as issue,
                       f.duree as duree, f.modeDeRealisation as modeDeRealisation
                  from premiers f
                union all
                select 'SRV-PAR:' || lower(cast(o.identifiant as String)) || ':' || cast(f.numero as String),
                       f.nature, f.usager, f.objet, f.survenu, f.service, f.type, o.intervenant, f.issue, f.duree,
                       f.modeDeRealisation
                  from premiers f
                  join presents o on o.occurrence = f.occurrence
                 where f.intervenant is not null and o.intervenant <> f.intervenant)
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.StatistiquesICLSCRepository$StatistiqueLue(
                   f.cle, f.nature, f.objet, f.survenu, f.service, f.type, f.intervenant, f.issue, f.duree,
                   f.modeDeRealisation, i.valeur)
              from statistiques f
              join iclsc i on i.usager = f.usager
             where f.intervenant is not null
               and not exists (select 1 from FaitDeLotICLSCJpa r where r.etablissement = :etablissement
                               and r.cle = f.cle)
             order by f.survenu, f.cle
            """)
    List<StatistiqueLue> enAttente(@Param("etablissement") String etablissement,
                                   @Param("realisees") Collection<NatureDeRealisation> realisees, Limit limite);
}
