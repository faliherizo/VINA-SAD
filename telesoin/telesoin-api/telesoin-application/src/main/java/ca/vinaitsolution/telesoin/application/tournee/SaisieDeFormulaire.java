package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Le formulaire rempli hors ligne (critères 6.8 et 4.9 du Devis, ADR-0118) : la version que la tournée a emportée, et
 * les réponses. Le moteur des formulaires refait toute l'évaluation au retour du réseau.
 */
public record SaisieDeFormulaire(String code, int numeroVersion, Map<String, String> reponses) {

    /** Même borne que la colonne « contenu » du journal des opérations (Liquibase 094). */
    private static final int CONTENU_MAXIMAL = 5000;

    public SaisieDeFormulaire {
        if (code == null || code.isBlank() || numeroVersion < 1) {
            throw new RegleMetierViolee("Un formulaire de terrain désigne son code et sa version.");
        }
        reponses = reponses == null ? Map.of() : Map.copyOf(reponses);
    }

    /** La saisie en clair, telle que la réconciliation la relira; la forme rejouable garde tout. */
    public String enClair() {
        String clair = "Formulaire " + code + " (version " + numeroVersion + ") : " + new TreeMap<>(reponses).entrySet()
                .stream().map(reponse -> reponse.getKey() + " = " + reponse.getValue())
                .collect(Collectors.joining("; "));
        return clair.length() <= CONTENU_MAXIMAL ? clair : clair.substring(0, CONTENU_MAXIMAL - 1) + "…";
    }
}
