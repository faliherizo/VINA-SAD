package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.application.usager.SuivisDesFiches;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.SuiviDeLaFiche;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Le suivi d'une fiche tel que le compte de l'usager le lit (US-645) : un épisode ouvert, sinon la clôture du dernier,
 * dans l'établissement du contexte. Rien d'autre de l'épisode ne sort d'ici.
 */
@Repository
public class SuivisDesFichesJpa implements SuivisDesFiches {

    private final Repositories.EpisodeSuiviRepository episodes;

    public SuivisDesFichesJpa(Repositories.EpisodeSuiviRepository episodes) {
        this.episodes = episodes;
    }

    @Override
    @Transactional(readOnly = true)
    public SuiviDeLaFiche suiviDe(ContexteAutorisation contexte, IdentifiantUsager usager) {
        String etablissement = contexte.etablissement().code();
        if (episodes.episodeOuvertDe(usager.valeur(), etablissement).isPresent()) {
            return new SuiviDeLaFiche(true, Optional.empty());
        }
        return new SuiviDeLaFiche(false, episodes
                .findFirstByUsagerIdAndEtablissementAndClotureAIsNotNullOrderByClotureADescIdAsc(usager.valeur(),
                        etablissement)
                .map(episode -> new SuiviDeLaFiche.Cloture(episode.getId(), episode.getClotureA())));
    }
}
