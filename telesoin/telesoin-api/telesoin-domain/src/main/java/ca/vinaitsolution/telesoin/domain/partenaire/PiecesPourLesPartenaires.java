package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Port de lecture des pièces jointes du dossier, offert aux partenaires (critère 8.2, ADR-0080) : la description d'une
 * pièce et, pour un partage permis, son contenu déchiffré et revérifié. Les partenaires ne lisent pas le dossier
 * eux-mêmes.
 */
public interface PiecesPourLesPartenaires {

    /**
     * Une pièce jointe telle qu'un partage la montre.
     *
     * @param cleDeCategorie la valeur du référentiel des catégories, que les règles du type comparent (ADR-0141)
     */
    record PieceDecrite(UUID piece, String titre, IdentifiantValeur cleDeCategorie, String categorie,
                        String nomDuFichier, boolean retiree) {
    }

    /** Le contenu d'une pièce. */
    record Contenu(String nomDuFichier, String typeDuContenu, byte[] octets) {
    }

    /** Les pièces non retirées de l'usager, des plus récentes aux plus anciennes. */
    List<PieceDecrite> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager);

    Optional<PieceDecrite> piece(ContexteAutorisation contexte, IdentifiantUsager usager, UUID piece);

    Contenu contenu(ContexteAutorisation contexte, IdentifiantUsager usager, UUID piece);
}
