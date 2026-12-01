package ca.vinaitsolution.telesoin.domain.notification;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Un reçu de livraison en attente de relecture (critère 6.5, ADR-0109) : l'envoi accepté par la passerelle, le
 * ticket qu'elle a rendu pour un appareil, et l'instant de l'acceptation.
 *
 * <p>La passerelle prépare le reçu après coup et ne le garde qu'un jour : il se relit au plus tôt un quart d'heure
 * après l'acceptation, et un reçu toujours absent après un jour est consigné comme indisponible plutôt que relu
 * sans fin.
 */
public record RecuARelire(UUID envoi, IdentifiantEtablissement etablissement, RecuAttendu recu, Instant accepteLe) {

    /** Délai avant la première relecture : la passerelle recommande d'attendre que le reçu soit prêt. */
    public static final Duration DELAI_DE_RELECTURE = Duration.ofMinutes(15);

    /** Durée pendant laquelle la passerelle garde un reçu. */
    public static final Duration CONSERVATION_PAR_LA_PASSERELLE = Duration.ofHours(24);

    public RecuARelire {
        if (envoi == null || etablissement == null || recu == null || accepteLe == null) {
            throw new RegleMetierViolee("refus.domaine.notification.recu-relire-nomme-envoi-etablissement-ticket-instant",
                    "Un reçu à relire nomme son envoi, son établissement, son ticket et l'instant "
                    + "de l'acceptation.");
        }
    }

    public String ticket() {
        return recu.ticket();
    }

    public String jeton() {
        return recu.jeton();
    }

    /** Le plus tard qu'une acceptation puisse dater pour que son reçu se relise maintenant. */
    public static Instant accepteAuPlusTard(Instant maintenant) {
        return maintenant.minus(DELAI_DE_RELECTURE);
    }

    /**
     * Ce que la relecture consigne : l'état rendu par la passerelle; à défaut, rien tant que le reçu peut encore
     * venir, et « indisponible » une fois passé le délai de conservation de la passerelle.
     */
    public Optional<ReleveDuRecu> relever(Optional<EtatDuRecu> etat, Instant maintenant) {
        if (etat.isPresent()) {
            return Optional.of(ReleveDuRecu.de(this, etat.get(), maintenant));
        }
        if (accepteLe.plus(CONSERVATION_PAR_LA_PASSERELLE).isAfter(maintenant)) {
            return Optional.empty();
        }
        return Optional.of(new ReleveDuRecu(this, maintenant, ReleveDuRecu.Issue.RECU_INDISPONIBLE,
                "Reçu de la passerelle indisponible après 24 h."));
    }
}
