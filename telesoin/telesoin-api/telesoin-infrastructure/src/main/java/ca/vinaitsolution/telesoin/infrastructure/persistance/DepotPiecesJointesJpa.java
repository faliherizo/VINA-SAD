package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.piecejointe.DepotPiecesJointes;
import ca.vinaitsolution.telesoin.domain.piecejointe.PieceJointe;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pièces jointes et leurs retraits (critère 3.7, ADR-0061, Liquibase 105; ADR-0229), en ajout seul; avec le verdict de
 * l'analyse antivirus à la réception (ADR-0094, Liquibase 135). Une pièce se lit avec son retrait, s'il en est un.
 */
@Repository
public class DepotPiecesJointesJpa implements DepotPiecesJointes {

    private final PiecesJointesRepository pieces;
    private final RetraitsDePiecesJointesRepository retraits;

    public DepotPiecesJointesJpa(PiecesJointesRepository pieces, RetraitsDePiecesJointesRepository retraits) {
        this.pieces = pieces;
        this.retraits = retraits;
    }

    @Override
    @Transactional
    public void deposer(PieceJointe piece) {
        pieces.save(PieceJointeJpa.de(piece));
    }

    @Override
    @Transactional
    public void retirer(PieceJointe retiree) {
        retraits.save(RetraitDePieceJointeJpa.de(retiree, retiree.retrait().orElseThrow()));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PieceJointe> piece(ContexteAutorisation contexte, UUID identifiant) {
        return pieces.findByIdentifiantAndEtablissement(identifiant, contexte.etablissement().code())
                .flatMap(piece -> avecLeursRetraits(contexte, List.of(piece)).stream().findFirst());
    }

    @Override
    @Transactional(readOnly = true)
    public List<PieceJointe> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return avecLeursRetraits(contexte, pieces.findByEtablissementAndUsagerIdOrderByDeposeeLeDescIdentifiantAsc(
                contexte.etablissement().code(), usager.valeur()));
    }

    private List<PieceJointe> avecLeursRetraits(ContexteAutorisation contexte, List<PieceJointeJpa> lues) {
        if (lues.isEmpty()) {
            return List.of();
        }
        Map<UUID, PieceJointe.Retrait> retraitsLus = retraits.findByEtablissementAndPieceIdIn(
                        contexte.etablissement().code(), lues.stream().map(PieceJointeJpa::getId).toList())
                .stream().collect(Collectors.toMap(RetraitDePieceJointeJpa::getId, RetraitDePieceJointeJpa::versDomaine));
        return lues.stream().map(piece -> piece.versDomaine(Optional.ofNullable(retraitsLus.get(piece.getId()))))
                .toList();
    }
}
