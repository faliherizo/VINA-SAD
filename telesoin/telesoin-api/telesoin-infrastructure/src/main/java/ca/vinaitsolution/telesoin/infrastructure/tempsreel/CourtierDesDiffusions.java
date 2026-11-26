package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import org.springframework.messaging.simp.config.MessageBrokerRegistry;

/**
 * Le courtier qui remet les diffusions temps réel ({@code /topic}, {@code /queue}) aux connexions abonnées
 * (ADR-0022, ADR-0131).
 *
 * <p>Le choix est une donnée d'exploitation : en mémoire pour une instance seule ({@link CourtierEnMemoire}), relais
 * vers un courtier STOMP externe partagé quand plusieurs instances servent ensemble
 * ({@link RelaisVersUnCourtierExterne}). Les gardes de la voie — identité de la session, autorisation des abonnements,
 * revalidation de chaque diffusion — sont indépendantes de ce choix : elles s'appliquent dans chaque instance, aux
 * connexions qu'elle sert.
 */
@FunctionalInterface
public interface CourtierDesDiffusions {

    /** Préfixe des diffusions à plusieurs destinataires. */
    String PREFIXE_DIFFUSION = "/topic";

    /** Préfixe des files individuelles, une fois résolues ({@code /user/queue/x} devient {@code /queue/x-user…}). */
    String PREFIXE_FILE = "/queue";

    void configurer(MessageBrokerRegistry registre);
}
