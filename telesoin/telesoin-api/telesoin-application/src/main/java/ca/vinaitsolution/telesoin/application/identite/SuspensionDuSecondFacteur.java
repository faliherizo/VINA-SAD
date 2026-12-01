package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Suspension temporaire du second facteur imposé (devis 18.5), décidée par l'exploitation quand l'enrôlement est
 * empêché — un défaut de l'écran d'inscription, un appareil inutilisable — et qu'il faut pourtant entrer.
 *
 * <p>Toujours <strong>datée</strong> et <strong>courte</strong> : passée son échéance, elle ne suspend plus rien, sans
 * geste de personne, et l'obligation revient d'elle-même. Une suspension sans échéance serait un retrait du second
 * facteur qui ne dit pas son nom.
 *
 * @param jusqua instant où l'obligation revient; vide : aucune suspension
 */
public record SuspensionDuSecondFacteur(Optional<Instant> jusqua) {

    /** Au-delà de deux semaines, ce n'est plus une suspension mais une politique : elle se décide autrement. */
    public static final Duration DUREE_MAXIMALE = Duration.ofDays(14);

    public static final SuspensionDuSecondFacteur AUCUNE = new SuspensionDuSecondFacteur(Optional.empty());

    public SuspensionDuSecondFacteur {
        jusqua = jusqua == null ? Optional.empty() : jusqua;
    }

    /**
     * La suspension que l'exploitation demande, vérifiée à l'instant où elle est lue.
     *
     * @throws RegleMetierViolee si l'échéance dépasse {@link #DUREE_MAXIMALE} : la plateforme refuse alors de
     *                           démarrer plutôt que d'ouvrir durablement les comptes privilégiés au mot de passe seul
     */
    public static SuspensionDuSecondFacteur jusqua(Instant echeance, Instant maintenant) {
        if (echeance.isAfter(maintenant.plus(DUREE_MAXIMALE))) {
            throw new RegleMetierViolee("refus.application.identite.suspension-du-second-facteur-trop-longue",
                    "La suspension du second facteur dure au plus 14 jours.");
        }
        return new SuspensionDuSecondFacteur(Optional.of(echeance));
    }

    public boolean estEnCoursA(Instant maintenant) {
        return jusqua.map(maintenant::isBefore).orElse(false);
    }
}
