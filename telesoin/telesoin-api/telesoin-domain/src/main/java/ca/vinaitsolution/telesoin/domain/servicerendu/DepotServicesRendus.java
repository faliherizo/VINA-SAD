package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Port des services rendus (ADR-0043), toujours lus dans l'établissement du contexte. Tout s'y ajoute :
 * la confirmation, puis chaque correction et chaque décision; rien ne se réécrit.
 */
public interface DepotServicesRendus {

    /** Enregistre un service rendu tout juste confirmé, avec sa première version. */
    void confirmer(ServiceRendu service);

    /** Ajoute une correction à un service rendu. */
    void ajouter(ServiceRendu service, VersionDuServiceRendu correction);

    /** Ajoute la décision sur une correction. */
    void ajouter(ServiceRendu service, DecisionSurCorrection decision);

    Optional<ServiceRendu> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    Optional<ServiceRendu> deLOccurrence(ContexteAutorisation contexte, UUID occurrence);

    /** Les services rendus de ces occurrences, par occurrence. */
    Map<UUID, ServiceRendu> desOccurrences(ContexteAutorisation contexte, Collection<UUID> occurrences);

    /** Les services rendus dont une correction attend son approbation. */
    List<ServiceRendu> aCorrectionEnAttente(ContexteAutorisation contexte);

    /** Les services rendus à cet usager, toutes équipes, pour la chronologie de son dossier (ADR-0042). */
    List<ServiceRendu> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager);
}
