package ca.vinaitsolution.telesoin.domain.conservation;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Ce que le repérage trouve échu, et pourquoi il n'en trouve pas davantage.
 *
 * @param dossiers les dossiers d'usagers échus et non gelés
 * @param journal  le seuil sous lequel les entrées du journal sont échues, s'il en est un
 * @param raisons  ce qui retient l'épuration (durée à fixer, gel, conservation permanente), en clair
 */
public record Reperage(List<ElementDEpuration> dossiers, Optional<SeuilDuJournal> journal, List<String> raisons) {

    /** Les entrées du journal antérieures au jour {@code avant} (au calendrier de l'établissement) sont échues. */
    public record SeuilDuJournal(LocalDate avant, String fondement) {
    }

    public Reperage {
        dossiers = List.copyOf(dossiers);
        raisons = List.copyOf(raisons);
    }

    /** Vrai si le dossier de cet usager est échu et qu'aucun gel ne le retient. */
    public boolean dossierEchu(UUID usager) {
        return dossiers.stream().anyMatch(element -> element.usager().filter(usager::equals).isPresent());
    }
}
