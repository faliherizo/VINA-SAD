package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import org.springframework.messaging.simp.config.MessageBrokerRegistry;

/**
 * Le courtier en mémoire de Spring : il ne remet qu'aux connexions de sa propre instance. Il suffit à un poste seul
 * ou à une instance unique; derrière un répartiteur, deux participants servis par deux instances ne se verraient pas
 * — d'où le relais vers un courtier externe (ADR-0131).
 */
public final class CourtierEnMemoire implements CourtierDesDiffusions {

    @Override
    public void configurer(MessageBrokerRegistry registre) {
        registre.enableSimpleBroker(PREFIXE_DIFFUSION, PREFIXE_FILE);
    }
}
