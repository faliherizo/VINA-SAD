package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotReglesDesTypes;
import ca.vinaitsolution.telesoin.domain.partenaire.VersionDesReglesDuType;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Les versions des règles par type, en mémoire (ADR-0141) : cloisonnées par établissement, en ajout seul, un numéro
 * pris refusé comme le fait la clé primaire de {@code regles_type_partenaire} (Liquibase 191).
 */
public class ReglesDesTypesEnMemoire implements DepotReglesDesTypes {

    private final List<VersionDesReglesDuType> versions = new ArrayList<>();

    @Override
    public Optional<VersionDesReglesDuType> enVigueur(ContexteAutorisation contexte, IdentifiantValeur type) {
        return versions(contexte, type).stream().findFirst();
    }

    @Override
    public List<VersionDesReglesDuType> enVigueurDeLEtablissement(ContexteAutorisation contexte) {
        return versions.stream().filter(une -> une.etablissement().equals(contexte.etablissement()))
                .collect(Collectors.groupingBy(VersionDesReglesDuType::type,
                        Collectors.maxBy(Comparator.comparingInt(VersionDesReglesDuType::numero))))
                .values().stream().flatMap(Optional::stream).toList();
    }

    @Override
    public List<VersionDesReglesDuType> versions(ContexteAutorisation contexte, IdentifiantValeur type) {
        return versions.stream().filter(une -> une.etablissement().equals(contexte.etablissement()))
                .filter(une -> une.type().equals(type))
                .sorted(Comparator.comparingInt(VersionDesReglesDuType::numero).reversed()).toList();
    }

    @Override
    public boolean publier(VersionDesReglesDuType version) {
        boolean pris = versions.stream().anyMatch(une -> une.etablissement().equals(version.etablissement())
                && une.type().equals(version.type()) && une.numero() == version.numero());
        if (pris) {
            return false;
        }
        versions.add(version);
        return true;
    }
}
