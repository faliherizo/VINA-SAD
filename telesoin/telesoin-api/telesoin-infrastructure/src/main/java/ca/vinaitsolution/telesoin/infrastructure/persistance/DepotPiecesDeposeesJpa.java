package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPiecesDeposees;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pièces déposées par les partenaires et décisions (critère 8.4; ADR-0089, Liquibase 129; ADR-0229), en ajout seul :
 * une seconde décision sur la même pièce est refusée par la clé primaire de la base.
 */
@Repository
public class DepotPiecesDeposeesJpa implements DepotPiecesDeposees {

    private final PiecesDeposeesRepository pieces;
    private final DecisionsSurPiecesDeposeesRepository decisions;

    public DepotPiecesDeposeesJpa(PiecesDeposeesRepository pieces, DecisionsSurPiecesDeposeesRepository decisions) {
        this.pieces = pieces;
        this.decisions = decisions;
    }

    @Override
    @Transactional
    public void ajouter(PieceDeposeeParLePartenaire depot) {
        pieces.saveAndFlush(PieceDeposeeJpa.de(depot));
    }

    @Override
    @Transactional
    public void decider(PieceDeposeeParLePartenaire decide) {
        decisions.saveAndFlush(DecisionSurPieceDeposeeJpa.de(decide));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PieceDeposeeParLePartenaire> depot(ContexteAutorisation contexte, UUID identifiant) {
        return pieces.depot(contexte.etablissement().code(), identifiant).stream().findFirst()
                .map(lue -> lue.piece().versDomaine(lue.decision()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PieceDeposeeParLePartenaire> desMandats(ContexteAutorisation contexte, Collection<UUID> mandats) {
        if (mandats.isEmpty()) {
            return List.of();
        }
        return pieces.desMandats(contexte.etablissement().code(), mandats).stream()
                .map(lue -> lue.piece().versDomaine(lue.decision())).toList();
    }
}
