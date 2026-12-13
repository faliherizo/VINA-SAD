package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import ca.vinaitsolution.telesoin.domain.communication.RegistreDePresence;
import ca.vinaitsolution.telesoin.infrastructure.persistance.PresencesTempsReelRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Set;
import org.springframework.context.event.EventListener;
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
 * <p>Les instants sont ceux de l'horloge injectée (ADR-0224), et non plus le {@code now()} de PostgreSQL : les
 * instructions restent communes aux SGBD, et la validité s'éprouve sans attendre. Les horloges des instances sont
 * tenues à l'heure par NTP; leur écart, de l'ordre de la milliseconde, est sans commune mesure avec la validité (une minute).
 *
 * <p>Le compte par connexion, et non un drapeau par personne, garde la règle du registre en mémoire : la même
 * personne ouvre deux onglets, sur deux instances peut-être; en fermer un ne la rend pas absente.
 *
 * <p>Les instructions sont en JPQL depuis le lot US-609-h11 (ADR-0229), dans {@link PresencesTempsReelRepository} :
 * l'ouverture, autrefois un upsert rédigé par le dialecte (ADR-0226), reprend la connexion si elle existe, sinon
 * l'insère — sûre sous concurrence sur les deux SGBD, sans réinsérer une connexion connue.
 */
public class RegistreDePresenceEnBase implements RegistreDePresence {

    private final PresencesTempsReelRepository presences;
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

    public RegistreDePresenceEnBase(PresencesTempsReelRepository presences, Clock horloge, Reglage reglage) {
        this.presences = Objects.requireNonNull(presences);
        this.horloge = Objects.requireNonNull(horloge);
        this.reglage = Objects.requireNonNull(reglage);
    }

    @EventListener
    public void surConnexion(SessionConnectedEvent evenement) {
        ConnexionTempsReel.de(evenement.getMessage()).ifPresent(this::ouvrir);
    }

    @EventListener
    public void surDeconnexion(SessionDisconnectEvent evenement) {
        ConnexionTempsReel.de(evenement.getMessage()).ifPresent(this::fermer);
    }

    /*
     * Reprise de la connexion si elle existe, sinon insertion; une ouverture simultanée qui l'insère d'abord la laisse
     * à reprendre.
     */
    private void ouvrir(ConnexionTempsReel connexion) {
        Instant maintenant = maintenant();
        if (presences.rouvrir(reglage.instance(), connexion.session(), connexion.utilisateur(), maintenant) == 0
                && presences.ouvrir(reglage.instance(), connexion.session(), connexion.utilisateur(), maintenant) == 0) {
            presences.rouvrir(reglage.instance(), connexion.session(), connexion.utilisateur(), maintenant);
        }
    }

    private void fermer(ConnexionTempsReel connexion) {
        presences.deleteLaConnexion(reglage.instance(), connexion.session());
    }

    @Override
    public boolean estEnLigne(String identifiantUtilisateur) {
        if (identifiantUtilisateur == null) {
            return false;
        }
        return presences.estEnLigne(identifiantUtilisateur, seuil());
    }

    @Override
    public Set<String> enLigne() {
        return Set.copyOf(presences.enLigne(seuil()));
    }

    /**
     * Renouvelle les connexions de cette instance, et efface celles qu'aucune instance ne renouvelle plus.
     *
     * <p>Chaque instance doit renouveler les siennes : cette tâche ne se prend donc pas sous verrou. L'effacement
     * des lignes périmées, idempotent, peut être fait par plusieurs instances à la fois sans dommage.
     */
    public void renouveler() {
        presences.renouveler(reglage.instance(), maintenant());
        presences.deletePerimees(seuil());
    }

    /** À l'arrêt ordonné de l'instance : ses connexions se ferment avec elle, sans attendre leur validité. */
    public void oublierCetteInstance() {
        presences.deleteDeLInstance(reglage.instance());
    }

    /** À la microseconde, précision commune des deux colonnes d'instant (timestamptz, datetimeoffset(6)). */
    private Instant maintenant() {
        return horloge.instant().truncatedTo(ChronoUnit.MICROS);
    }

    /** Instant avant lequel un renouvellement ne compte plus. */
    private Instant seuil() {
        return maintenant().minus(reglage.validite());
    }
}
