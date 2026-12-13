package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.DirectionDeMessage;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Dépôt Spring Data du journal des messages d'interface (ADR-0063; ADR-0229, ADR-0259), consommé par
 * {@link DepotMessagesDInterfaceJpa} seul. Tout s'y écrit en HQL portable, sans SQL propre à un SGBD : le statut courant
 * d'un message est le traitement de rang le plus haut hors doublons, lu par une sous-requête corrélée; le bilan des
 * flux passe par une CTE, des agrégats filtrés ({@code filter (where …)}, qu'Hibernate rend en {@code case} là où le
 * SGBD ne les connaît pas) et des délais comptés en nanosecondes ({@code by nanosecond}).
 */
public interface MessagesDInterfaceRepository extends Repository<MessageDInterfaceJpa, UUID> {

    /** Les colonnes d'un message, sans son contenu chiffré : une liste du journal ne le lit jamais. */
    String COLONNES = """
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.MessagesDInterfaceRepository$MessageLu(
                   m.identifiant, m.etablissement, m.flux, m.direction, m.source, m.typeDeMessage,
                   m.identifiantDeMessage, m.version, m.dateDuMessage, m.recuLe, m.empreinte)
              from MessageDInterfaceJpa m
            """;

    /** Le statut courant du message {@code m} : celui de son traitement de rang le plus haut, doublons exclus. */
    String STATUT_COURANT = """
            (select t.statut from TraitementDeMessageJpa t where t.messageId = m.identifiant
                and t.rang = (select max(u.rang) from TraitementDeMessageJpa u where u.messageId = m.identifiant
                                 and u.statut <> 'DOUBLON'))
            """;

    /** Un message lu, avant ses traitements. */
    record MessageLu(UUID identifiant, String etablissement, String flux, String direction, String source,
                     String type, String identifiantDeMessage, String version, Instant dateDuMessage, Instant recuLe,
                     String empreinte) {

        MessageDInterface versDomaine(List<MessageDInterface.Traitement> traitements) {
            return new MessageDInterface(identifiant, new IdentifiantEtablissement(etablissement), flux,
                    DirectionDeMessage.valueOf(direction), new MessageDInterface.Provenance(source, type,
                    identifiantDeMessage, version, Optional.ofNullable(dateDuMessage)), recuLe, empreinte,
                    traitements);
        }
    }

    /** Ce qu'on cherche au journal; le flux et le statut sont vides pour tous. */
    record Filtre(String etablissement, Instant du, Instant au, String flux, String statut) {
    }

    /**
     * Le bilan d'un flux tel que la base le compte : volumes par statut courant, doublons, traitements retenus (hors
     * doublons), et, sur les messages datés reçus après leur date, leur nombre, la somme et le maximum des délais en
     * nanosecondes; le dernier reçu.
     */
    record BilanLu(String flux, String direction, long recus, long traites, long enErreur, long rejetes,
                   long doublons, long retenus, long dates, BigDecimal sommeDesDelais, Long delaiMaximal,
                   Instant dernier) {
    }

    boolean existsByEtablissementAndFluxAndSourceAndIdentifiantDeMessage(String etablissement, String flux,
                                                                         String source, String identifiantDeMessage);

    /**
     * Consigne le message et son contenu chiffré, sauf si sa provenance est déjà au journal : le premier reçu fait foi.
     * Une provenance connue est lue, pas réinsérée (aucune ligne {@code ERROR} au journal de SQL Server); seules deux
     * réceptions simultanées passent la lecture ensemble, et {@link #inserer} les départage.
     *
     * @return 1 si le message est consigné, 0 si sa provenance l'était déjà
     */
    default int consigner(MessageDInterface message, byte[] contenu) {
        MessageDInterface.Provenance provenance = message.provenance();
        return existsByEtablissementAndFluxAndSourceAndIdentifiantDeMessage(message.etablissement().code(),
                message.flux(), provenance.source(), provenance.identifiantDeMessage()) ? 0 : inserer(message, contenu);
    }

    /**
     * Insère le message, sauf si une réception simultanée vient d'en consigner la provenance ({@code on conflict do
     * nothing} sur PostgreSQL; refus de l'unicité compté zéro sur SQL Server).
     *
     * @return 1 si le message est inséré, 0 s'il l'était déjà
     */
    @Modifying
    @Query("""
            insert into MessageDInterfaceJpa (identifiant, etablissement, flux, direction, source, typeDeMessage,
                                              identifiantDeMessage, version, dateDuMessage, recuLe, empreinte, contenu)
            values (:#{#message.identifiant()}, :#{#message.etablissement().code()}, :#{#message.flux()},
                    :#{#message.direction().name()}, :#{#message.provenance().source()},
                    :#{#message.provenance().type()}, :#{#message.provenance().identifiantDeMessage()},
                    :#{#message.provenance().version()}, :#{#message.provenance().dateDuMessage().orElse(null)},
                    :#{#message.recuLe()}, :#{#message.empreinte()}, :contenu)
            on conflict do nothing
            """)
    int inserer(@Param("message") MessageDInterface message, @Param("contenu") byte[] contenu);

    @Query(COLONNES + """
             where m.etablissement = :etablissement and m.flux = :flux and m.source = :source
               and m.identifiantDeMessage = :identifiantDeMessage
            """)
    Optional<MessageLu> parProvenance(@Param("etablissement") String etablissement, @Param("flux") String flux,
                                      @Param("source") String source,
                                      @Param("identifiantDeMessage") String identifiantDeMessage);

    @Query(COLONNES + " where m.etablissement = :etablissement and m.identifiant = :identifiant")
    Optional<MessageLu> parIdentifiant(@Param("etablissement") String etablissement,
                                       @Param("identifiant") UUID identifiant);

    @Query("select m.contenu from MessageDInterfaceJpa m where m.etablissement = :etablissement "
            + "and m.identifiant = :identifiant")
    Optional<byte[]> contenu(@Param("etablissement") String etablissement, @Param("identifiant") UUID identifiant);

    /**
     * Les messages reçus dans la période, du plus récent au plus ancien; deux réceptions au même instant se départagent
     * par la forme textuelle de l'identifiant, dont l'ordre est le même sur les deux SGBD.
     */
    @Query(COLONNES + """
             where m.etablissement = :#{#filtre.etablissement()}
               and m.recuLe >= :#{#filtre.du()} and m.recuLe <= :#{#filtre.au()}
               and (:#{#filtre.flux()} = '' or m.flux = :#{#filtre.flux()})
               and (:#{#filtre.statut()} = '' or
            """ + STATUT_COURANT + """
                    = :#{#filtre.statut()})
             order by m.recuLe desc, cast(m.identifiant as String)
            """)
    List<MessageLu> rechercher(@Param("filtre") Filtre filtre, Limit limite);

    /** Le bilan de chaque flux reçu dans la période, dans un ordre quelconque : l'appelant les range. */
    @Query("""
            with courant as (
                select m.flux as flux, m.direction as direction, m.recuLe as recuLe, m.dateDuMessage as dateDuMessage,
            """ + STATUT_COURANT + """
                       as statut,
                       (select count(t) from TraitementDeMessageJpa t where t.messageId = m.identifiant
                           and t.statut = 'DOUBLON') as doublons,
                       (select count(t) from TraitementDeMessageJpa t where t.messageId = m.identifiant
                           and t.statut <> 'DOUBLON') as retenus
                  from MessageDInterfaceJpa m
                 where m.etablissement = :etablissement and m.recuLe >= :du and m.recuLe <= :au)
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.MessagesDInterfaceRepository$BilanLu(
                   c.flux, min(c.direction), count(*),
                   count(*) filter (where c.statut = 'TRAITE'),
                   count(*) filter (where c.statut = 'EN_ERREUR'),
                   count(*) filter (where c.statut = 'REJETE'),
                   sum(c.doublons), sum(c.retenus),
                   count(*) filter (where c.dateDuMessage is not null and c.recuLe >= c.dateDuMessage),
                   sum(cast(((c.recuLe - c.dateDuMessage) by nanosecond) as BigDecimal))
                       filter (where c.dateDuMessage is not null and c.recuLe >= c.dateDuMessage),
                   max((c.recuLe - c.dateDuMessage) by nanosecond)
                       filter (where c.dateDuMessage is not null and c.recuLe >= c.dateDuMessage),
                   max(c.recuLe))
              from courant c
             group by c.flux
            """)
    List<BilanLu> bilan(@Param("etablissement") String etablissement, @Param("du") Instant du,
                        @Param("au") Instant au);
}
