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
            throw new RegleMetierViolee("Un épisode de suivi porte toujours son usager et son établissement.");
        }
        if (codeProtocole == null || codeProtocole.isBlank()) {
            throw new RegleMetierViolee("Un épisode de suivi est toujours rattaché à un protocole.");
        }
        if (numeroVersionProtocole < 1) {
            throw new RegleMetierViolee("La version du protocole rattachée à l'épisode est obligatoire.");
        }
    }
}
