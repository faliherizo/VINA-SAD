package ca.vinaitsolution.telesoin.domain.interpretation;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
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
     * Les synthèses de l'usager, page par page, de la plus anciennement rédigée à la plus récente — identifiant en second critère, pour un ordre total :
     * l'export du dossier les lit toutes, sans plafond et sans les tenir toutes dans une seule requête (ADR-0130).
     */
    List<SyntheseClinique> duDossierParPage(ContexteAutorisation contexte, IdentifiantUsager usager, Pagination pagination);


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
