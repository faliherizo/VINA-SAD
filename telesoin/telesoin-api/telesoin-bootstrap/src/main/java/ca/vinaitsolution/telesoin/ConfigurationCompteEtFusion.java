package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.identite.ConsulterSesAvis;
import ca.vinaitsolution.telesoin.application.identite.DossiersEnVigueur;
import ca.vinaitsolution.telesoin.application.usager.AvisDeFusionParCourriel;
import ca.vinaitsolution.telesoin.application.usager.ComptesALaFusion;
import ca.vinaitsolution.telesoin.application.usager.ConsentementsALaFusion;
import ca.vinaitsolution.telesoin.application.usager.ConsequencesDeLaFusion;
import ca.vinaitsolution.telesoin.application.usager.ConsequencesDeLaFusionSurLesAcces;
import ca.vinaitsolution.telesoin.application.usager.DossierEnVigueurParLesFusions;
import ca.vinaitsolution.telesoin.application.usager.LectureDuReseauDesFusions;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.consentement.DepotReportsDeConsentement;
import ca.vinaitsolution.telesoin.domain.identite.DepotAvisAuxComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotSuspensionsDeComptes;
import ca.vinaitsolution.telesoin.domain.usager.DepotDoublonsDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Le compte de l'usager et la fusion de dossiers (critère 19.7, US-647, ADR-0243, ADR-0244) : la session d'un usager
 * dont le dossier a été versé ouvre le dernier dossier conservé; la fusion suspend le compte du versé si les deux en
 * ont un, reporte les consentements aux proches, avise; son annulation rétablit l'état d'avant.
 */
@Configuration
public class ConfigurationCompteEtFusion {

    @Bean
    public LectureDuReseauDesFusions lectureDuReseauDesFusions(DepotDoublonsDUsagers doublons) {
        return new LectureDuReseauDesFusions(doublons);
    }

    @Bean
    public DossiersEnVigueur dossiersEnVigueur(LectureDuReseauDesFusions reseau) {
        return new DossierEnVigueurParLesFusions(reseau);
    }

    @Bean
    public ComptesALaFusion comptesALaFusion(DepotComptes comptes, DepotSuspensionsDeComptes suspensions,
                                             DepotAvisAuxComptes avis, DepotUsagers usagers,
                                             AvisDeFusionParCourriel courriel, Clock horloge) {
        return new ComptesALaFusion(new ComptesALaFusion.Sources(comptes, suspensions, avis, usagers), courriel,
                horloge, UUID::randomUUID);
    }

    @Bean
    public ConsentementsALaFusion consentementsALaFusion(DepotConsentements consentements,
                                                         DepotReportsDeConsentement reports, Clock horloge) {
        return new ConsentementsALaFusion(consentements, reports, horloge, UUID::randomUUID);
    }

    @Bean
    public ConsequencesDeLaFusion consequencesDeLaFusion(LectureDuReseauDesFusions reseau, ComptesALaFusion comptes,
                                                         ConsentementsALaFusion consentements) {
        return new ConsequencesDeLaFusionSurLesAcces(reseau, comptes, consentements);
    }

    @Bean
    public ConsulterSesAvis consulterSesAvis(DepotAvisAuxComptes avis, Clock horloge) {
        return new ConsulterSesAvis(avis, horloge);
    }
}
