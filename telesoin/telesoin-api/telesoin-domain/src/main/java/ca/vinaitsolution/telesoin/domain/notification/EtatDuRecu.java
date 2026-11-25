package ca.vinaitsolution.telesoin.domain.notification;

/**
 * Ce que la passerelle dit d'un reçu (critère 6.5, ADR-0109) : le message a été remis au service de l'appareil
 * (APNs, FCM), ou il a été refusé, avec l'erreur de la passerelle. Un reçu pas encore prêt n'a pas d'état.
 */
public sealed interface EtatDuRecu {

    /** Remis au service de notifications de l'appareil. */
    record Remis() implements EtatDuRecu {
    }

    /**
     * Refusé par la passerelle ou par le service de l'appareil.
     *
     * @param erreur le code d'erreur de la passerelle, p. ex. {@code DeviceNotRegistered}
     */
    record Refuse(String erreur) implements EtatDuRecu {

        /** L'erreur qui dit l'appareil inconnu : l'application a été désinstallée, ou le jeton a changé. */
        public static final String APPAREIL_INCONNU = "DeviceNotRegistered";

        public Refuse {
            erreur = erreur == null || erreur.isBlank() ? "ErreurNonPrecisee" : erreur.strip();
        }

        public boolean appareilInconnu() {
            return APPAREIL_INCONNU.equals(erreur);
        }
    }
}
