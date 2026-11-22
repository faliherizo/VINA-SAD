package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.piecejointe.DepotPiecesJointes;
import ca.vinaitsolution.telesoin.domain.piecejointe.PieceJointe;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Pièces jointes en mémoire, fidèles au dépôt JDBC (Liquibase 105) : bornées à l'établissement, plus récentes d'abord. */
public class PiecesJointesEnMemoire implements DepotPiecesJointes {

    private final Map<UUID, PieceJointe> pieces = new LinkedHashMap<>();

    @Override
    public void deposer(PieceJointe piece) {
        pieces.put(piece.identifiant(), piece);
    }

    @Override
    public void retirer(PieceJointe retiree) {
        pieces.put(retiree.identifiant(), retiree);
    }

    @Override
    public Optional<PieceJointe> piece(ContexteAutorisation contexte, UUID identifiant) {
        return Optional.ofNullable(pieces.get(identifiant))
                .filter(piece -> piece.etablissement().equals(contexte.etablissement()));
    }

    @Override
    public List<PieceJointe> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        List<PieceJointe> siennes = new ArrayList<>(pieces.values().stream()
                .filter(piece -> piece.etablissement().equals(contexte.etablissement()) && piece.usager().equals(usager))
                .toList());
        siennes.sort(Comparator.comparing((PieceJointe piece) -> piece.depot().le()).reversed());
        return siennes;
    }
}
