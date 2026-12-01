package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Le suivi infirmier de la médication d'un usager, lu avec ses corrections (addenda 1, Q40; ADR-0176) : la plus
 * récente observation d'abord; une observation corrigée par addendum reste lisible, marquée corrigée.
 */
public final class HistoriqueDesObservations {

    private static final Comparator<ObservationDeLaMedication> PLUS_RECENTE_D_ABORD = Comparator
            .comparing((ObservationDeLaMedication observation) -> observation.constat().observeeA())
            .thenComparing(observation -> observation.consignation().le())
            .thenComparing(ObservationDeLaMedication::identifiant).reversed();

    private final List<Ligne> lignes;

    private HistoriqueDesObservations(List<Ligne> lignes) {
        this.lignes = List.copyOf(lignes);
    }

    /**
     * Une observation, et l'addendum qui la corrige s'il y en a un.
     *
     * @param corrigeePar l'addendum qui la corrige; elle ne fait plus foi s'il est présent
     */
    public record Ligne(ObservationDeLaMedication observation, Optional<UUID> corrigeePar) {

        public boolean estCorrigee() {
            return corrigeePar.isPresent();
        }
    }

    public static HistoriqueDesObservations de(Collection<ObservationDeLaMedication> observations) {
        Map<UUID, UUID> corrections = new HashMap<>();
        observations.forEach(observation -> observation.addendum().ifPresent(addendum -> corrections
                .put(addendum.corrige(), observation.identifiant())));
        return new HistoriqueDesObservations(observations.stream().sorted(PLUS_RECENTE_D_ABORD)
                .map(observation -> new Ligne(observation,
                        Optional.ofNullable(corrections.get(observation.identifiant()))))
                .toList());
    }

    /** Toutes les observations, la plus récente d'abord, corrigées comprises. */
    public List<Ligne> lignes() {
        return lignes;
    }

    /**
     * L'observation qu'un addendum va corriger.
     *
     * @throws RegleMetierViolee si elle n'est pas au dossier, ou est déjà corrigée
     */
    public ObservationDeLaMedication exigerCorrigeable(UUID corrigee) {
        Ligne ligne = lignes.stream().filter(candidate -> candidate.observation().identifiant().equals(corrigee))
                .findFirst().orElseThrow(() -> new RegleMetierViolee(
                        "refus.domaine.sante.suivi-medication-hors-du-dossier",
                        "Ce suivi de la médication n'est pas au dossier de cet usager."));
        if (ligne.estCorrigee()) {
            throw new RegleMetierViolee("refus.domaine.sante.suivi-medication-deja-corrige",
                    "Ce suivi est déjà corrigé : corrigez l'addendum le plus récent.");
        }
        return ligne.observation();
    }
}
