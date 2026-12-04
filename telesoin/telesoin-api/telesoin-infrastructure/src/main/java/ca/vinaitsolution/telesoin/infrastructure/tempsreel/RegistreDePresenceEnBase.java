package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import ca.vinaitsolution.telesoin.domain.communication.RegistreDePresence;
import java.time.Duration;
import java.util.List;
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
 * plus longtemps que cette validité, et ses lignes sont ensuite effacées par n'importe quelle autre. Les
 * instants sont ceux de la base, seule horloge commune à toutes les instances.
 *
 * <p>Le compte par connexion, et non un drapeau par personne, garde la règle du registre en mémoire : la même
 * personne ouvre deux onglets, sur deux instances peut-être; en fermer un ne la rend pas absente.
 */
public class RegistreDePresenceEnBase implements RegistreDePresence {

    private static final String OUVRIR = "insert into presence_temps_reel (instance, session_stomp, utilisateur) "
            + "values (?, ?, ?) on conflict (instance, session_stomp) do update set utilisateur = excluded.utilisateur, "
            + "renouvelee_a = now()";
    private static final String FERMER = "delete from presence_temps_reel where instance = ? and session_stomp = ?";
    private static final String EN_LIGNE = "select exists (select 1 from presence_temps_reel where utilisateur = ? "
            + "and renouvelee_a > now() - make_interval(secs => ?))";
    private static final String TOUS_EN_LIGNE = "select distinct utilisateur from presence_temps_reel "
            + "where renouvelee_a > now() - make_interval(secs => ?)";
    private static final String RENOUVELER = "update presence_temps_reel set renouvelee_a = now() where instance = ?";
    private static final String OUBLIER_LES_PERIMEES =
            "delete from presence_temps_reel where renouvelee_a <= now() - make_interval(secs => ?)";
    private static final String OUBLIER_L_INSTANCE = "delete from presence_temps_reel where instance = ?";

    private final JdbcTemplate base;
    private final String instance;
    private final long validiteEnSecondes;

    /**
     * @param instance identifiant de cette instance, tiré à son démarrage : deux instances n'en partagent jamais
     * @param validite durée au-delà de laquelle une connexion non renouvelée ne compte plus; plus longue que
     *                 l'intervalle de renouvellement, pour qu'un renouvellement en retard n'éteigne personne
     */
    public RegistreDePresenceEnBase(JdbcTemplate base, String instance, Duration validite) {
        this.base = Objects.requireNonNull(base);
        if (instance == null || instance.isBlank()) {
            throw new IllegalArgumentException("identifiant d'instance requis");
        }
        if (validite == null || validite.toSeconds() < 1) {
            throw new IllegalArgumentException("validité d'au moins une seconde requise");
        }
        this.instance = instance;
        this.validiteEnSecondes = validite.toSeconds();
    }

    @EventListener
    public void surConnexion(SessionConnectedEvent evenement) {
        ConnexionTempsReel.de(evenement.getMessage()).ifPresent(connexion ->
                base.update(OUVRIR, instance, connexion.session(), connexion.utilisateur()));
    }

    @EventListener
    public void surDeconnexion(SessionDisconnectEvent evenement) {
        ConnexionTempsReel.de(evenement.getMessage()).ifPresent(connexion ->
                base.update(FERMER, instance, connexion.session()));
    }

    @Override
    public boolean estEnLigne(String identifiantUtilisateur) {
        if (identifiantUtilisateur == null) {
            return false;
        }
        return Boolean.TRUE.equals(base.queryForObject(EN_LIGNE, Boolean.class, identifiantUtilisateur,
                validiteEnSecondes));
    }

    @Override
    public Set<String> enLigne() {
        List<String> utilisateurs = base.queryForList(TOUS_EN_LIGNE, String.class, validiteEnSecondes);
        return Set.copyOf(utilisateurs);
    }

    /**
     * Renouvelle les connexions de cette instance, et efface celles qu'aucune instance ne renouvelle plus.
     *
     * <p>Chaque instance doit renouveler les siennes : cette tâche ne se prend donc pas sous verrou. L'effacement
     * des lignes périmées, idempotent, peut être fait par plusieurs instances à la fois sans dommage.
     */
    public void renouveler() {
        base.update(RENOUVELER, instance);
        base.update(OUBLIER_LES_PERIMEES, validiteEnSecondes);
    }

    /** À l'arrêt ordonné de l'instance : ses connexions se ferment avec elle, sans attendre leur validité. */
    public void oublierCetteInstance() {
        base.update(OUBLIER_L_INSTANCE, instance);
    }
}
