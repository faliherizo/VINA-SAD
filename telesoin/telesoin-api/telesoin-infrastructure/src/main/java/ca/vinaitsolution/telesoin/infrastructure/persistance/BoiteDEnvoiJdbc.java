package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.notification.BoiteDEnvoi;
import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.EnvoiDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.NotificationsRecues;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.TentativeDeLivraison;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Boîte d'envoi des notifications et journal des livraisons (ADR-0095, Liquibase 136); les reçus qu'une passerelle
 * laisse à relire s'inscrivent avec la consignation de l'envoi accepté (ADR-0109, Liquibase 148). Le dépôt est idempotent par
 * la contrainte d'unicité (établissement, clé, canal). Un seul relais passe à la fois, sous le verrou des tâches
 * planifiées (ADR-0049) : deux instances ne livrent pas le même envoi.
 */
@Repository
public class BoiteDEnvoiJdbc implements BoiteDEnvoi, NotificationsRecues {

    private static final String COLONNES = "select identifiant, etablissement, destinataire, sujet, canal, "
            + "cle_d_idempotence, cree_le, etat, tentatives, prochaine_tentative from envoi_de_notification ";

    private final NamedParameterJdbcTemplate jdbc;

    public BoiteDEnvoiJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }

    @Override
    @Transactional
    public int deposer(List<EnvoiDeNotification> envois) {
        int ajoutes = 0;
        for (EnvoiDeNotification envoi : envois) {
            NotificationPoussee notification = envoi.notification();
            ajoutes += jdbc.update("insert into envoi_de_notification (identifiant, etablissement, destinataire, "
                    + "sujet, canal, cle_d_idempotence, cree_le, etat, tentatives, prochaine_tentative) values (:id, "
                    + ":etab, :destinataire, :sujet, :canal, :cle, :cree, :etat, :tentatives, :prochaine) "
                    + "on conflict (etablissement, cle_d_idempotence, canal) do nothing",
                    new MapSqlParameterSource("id", notification.identifiant())
                            .addValue("etab", notification.etablissement().code())
                            .addValue("destinataire", notification.destinataire())
                            .addValue("sujet", notification.sujet().name()).addValue("canal", notification.canal().name())
                            .addValue("cle", notification.cleDIdempotence()).addValue("cree", utc(notification.creeeLe()))
                            .addValue("etat", envoi.etat().name()).addValue("tentatives", envoi.tentatives())
                            .addValue("prochaine", utc(envoi.prochaineTentative())));
        }
        return ajoutes;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EnvoiDeNotification> dus(Instant maintenant, int limite) {
        return jdbc.query(COLONNES + "where etat = 'EN_ATTENTE' and prochaine_tentative <= :maintenant "
                        + "order by prochaine_tentative, cree_le, identifiant limit :limite",
                new MapSqlParameterSource("maintenant", utc(maintenant)).addValue("limite", limite),
                BoiteDEnvoiJdbc::envoi);
    }

    @Override
    @Transactional
    public void consigner(EnvoiDeNotification.Consignation consignation) {
        EnvoiDeNotification envoi = consignation.envoi();
        TentativeDeLivraison tentative = consignation.tentative();
        String etablissement = envoi.notification().etablissement().code();
        jdbc.update("update envoi_de_notification set etat = :etat, tentatives = :tentatives, prochaine_tentative = "
                + ":prochaine where identifiant = :id and etablissement = :etab", new MapSqlParameterSource("etat",
                envoi.etat().name()).addValue("tentatives", envoi.tentatives())
                .addValue("prochaine", utc(envoi.prochaineTentative()))
                .addValue("id", envoi.notification().identifiant()).addValue("etab", etablissement));
        jdbc.update("insert into livraison_de_notification (envoi_id, etablissement, numero, le, issue, detail) values "
                + "(:id, :etab, :numero, :le, :issue, :detail)", new MapSqlParameterSource("id", tentative.envoi())
                .addValue("etab", etablissement).addValue("numero", tentative.numero())
                .addValue("le", utc(tentative.le())).addValue("issue", tentative.issue().name())
                .addValue("detail", tronquer(tentative.detail())));
        consignation.recus().forEach(recu -> jdbc.update("insert into recu_a_relire (etablissement, ticket, envoi_id, "
                + "jeton, accepte_le) values (:etab, :ticket, :id, :jeton, :accepte) on conflict do nothing",
                new MapSqlParameterSource("etab", etablissement).addValue("ticket", recu.ticket())
                        .addValue("id", recu.envoi()).addValue("jeton", recu.jeton())
                        .addValue("accepte", utc(recu.accepteLe()))));
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationPoussee> livrees(ContexteAutorisation contexte, String destinataire, Canal canal,
                                             Instant depuis) {
        return jdbc.query(COLONNES + "where etablissement = :etab and destinataire = :destinataire and canal = :canal "
                        + "and etat = 'LIVREE' and cree_le >= :depuis order by cree_le desc, identifiant",
                new MapSqlParameterSource("etab", contexte.etablissement().code())
                        .addValue("destinataire", destinataire).addValue("canal", canal.name())
                        .addValue("depuis", utc(depuis)), BoiteDEnvoiJdbc::envoi)
                .stream().map(EnvoiDeNotification::notification).toList();
    }

    /** Le journal le dit en 500 caractères au plus : une réponse de passerelle plus longue est tronquée. */
    static String tronquer(String detail) {
        return detail.length() <= 500 ? detail : detail.substring(0, 500);
    }

    private static EnvoiDeNotification envoi(ResultSet ligne, int rang) throws SQLException {
        NotificationPoussee notification = new NotificationPoussee(ligne.getObject("identifiant", UUID.class),
                new IdentifiantEtablissement(ligne.getString("etablissement")), ligne.getString("destinataire"),
                SujetDeNotification.valueOf(ligne.getString("sujet")), Canal.valueOf(ligne.getString("canal")),
                ligne.getString("cle_d_idempotence"), instant(ligne, "cree_le"));
        return new EnvoiDeNotification(notification, EnvoiDeNotification.Etat.valueOf(ligne.getString("etat")),
                ligne.getInt("tentatives"), instant(ligne, "prochaine_tentative"));
    }
}
