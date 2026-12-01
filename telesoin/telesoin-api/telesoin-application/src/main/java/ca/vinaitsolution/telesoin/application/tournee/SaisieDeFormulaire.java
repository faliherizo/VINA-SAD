package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Le formulaire rempli hors ligne (critères 6.8 et 4.9 du Devis, ADR-0118) : la version que la tournée a emportée, et
 * les réponses. Le moteur des formulaires refait toute l'évaluation au retour du réseau.
 *
 * @param preremplissages les valeurs du dossier emportées que la saisie a reprises, par code de question (ADR-0143) :
 *                        le serveur les compare à la valeur courante, et ne les écrit jamais au dossier à ce titre
 */
public record SaisieDeFormulaire(String code, int numeroVersion, Map<String, String> reponses,
                                 Map<String, ValeurEmportee> preremplissages) {

    /** Même borne que la colonne « contenu » du journal des opérations (Liquibase 094). */
    private static final int CONTENU_MAXIMAL = 5000;

    /** Une valeur du dossier emportée au paquet : la valeur lue, et l'instant de la lecture. */
    public record ValeurEmportee(String valeur, Instant lueA) {

        public ValeurEmportee {
            if (valeur == null || lueA == null) {
                throw new RegleMetierViolee("refus.application.tournee.valeur-emportee-datee",
                        "Une valeur du dossier reprise hors ligne porte sa valeur et l'instant de sa lecture.");
            }
        }
    }

    public SaisieDeFormulaire {
        if (code == null || code.isBlank() || numeroVersion < 1) {
            throw new RegleMetierViolee("refus.application.tournee.formulaire-terrain-designe-code-version",
                    "Un formulaire de terrain désigne son code et sa version.");
        }
        reponses = reponses == null ? Map.of() : Map.copyOf(reponses);
        preremplissages = preremplissages == null ? Map.of() : Map.copyOf(preremplissages);
    }

    /** Un formulaire rempli sans valeur du dossier reprise. */
    public SaisieDeFormulaire(String code, int numeroVersion, Map<String, String> reponses) {
        this(code, numeroVersion, reponses, Map.of());
    }

    /**
     * La même saisie, sans comparaison au dossier : celle que l'équipe applique en réconciliation, après avoir vu l'écart
     * qui l'avait mise en conflit (ADR-0084, ADR-0143).
     */
    public SaisieDeFormulaire sansPreremplissages() {
        return new SaisieDeFormulaire(code, numeroVersion, reponses);
    }

    /** La saisie en clair, telle que la réconciliation la relira; la forme rejouable garde tout. */
    public String enClair() {
        String clair = "Formulaire " + code + " (version " + numeroVersion + ") : " + new TreeMap<>(reponses).entrySet()
                .stream().map(reponse -> reponse.getKey() + " = " + reponse.getValue())
                .collect(Collectors.joining("; "));
        return clair.length() <= CONTENU_MAXIMAL ? clair : clair.substring(0, CONTENU_MAXIMAL - 1) + "…";
    }
}
