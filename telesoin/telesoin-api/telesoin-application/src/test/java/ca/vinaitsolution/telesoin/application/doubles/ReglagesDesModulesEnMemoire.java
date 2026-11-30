package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotConfigurationsDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.VersionDeReglages;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Double fidèle au port : la saisie est rendue telle qu'enregistrée; une version par changement. */
public final class ReglagesDesModulesEnMemoire implements DepotConfigurationsDesModules {

    private final Map<String, Map<String, String>> lignes = new HashMap<>();
    private final Map<String, List<VersionDeReglages>> versions = new HashMap<>();

    private static String cle(IdentifiantEtablissement etablissement, CleDeModule module) {
        return etablissement.code() + "/" + module.valeur();
    }

    @Override
    public Map<String, String> saisieDe(IdentifiantEtablissement etablissement, CleDeModule module) {
        return lignes.getOrDefault(cle(etablissement, module), Map.of());
    }

    @Override
    public void enregistrer(IdentifiantEtablissement etablissement, ConfigurationDeModule configuration,
                            SignatureDeVersion signature) {
        String cle = cle(etablissement, configuration.module());
        lignes.put(cle, configuration.valeurs());
        List<VersionDeReglages> publiees = versions.computeIfAbsent(cle, inutile -> new ArrayList<>());
        VersionDeReglages derniere = publiees.isEmpty() ? null : publiees.getLast();
        if (derniere == null || !derniere.decrit(configuration)) {
            publiees.add(VersionDeReglages.publier(configuration, derniere, signature));
        }
    }

    @Override
    public List<VersionDeReglages> versions(IdentifiantEtablissement etablissement, CleDeModule module) {
        return List.copyOf(versions.getOrDefault(cle(etablissement, module), List.of()));
    }
}
