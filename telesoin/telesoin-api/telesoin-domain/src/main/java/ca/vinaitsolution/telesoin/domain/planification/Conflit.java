package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.List;
import java.util.Set;

/**
 * Un conflit relevé à l'assignation d'un intervenant (critère 5.3, ADR-0040) : sa nature, sa gravité
 * selon la règle de l'établissement, et ce qui le prouve — les périodes en cause (chevauchement,
 * indisponibilité), les compétences manquantes ou échues, les consignes de sécurité qui exigent deux intervenants
 * (ADR-0055), ou les écarts aux règles de travail (US-583).
 */
public record Conflit(String intervenant, NatureDeConflit nature, GraviteDeConflit gravite,
                      List<Intervalle> periodes, Set<IdentifiantValeur> competences, List<String> consignes,
                      List<EcartALaRegleDeTravail> ecarts) {

    public Conflit {
        if (intervenant == null || intervenant.isBlank() || nature == null || gravite == null) {
            throw new RegleMetierViolee("refus.domaine.planification.conflit-nomme-son-intervenant-sa-nature-sa",
                    "Un conflit nomme son intervenant, sa nature et sa gravité.");
        }
        periodes = periodes == null ? List.of() : List.copyOf(periodes);
        competences = competences == null ? Set.of() : Set.copyOf(competences);
        consignes = consignes == null ? List.of() : List.copyOf(consignes);
        ecarts = ecarts == null ? List.of() : List.copyOf(ecarts);
    }

    /** Un conflit sans écart à une règle de travail. */
    public Conflit(String intervenant, NatureDeConflit nature, GraviteDeConflit gravite, List<Intervalle> periodes,
                   Set<IdentifiantValeur> competences, List<String> consignes) {
        this(intervenant, nature, gravite, periodes, competences, consignes, List.of());
    }

    /** Un conflit sans consigne en cause : chevauchement, indisponibilité, compétence ou permission. */
    public Conflit(String intervenant, NatureDeConflit nature, GraviteDeConflit gravite, List<Intervalle> periodes,
                   Set<IdentifiantValeur> competences) {
        this(intervenant, nature, gravite, periodes, competences, List.of(), List.of());
    }

    /** Le conflit d'une nature, avec la preuve que sa vérification a relevée. */
    public static Conflit prouve(String intervenant, NatureDeConflit nature, GraviteDeConflit gravite,
                                 PreuveDeConflit preuve) {
        return new Conflit(intervenant, nature, gravite, preuve.periodes(), preuve.competences(), preuve.consignes(),
                preuve.ecarts());
    }

    public boolean estBloquant() {
        return gravite == GraviteDeConflit.BLOCAGE;
    }
}
