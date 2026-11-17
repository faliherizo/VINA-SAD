package ca.vinaitsolution.telesoin.domain.protocole;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.util.List;
import java.util.Optional;

/**
 * Port de rédaction et de publication des protocoles.
 *
 * <p>Distinct de {@link DepotProtocoles}, qui sert la lecture datée du paramétrage au moment de
 * l'évaluation des mesures. Séparer les deux évite qu'un écran de pilotage n'ouvre par inadvertance
 * un chemin d'écriture dans la voie d'ingestion, empruntée des milliers de fois par jour.
 */
public interface DepotRedactionProtocoles {

    void enregistrerBrouillon(BrouillonProtocole brouillon);

    Optional<BrouillonProtocole> brouillon(ContexteAutorisation contexte, String code);

    Page<BrouillonProtocole> brouillons(ContexteAutorisation contexte, Pagination pagination);

    void publier(VersionPubliee version);

    /** Numéro de la prochaine version — 1 si le protocole n'a jamais été publié. */
    int prochainNumeroDeVersion(ContexteAutorisation contexte, String code);

    List<VersionPubliee> versions(ContexteAutorisation contexte, String code);

    Optional<VersionPubliee> version(ContexteAutorisation contexte, String code, int numeroVersion);
}
