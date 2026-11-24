package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Les pièces déposées par les partenaires et les décisions de l'établissement (critère 8.4, ADR-0089), en ajout seul. */
public interface DepotPiecesDeposees {

    void ajouter(PieceDeposeeParLePartenaire depot);

    /** Consigne la décision sur une pièce; le dépôt lui-même ne change pas. */
    void decider(PieceDeposeeParLePartenaire decide);

    Optional<PieceDeposeeParLePartenaire> depot(ContexteAutorisation contexte, UUID identifiant);

    /** Les dépôts de ces mandats, décidés compris, du plus récent au plus ancien. */
    List<PieceDeposeeParLePartenaire> desMandats(ContexteAutorisation contexte, Collection<UUID> mandats);
}
