package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotConfigurationsDesModules;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA des réglages de modules par établissement (DYN-SA-05). */
@Repository
public class DepotConfigurationsDesModulesJpa implements DepotConfigurationsDesModules {

    private final Repositories.ReglageDeModuleRepository lignes;

    public DepotConfigurationsDesModulesJpa(Repositories.ReglageDeModuleRepository lignes) {
        this.lignes = lignes;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, String> saisieDe(IdentifiantEtablissement etablissement, CleDeModule module) {
        Map<String, String> saisie = new TreeMap<>();
        lignes.findByEtablissementAndModuleCle(etablissement.code(), module.valeur())
                .forEach(ligne -> saisie.put(ligne.reglage(), ligne.valeur()));
        return saisie;
    }

    /** Remplace l'ensemble des réglages du module : la configuration est enregistrée entière. */
    @Override
    @Transactional
    public void enregistrer(IdentifiantEtablissement etablissement, ConfigurationDeModule configuration) {
        String module = configuration.module().valeur();
        lignes.deleteByEtablissementAndModuleCle(etablissement.code(), module);
        lignes.flush();
        configuration.valeurs().forEach((reglage, valeur) ->
                lignes.save(new ReglageDeModuleJpa(etablissement.code(), module, reglage, valeur)));
    }
}
