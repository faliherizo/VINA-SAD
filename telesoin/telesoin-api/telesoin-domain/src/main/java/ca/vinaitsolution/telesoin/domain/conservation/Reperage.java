package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Ce que le repérage trouve échu, et pourquoi il n'en trouve pas davantage.
 *
 * @param dossiers les dossiers d'usagers échus et non gelés, à détruire ou à archiver (ADR-0092)
 * @param journal  le seuil sous lequel les entrées du journal sont échues, s'il en est un
 * @param pieces   les pièces jointes échues, par usager et catégorie documentaire, non gelées (ADR-0091)
 * @param raisons  ce qui retient l'épuration (durée à fixer, gel, conservation permanente), en clair
 */
public record Reperage(List<ElementDEpuration> dossiers, Optional<SeuilDuJournal> journal,
                       List<ElementDEpuration> pieces, List<String> raisons) {

    /**
     * Les entrées du journal antérieures au jour {@code avant} (au calendrier de l'établissement) sont échues, jusqu'à
     * la première qui désigne l'un des usagers {@code geles} (ADR-0115).
     */
    public record SeuilDuJournal(LocalDate avant, String fondement, Set<UUID> geles) {

        public SeuilDuJournal {
            geles = Set.copyOf(geles);
        }

        public SeuilDuJournal(LocalDate avant, String fondement) {
            this(avant, fondement, Set.of());
        }
    }

    public Reperage {
        dossiers = List.copyOf(dossiers);
        pieces = List.copyOf(pieces);
        raisons = List.copyOf(raisons);
    }

    /** Un repérage sans pièce jointe échue. */
    public Reperage(List<ElementDEpuration> dossiers, Optional<SeuilDuJournal> journal, List<String> raisons) {
        this(dossiers, journal, List.of(), raisons);
    }

    /** Vrai si le dossier de cet usager est échu pour être détruit, et qu'aucun gel ne le retient. */
    public boolean dossierEchu(UUID usager) {
        return dossierEchu(usager, ActionALEcheance.DETRUIRE);
    }

    /** Vrai si le dossier de cet usager est échu pour faire ceci à l'échéance, et qu'aucun gel ne le retient. */
    public boolean dossierEchu(UUID usager, ActionALEcheance action) {
        return dossiers.stream().anyMatch(element -> element.viseLeDossier(usager, action));
    }

    /** Les pièces de cette catégorie au dossier de cet usager, si elles sont échues et qu'aucun gel ne les retient. */
    public Optional<ElementDEpuration> piecesEchues(UUID usager, IdentifiantValeur categorie) {
        return pieces.stream().filter(element -> element.viseLesPieces(usager, categorie)).findFirst();
    }
}
