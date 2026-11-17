package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ActivationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotAutorisationsIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des modules offerts à chaque établissement.
 *
 * <p>L'état rendu porte le registre des autorisations d'IA (FONC-S13) : c'est lui qui décide si un
 * module d'IA activé est offert. Il n'est que lu ici; {@link #enregistrer} n'écrit que les activations.
 */
@Repository
public class DepotModulesDuTenantJpa implements DepotModulesDuTenant {

    private final Repositories.ModuleDuTenantRepository lignes;
    private final DepotAutorisationsIa autorisations;

    public DepotModulesDuTenantJpa(Repositories.ModuleDuTenantRepository lignes, DepotAutorisationsIa autorisations) {
        this.lignes = lignes;
        this.autorisations = autorisations;
    }

    @Override
    @Transactional(readOnly = true)
    public ModulesDuTenant de(IdentifiantEtablissement etablissement) {
        Map<CleDeModule, ActivationDeModule> activations = new TreeMap<>();
        for (ModuleDuTenantJpa ligne : lignes.findByEtablissement(etablissement.code())) {
            CleDeModule cle = new CleDeModule(ligne.moduleCle());
            activations.put(cle, new ActivationDeModule(cle, ligne.effectifDu(), ligne.effectifAu()));
        }
        return new ModulesDuTenant(etablissement, activations, autorisations.de(etablissement));
    }

    @Override
    @Transactional
    public void enregistrer(ModulesDuTenant modules) {
        String etablissement = modules.etablissement().code();
        lignes.deleteByEtablissement(etablissement);
        lignes.flush();
        modules.activations().values().forEach(activation -> lignes.save(new ModuleDuTenantJpa(
                etablissement, activation.cle().valeur(), activation.du(),
                activation.fin().orElse(null))));
    }
}
