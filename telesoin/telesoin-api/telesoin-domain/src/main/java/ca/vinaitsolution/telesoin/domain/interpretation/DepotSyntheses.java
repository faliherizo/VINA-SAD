package ca.vinaitsolution.telesoin.domain.interpretation;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port de conservation des synthèses d'aide à l'interprétation. */
public interface DepotSyntheses {

    void enregistrer(SyntheseClinique synthese);

    /** Remplace une synthèse par sa version statuée. Le contenu rédigé demeure inchangé. */
    void statuer(SyntheseClinique synthese);

    Optional<SyntheseClinique> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /** Synthèses d'un usager, de la plus récente à la plus ancienne. */
    List<SyntheseClinique> parUsager(ContexteAutorisation contexte, IdentifiantUsager usager,
                                     int limite);

    /**
     * Synthèses en attente de revue dans l'établissement du contexte, de la plus préoccupante à la
     * moins préoccupante.
     *
     * <p>La portée (FONC-T01) est appliquée dans la même requête, sur l'équipe responsable de
     * l'épisode ouvert de l'usager : borner d'abord puis filtrer rendrait une file tronquée — dix
     * lectures demandées, deux montrées, alors que d'autres attendent dans ses équipes.
     */
    List<SyntheseClinique> enAttenteDeRevue(ContexteAutorisation contexte, PorteeDeLecture portee, int limite);
}
