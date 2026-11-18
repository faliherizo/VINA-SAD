package ca.vinaitsolution.telesoin.domain.suivi;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port de persistance des épisodes de suivi. */
public interface DepotEpisodesSuivi {

    void enregistrer(EpisodeSuivi episode);

    Optional<EpisodeSuivi> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /**
     * Épisode actif ou suspendu de l'usager, s'il en existe un — l'invariante en interdit deux.
     *
     * <p>Sans contexte d'autorisation : réservé aux traitements automatisés d'ingestion, qui
     * découvrent l'établissement à partir de l'épisode lui-même.
     */
    Optional<EpisodeSuivi> episodeOuvert(IdentifiantUsager usager);

    /** Même lecture, cloisonnée par l'établissement du contexte — voie des cas d'utilisation interactifs. */
    Optional<EpisodeSuivi> episodeOuvertDe(ContexteAutorisation contexte, IdentifiantUsager usager);

    /**
     * Cohorte de l'établissement, filtrée et paginée.
     *
     * <p>Paginée et non bornée par une simple limite : la cohorte cible du projet compte quatre
     * cents usagers, et l'intervenant doit pouvoir la parcourir sans que le serveur ne charge tout
     * en mémoire ni que le navigateur ne rende quatre cents lignes d'un coup. La portée est
     * appliquée dans la même requête, sur l'équipe responsable de l'épisode.
     */
    Page<EpisodeSuivi> cohorte(ContexteAutorisation contexte, CritereCohorte criteres,
                               PorteeDeLecture portee, Pagination pagination);

    /** Compteurs de volumétrie exigés en temps réel par la section 12 de l'avis. */
    long compterUsagersUniques(ContexteAutorisation contexte);

    long compterSuivisDansLEtat(ContexteAutorisation contexte, EtatSuivi etat);
}
