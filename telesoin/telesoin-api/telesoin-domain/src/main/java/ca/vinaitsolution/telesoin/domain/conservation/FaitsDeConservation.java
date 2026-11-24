package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Port de lecture des faits dont courent les durées de conservation. Il ne rend que des dates et des
 * identifiants techniques : ni nom, ni contenu du dossier.
 */
public interface FaitsDeConservation {

    List<FaitsDeLUsager> usagers(IdentifiantEtablissement etablissement);

    boolean usagerPresent(IdentifiantEtablissement etablissement, UUID usager);

    /** Les pièces jointes de l'établissement, retirées comprises : elles restent au dossier (ADR-0091). */
    List<FaitsDUnePiece> piecesJointes(IdentifiantEtablissement etablissement);

    /** Entrées du journal d'utilisation de l'établissement survenues avant cet instant. */
    long entreesDuJournalAvant(IdentifiantEtablissement etablissement, Instant avant);
}
