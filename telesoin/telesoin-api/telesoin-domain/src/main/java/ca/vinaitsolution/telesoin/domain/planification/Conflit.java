package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.List;
import java.util.Set;

/**
 * Un conflit relevé à l'assignation d'un intervenant (critère 5.3, ADR-0040) : sa nature, sa gravité
 * selon la règle de l'établissement, et ce qui le prouve — les périodes en cause (chevauchement,
 * indisponibilité) ou les compétences manquantes.
 */
public record Conflit(String intervenant, NatureDeConflit nature, GraviteDeConflit gravite,
                      List<Intervalle> periodes, Set<IdentifiantValeur> competences) {

    public Conflit {
        if (intervenant == null || intervenant.isBlank() || nature == null || gravite == null) {
            throw new RegleMetierViolee("Un conflit nomme son intervenant, sa nature et sa gravité.");
        }
        periodes = periodes == null ? List.of() : List.copyOf(periodes);
        competences = competences == null ? Set.of() : Set.copyOf(competences);
    }

    public boolean estBloquant() {
        return gravite == GraviteDeConflit.BLOCAGE;
    }
}
