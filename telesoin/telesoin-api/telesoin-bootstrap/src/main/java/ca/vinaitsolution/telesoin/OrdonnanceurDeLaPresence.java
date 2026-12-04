package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.domain.communication.RegistreDePresence;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.RegistreDePresenceEnBase;
import jakarta.annotation.PreDestroy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Renouvelle la présence partagée de cette instance (Devis 17.5, ADR-0191).
 *
 * <p><strong>Sans verrou</strong>, à la différence des autres tâches planifiées : chaque instance doit renouveler
 * ses propres connexions; une seule le faisant, les autres verraient leurs personnes disparaître passé la validité.
 * Sans effet quand la présence est tenue en mémoire (une instance seule).
 */
@Component
public class OrdonnanceurDeLaPresence {

    private final RegistreDePresence registre;

    public OrdonnanceurDeLaPresence(RegistreDePresence registre) {
        this.registre = registre;
    }

    @Scheduled(initialDelayString = "${telesoin.tempsreel.presence.renouvellement-ms:20000}",
            fixedDelayString = "${telesoin.tempsreel.presence.renouvellement-ms:20000}")
    public void renouveler() {
        if (registre instanceof RegistreDePresenceEnBase partagee) {
            partagee.renouveler();
        }
    }

    /** À l'arrêt ordonné, les connexions de cette instance ne survivent pas à leur validité. */
    @PreDestroy
    public void oublierCetteInstance() {
        if (registre instanceof RegistreDePresenceEnBase partagee) {
            partagee.oublierCetteInstance();
        }
    }
}
