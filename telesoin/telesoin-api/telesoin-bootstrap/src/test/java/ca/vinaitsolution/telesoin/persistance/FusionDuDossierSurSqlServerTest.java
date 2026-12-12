package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.application.usager.ConsulterLaFusionDuDossier;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ActivationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.usager.DepotDoublonsDUsagers;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** Contrat de la fusion d'un dossier sur SQL Server réel (US-637, ADR-0243). */
@DisplayName("Fusion d'un dossier sur SQL Server : contrat commun aux SGBD")
class FusionDuDossierSurSqlServerTest extends ContratJpaSurSqlServer implements ContratDeLaFusionDuDossier {

    @Autowired private ConsulterLaFusionDuDossier fusion;
    @Autowired private DepotDoublonsDUsagers doublons;
    @Autowired private CatalogueDesModules catalogue;
    @Autowired private DepotModulesDuTenant modulesDuTenant;

    @Override
    public ConsulterLaFusionDuDossier fusion() {
        return fusion;
    }

    @Override
    public DepotDoublonsDUsagers doublons() {
        return doublons;
    }

    /** Un établissement neuf qui a tous les modules, comme sur PostgreSQL : le registre des usagers en relève. */
    @Override
    public IdentifiantEtablissement etablissementNeuf() {
        IdentifiantEtablissement code = super.etablissementNeuf();
        Map<CleDeModule, ActivationDeModule> tous = new TreeMap<>();
        catalogue.modules().stream().filter(module -> !module.socle()).forEach(module -> tous.put(module.cle(),
                new ActivationDeModule(module.cle(), LocalDate.of(2000, 1, 1), null)));
        return cloisonnement().contourner(MotifDeContournement.EXPLOITATION, () -> {
            modulesDuTenant.enregistrer(new ModulesDuTenant(code, tous));
            return code;
        });
    }
}
