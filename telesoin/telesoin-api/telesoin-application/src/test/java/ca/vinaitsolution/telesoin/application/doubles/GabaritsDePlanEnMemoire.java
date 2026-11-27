package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plan.ActivationDeGabarit;
import ca.vinaitsolution.telesoin.domain.plan.DepotGabaritsDePlan;
import ca.vinaitsolution.telesoin.domain.plan.GabaritDePlan;
import ca.vinaitsolution.telesoin.domain.plan.ReferenceDeGabarit;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Gabarits de plan en mémoire, fidèles au contrat du dépôt JDBC (Liquibase 193, ADR-0142) : en ajout seul, bornés à
 * l'établissement, une version prise une seule fois, l'activation la plus récente de chaque type faisant foi.
 */
public class GabaritsDePlanEnMemoire implements DepotGabaritsDePlan {

    private final List<GabaritDePlan> gabarits = new ArrayList<>();
    private final List<ActivationDeGabarit> activations = new ArrayList<>();

    @Override
    public void definir(GabaritDePlan gabarit) {
        if (version(gabarit.etablissement(), gabarit.reference()).isPresent()) {
            throw new RegleMetierViolee("Une autre version de ce gabarit vient d'être importée.");
        }
        gabarits.add(gabarit);
    }

    @Override
    public List<GabaritDePlan> versions(IdentifiantEtablissement etablissement) {
        return gabarits.stream().filter(gabarit -> gabarit.etablissement().equals(etablissement))
                .sorted(Comparator.comparing(GabaritDePlan::code).thenComparingInt(GabaritDePlan::version)).toList();
    }

    @Override
    public Optional<GabaritDePlan> enVigueur(IdentifiantEtablissement etablissement, String code) {
        return versions(etablissement).stream().filter(gabarit -> gabarit.code().equals(code))
                .reduce((precedente, suivante) -> suivante);
    }

    @Override
    public Optional<GabaritDePlan> version(IdentifiantEtablissement etablissement, ReferenceDeGabarit reference) {
        return versions(etablissement).stream().filter(gabarit -> gabarit.reference().equals(reference)).findFirst();
    }

    @Override
    public void activer(ActivationDeGabarit activation) {
        activations.add(activation);
    }

    @Override
    public List<ActivationDeGabarit> activations(IdentifiantEtablissement etablissement) {
        Map<IdentifiantValeur, ActivationDeGabarit> dernieres = new LinkedHashMap<>();
        activations.stream().filter(activation -> activation.etablissement().equals(etablissement))
                .forEach(activation -> dernieres.put(activation.type(), activation));
        return List.copyOf(dernieres.values());
    }

    @Override
    public Optional<GabaritDePlan> applicable(IdentifiantEtablissement etablissement, IdentifiantValeur type) {
        return activations(etablissement).stream().filter(activation -> activation.type().equals(type)).findFirst()
                .flatMap(ActivationDeGabarit::gabarit).flatMap(reference -> version(etablissement, reference));
    }
}
