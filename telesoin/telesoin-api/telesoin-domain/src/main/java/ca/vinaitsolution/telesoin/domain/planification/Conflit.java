package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.List;
import java.util.Set;

/**
 * Un conflit relevé à l'assignation d'un intervenant (critère 5.3, ADR-0040) : sa nature, sa gravité
 * selon la règle de l'établissement, et ce qui le prouve — les périodes en cause (chevauchement,
 * indisponibilité), les compétences manquantes, ou les consignes de sécurité qui exigent deux intervenants
 * (ADR-0055).
 */
public record Conflit(String intervenant, NatureDeConflit nature, GraviteDeConflit gravite,
                      List<Intervalle> periodes, Set<IdentifiantValeur> competences, List<String> consignes) {

    public Conflit {
        if (intervenant == null || intervenant.isBlank() || nature == null || gravite == null) {
            throw new RegleMetierViolee("refus.domaine.planification.conflit-nomme-son-intervenant-sa-nature-sa",
                    "Un conflit nomme son intervenant, sa nature et sa gravité.");
        }
        periodes = periodes == null ? List.of() : List.copyOf(periodes);
        competences = competences == null ? Set.of() : Set.copyOf(competences);
        consignes = consignes == null ? List.of() : List.copyOf(consignes);
    }

    /** Un conflit sans consigne en cause : chevauchement, indisponibilité, compétence ou permission. */
    public Conflit(String intervenant, NatureDeConflit nature, GraviteDeConflit gravite, List<Intervalle> periodes,
                   Set<IdentifiantValeur> competences) {
        this(intervenant, nature, gravite, periodes, competences, List.of());
    }

    /** Le conflit d'une nature, avec la preuve que sa vérification a relevée. */
    public static Conflit prouve(String intervenant, NatureDeConflit nature, GraviteDeConflit gravite,
                                 PreuveDeConflit preuve) {
        return new Conflit(intervenant, nature, gravite, preuve.periodes(), preuve.competences(), preuve.consignes());
    }

    public boolean estBloquant() {
        return gravite == GraviteDeConflit.BLOCAGE;
    }
}
