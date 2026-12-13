package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotConfigurationsDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.VersionDeReglages;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des réglages de modules par établissement (DYN-SA-05), avec leurs versions publiées
 * (FONC-T05; {@link HistoriqueDesReglagesJpa}, ADR-0229) écrites dans la même transaction.
 */
@Repository
public class DepotConfigurationsDesModulesJpa implements DepotConfigurationsDesModules {

    private final Repositories.ReglageDeModuleRepository lignes;
    private final HistoriqueDesReglagesJpa historique;

    public DepotConfigurationsDesModulesJpa(Repositories.ReglageDeModuleRepository lignes,
                                            HistoriqueDesReglagesJpa historique) {
        this.lignes = lignes;
        this.historique = historique;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, String> saisieDe(IdentifiantEtablissement etablissement, CleDeModule module) {
        Map<String, String> saisie = new TreeMap<>();
        lignes.findByEtablissementAndModuleCle(etablissement.code(), module.valeur())
                .forEach(ligne -> saisie.put(ligne.reglage(), ligne.valeur()));
        return saisie;
    }

    /**
     * Remplace l'ensemble des réglages du module : la configuration est enregistrée entière, et
     * publiée en version si elle a changé.
     */
    @Override
    @Transactional
    public void enregistrer(IdentifiantEtablissement etablissement, ConfigurationDeModule configuration,
                            SignatureDeVersion signature) {
        String module = configuration.module().valeur();
        lignes.deleteByEtablissementAndModuleCle(etablissement.code(), module);
        lignes.flush();
        configuration.valeurs().forEach((reglage, valeur) ->
                lignes.save(new ReglageDeModuleJpa(etablissement.code(), module, reglage, valeur)));
        historique.publier(etablissement, configuration, signature);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VersionDeReglages> versions(IdentifiantEtablissement etablissement, CleDeModule module) {
        return historique.versions(etablissement, module);
    }
}
