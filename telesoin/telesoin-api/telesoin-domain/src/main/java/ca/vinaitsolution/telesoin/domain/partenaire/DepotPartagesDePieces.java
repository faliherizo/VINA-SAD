package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Les pièces jointes ouvertes aux partenaires (critères 8.2 et 8.4, ADR-0080), en ajout seul. */
public interface DepotPartagesDePieces {

    void ajouter(PartageDePiece partage);

    void retirer(PartageDePiece retire);

    Optional<PartageDePiece> partage(ContexteAutorisation contexte, UUID identifiant);

    /** Les partages de ces mandats, retirés compris, du plus récent au plus ancien. */
    List<PartageDePiece> desMandats(ContexteAutorisation contexte, Collection<UUID> mandats);
}
