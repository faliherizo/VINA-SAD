package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotConfigurationsDeFederation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Fournisseurs d'identités des établissements (Liquibase 072 et 384; ADR-0025, ADR-0249, ADR-0229). */
@Repository
public class DepotConfigurationsDeFederationJpa implements DepotConfigurationsDeFederation {

    private final ConfigurationsDeFederationRepository configurations;

    public DepotConfigurationsDeFederationJpa(ConfigurationsDeFederationRepository configurations) {
        this.configurations = configurations;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ConfigurationDeFederation> de(IdentifiantEtablissement etablissement) {
        return configurations.findById(etablissement.code()).map(ConfigurationDeFederationJpa::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConfigurationDeFederation> actives() {
        return configurations.findByActiveTrueOrderByEtablissementAsc().stream()
                .map(ConfigurationDeFederationJpa::versDomaine).toList();
    }

    /**
     * Modifie la ligne de l'établissement, ou l'insère s'il n'en a pas.
     *
     * <p>Mise à jour plutôt que suppression puis insertion : aucune ligne de la plateforme ne
     * s'efface hors destruction sur instruction (FONC-T02), et l'auteur de chaque modification est
     * de toute façon au journal ({@code ADMINISTRER_LA_FEDERATION}).
     */
    @Override
    @Transactional
    public void enregistrer(ConfigurationDeFederation configuration) {
        ConfigurationDeFederationJpa ligne = configurations.findById(configuration.etablissement().code())
                .orElseGet(() -> ConfigurationDeFederationJpa.de(configuration.etablissement()));
        configurations.save(ligne.decrire(configuration));
    }
}
