package ca.vinaitsolution.telesoin.domain.piecejointe;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Ce qui décrit les pièces jointes (critère 3.7, ADR-0061, Liquibase 105), borné à l'établissement du contexte. */
public interface DepotPiecesJointes {

    void deposer(PieceJointe piece);

    /** Consigne le retrait d'une pièce; le dépôt lui-même ne change pas. */
    void retirer(PieceJointe retiree);

    Optional<PieceJointe> piece(ContexteAutorisation contexte, UUID identifiant);

    /** Les pièces de l'usager, retirées comprises, les plus récentes d'abord. */
    List<PieceJointe> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager);
}
