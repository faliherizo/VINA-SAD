package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.VersionDeReglages;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Versions publiées des réglages de modules (Liquibase 057; ADR-0229), en ajout seul : ni mise à jour ni suppression —
 * la base le refuse d'ailleurs elle-même.
 *
 * <p>Appelé par {@link DepotConfigurationsDesModulesJpa} dans sa propre transaction. Deux publications simultanées
 * pour le même module prendraient le même numéro : la clé primaire refuse alors la seconde, à l'écriture même, et sa
 * transaction est annulée entière, réglages compris.
 */
@Component
class HistoriqueDesReglagesJpa {

    private final VersionsDeReglagesRepository versions;
    private final JsonFige json = new JsonFige();

    HistoriqueDesReglagesJpa(VersionsDeReglagesRepository versions) {
        this.versions = versions;
    }

    /** Publie une version si la dernière ne décrit plus la configuration. */
    void publier(IdentifiantEtablissement etablissement, ConfigurationDeModule configuration,
                 SignatureDeVersion signature) {
        List<VersionDeReglages> publiees = versions(etablissement, configuration.module());
        VersionDeReglages derniere = publiees.isEmpty() ? null : publiees.getLast();
        if (derniere != null && derniere.decrit(configuration)) {
            return;
        }
        versions.saveAndFlush(VersionDeReglagesJpa.de(etablissement,
                VersionDeReglages.publier(configuration, derniere, signature), json));
    }

    List<VersionDeReglages> versions(IdentifiantEtablissement etablissement, CleDeModule module) {
        return versions.findByEtablissementAndModuleOrderByVersionAsc(etablissement.code(), module.valeur()).stream()
                .map(ligne -> ligne.versDomaine(json)).toList();
    }
}
