package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import ca.vinaitsolution.telesoin.domain.communication.RegistreDePresence;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Sgbd;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.SqlParSgbd;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * Présence partagée entre les instances de l'API (Devis 17.5, ADR-0191) : une ligne par connexion temps réel
 * ouverte, dans une table que toutes les instances lisent.
 *
 * <p>Chaque instance écrit les connexions qu'elle tient et les <strong>renouvelle</strong> à intervalle
 * régulier ({@link #renouveler()}). Une connexion ne compte que si elle a été renouvelée depuis moins que la
 * validité : l'instance arrêtée sans prévenir — panne, bascule de zone — ne laisse donc personne « en ligne »
 * plus longtemps que cette validité, et ses lignes sont ensuite effacées par n'importe quelle autre.
 *
 * <p>Les instants sont ceux de l'horloge injectée (ADR-0224), et non plus le {@code now()} de PostgreSQL : le SQL reste
 * commun aux SGBD, et la validité s'éprouve sans attendre. Les horloges des instances sont tenues à l'heure par NTP;
 * leur écart, de l'ordre de la milliseconde, est sans commune mesure avec la validité (une minute).
 *
 * <p>Le compte par connexion, et non un drapeau par personne, garde la règle du registre en mémoire : la même
 * personne ouvre deux onglets, sur deux instances peut-être; en fermer un ne la rend pas absente.
 *
 * <p>L'ouverture est un upsert, seule instruction qui diverge (ADR-0213) : {@code on conflict} sur PostgreSQL,
 * {@code merge … with (holdlock)} sur SQL Server — sans le verrou, deux ouvertures simultanées de la même connexion
 * passeraient toutes deux la branche « absente » et la seconde heurterait la clé primaire.
 */
public class RegistreDePresenceEnBase implements RegistreDePresence {

    private static final SqlParSgbd OUVRIR = SqlParSgbd.selon("ouvrir une connexion temps réel", Map.of(
            Sgbd.POSTGRESQL, """
                    insert into presence_temps_reel (instance, session_stomp, utilisateur, renouvelee_a)
                    values (?, ?, ?, ?)
                    on conflict (instance, session_stomp) do update set utilisateur = excluded.utilisateur,
                       renouvelee_a = excluded.renouvelee_a
                    """,
            Sgbd.SQL_SERVER, """
                    merge presence_temps_reel with (holdlock) as cible
                    using (select ? as instance, ? as session_stomp, ? as utilisateur, ? as renouvelee_a) as source
                       on cible.instance = source.instance and cible.session_stomp = source.session_stomp
                    when matched then update set utilisateur = source.utilisateur, renouvelee_a = source.renouvelee_a
                    when not matched then insert (instance, session_stomp, utilisateur, renouvelee_a)
                         values (source.instance, source.session_stomp, source.utilisateur, source.renouvelee_a);
                    """));
    private static final SqlParSgbd FERMER = SqlParSgbd.commune("fermer une connexion temps réel",
            "delete from presence_temps_reel where instance = ? and session_stomp = ?");
    private static final SqlParSgbd EN_LIGNE = SqlParSgbd.commune("une personne est-elle en ligne",
            "select case when exists (select 1 from presence_temps_reel where utilisateur = ? and renouvelee_a > ?) "
                    + "then 1 else 0 end");
    private static final SqlParSgbd TOUS_EN_LIGNE = SqlParSgbd.commune("les personnes en ligne",
            "select distinct utilisateur from presence_temps_reel where renouvelee_a > ?");
    private static final SqlParSgbd RENOUVELER = SqlParSgbd.commune("renouveler les connexions d'une instance",
            "update presence_temps_reel set renouvelee_a = ? where instance = ?");
    private static final SqlParSgbd OUBLIER_LES_PERIMEES = SqlParSgbd.commune("oublier les connexions périmées",
            "delete from presence_temps_reel where renouvelee_a <= ?");
    private static final SqlParSgbd OUBLIER_L_INSTANCE = SqlParSgbd.commune("oublier les connexions d'une instance",
            "delete from presence_temps_reel where instance = ?");

    private final JdbcTemplate base;
    private final DialecteSql dialecte;
    private final Clock horloge;
    private final Reglage reglage;

    /**
     * Réglage d'une instance.
     *
     * @param instance identifiant de cette instance, tiré à son démarrage : deux instances n'en partagent jamais
     * @param validite durée au-delà de laquelle une connexion non renouvelée ne compte plus; plus longue que
     *                 l'intervalle de renouvellement, pour qu'un renouvellement en retard n'éteigne personne
     */
    public record Reglage(String instance, Duration validite) {

        public Reglage {
            if (instance == null || instance.isBlank()) {
                throw new IllegalArgumentException("identifiant d'instance requis");
            }
            if (validite == null || validite.toSeconds() < 1) {
                throw new IllegalArgumentException("validité d'au moins une seconde requise");
            }
        }
    }

    public RegistreDePresenceEnBase(JdbcTemplate base, DialecteSql dialecte, Clock horloge, Reglage reglage) {
        this.base = Objects.requireNonNull(base);
        this.dialecte = Objects.requireNonNull(dialecte);
        this.horloge = Objects.requireNonNull(horloge);
        this.reglage = Objects.requireNonNull(reglage);
    }

    @EventListener
    public void surConnexion(SessionConnectedEvent evenement) {
        ConnexionTempsReel.de(evenement.getMessage()).ifPresent(connexion -> base.update(dialecte.instruction(OUVRIR),
                reglage.instance(), connexion.session(), connexion.utilisateur(), maintenant()));
    }

    @EventListener
    public void surDeconnexion(SessionDisconnectEvent evenement) {
        ConnexionTempsReel.de(evenement.getMessage()).ifPresent(connexion ->
                base.update(dialecte.instruction(FERMER), reglage.instance(), connexion.session()));
    }

    @Override
    public boolean estEnLigne(String identifiantUtilisateur) {
        if (identifiantUtilisateur == null) {
            return false;
        }
        Integer present = base.queryForObject(dialecte.instruction(EN_LIGNE), Integer.class, identifiantUtilisateur,
                seuil());
        return Integer.valueOf(1).equals(present);
    }

    @Override
    public Set<String> enLigne() {
        List<String> utilisateurs = base.queryForList(dialecte.instruction(TOUS_EN_LIGNE), String.class, seuil());
        return Set.copyOf(utilisateurs);
    }

    /**
     * Renouvelle les connexions de cette instance, et efface celles qu'aucune instance ne renouvelle plus.
     *
     * <p>Chaque instance doit renouveler les siennes : cette tâche ne se prend donc pas sous verrou. L'effacement
     * des lignes périmées, idempotent, peut être fait par plusieurs instances à la fois sans dommage.
     */
    public void renouveler() {
        base.update(dialecte.instruction(RENOUVELER), maintenant(), reglage.instance());
        base.update(dialecte.instruction(OUBLIER_LES_PERIMEES), seuil());
    }

    /** À l'arrêt ordonné de l'instance : ses connexions se ferment avec elle, sans attendre leur validité. */
    public void oublierCetteInstance() {
        base.update(dialecte.instruction(OUBLIER_L_INSTANCE), reglage.instance());
    }

    /** À la microseconde, précision commune des deux colonnes d'instant (timestamptz, datetimeoffset(6)). */
    private OffsetDateTime maintenant() {
        return horloge.instant().truncatedTo(ChronoUnit.MICROS).atOffset(ZoneOffset.UTC);
    }

    /** Instant avant lequel un renouvellement ne compte plus. */
    private OffsetDateTime seuil() {
        return maintenant().minus(reglage.validite());
    }
}
