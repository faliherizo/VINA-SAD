package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.UUID;

/**
 * L'épisode de suivi dont on déclare le type, tel que la facturation le connaît : son identifiant, son établissement et
 * son premier jour, dans le calendrier de l'établissement (US-630, ADR-0250).
 */
public record EpisodeAClasser(UUID episode, IdentifiantEtablissement etablissement, LocalDate debut) {

    public EpisodeAClasser {
        if (episode == null || etablissement == null || debut == null) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.episode-a-classer-complet",
                    "L'épisode à classer porte son identifiant, son établissement et son premier jour.");
        }
    }
}
