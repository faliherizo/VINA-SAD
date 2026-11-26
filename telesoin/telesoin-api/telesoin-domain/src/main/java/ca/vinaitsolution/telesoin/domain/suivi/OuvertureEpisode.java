package ca.vinaitsolution.telesoin.domain.suivi;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Données d'ouverture d'un épisode de suivi : usager, établissement, protocole et équipe. */
public record OuvertureEpisode(
        IdentifiantUsager usager,
        IdentifiantEtablissement etablissement,
        String codeProtocole,
        int numeroVersionProtocole,
        IdentifiantEquipe equipeResponsable) {

    public OuvertureEpisode {
        if (usager == null || etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.suivi.episode-suivi-porte-toujours-son-usager-son",
                    "Un épisode de suivi porte toujours son usager et son établissement.");
        }
        if (codeProtocole == null || codeProtocole.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.suivi.episode-suivi-toujours-rattache-protocole",
                    "Un épisode de suivi est toujours rattaché à un protocole.");
        }
        if (numeroVersionProtocole < 1) {
            throw new RegleMetierViolee("refus.domaine.suivi.version-protocole-rattachee-episode-obligatoire",
                    "La version du protocole rattachée à l'épisode est obligatoire.");
        }
    }
}
