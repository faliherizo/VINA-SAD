package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.conservation.CategoriesDeConservation;
import ca.vinaitsolution.telesoin.application.conservation.EpurerSelonLeCalendrier;
import ca.vinaitsolution.telesoin.application.conservation.GererLeCalendrierDeConservation;
import ca.vinaitsolution.telesoin.application.conservation.GererLesGelsDeConservation;
import ca.vinaitsolution.telesoin.application.conservation.PortesDeLaConservation;
import ca.vinaitsolution.telesoin.application.donnees.DetruireLesDonnees;
import ca.vinaitsolution.telesoin.application.donnees.Horodatage;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.conservation.CategorieDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.DepotCalendrierDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.DepotEpurations;
import ca.vinaitsolution.telesoin.domain.conservation.DepotGelsDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.EpurateurDuJournal;
import ca.vinaitsolution.telesoin.domain.conservation.FaitsDeConservation;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Conservation, gel et épuration (critère 16.19 du Devis, ADR-0036).
 *
 * <p>Comme pour la destruction, les ports sont réunis dans un enregistrement construit ici, non en
 * bean : la garde des modules s'applique à la couche application, et un enregistrement ne se prête pas
 * au mandataire qu'elle exigerait. Les catégories se lisent dans le référentiel de l'établissement,
 * semé à la première lecture.
 */
@Configuration
public class ConfigurationConservation {

    private final PortesDeLaConservation portes;

    public ConfigurationConservation(DepotCalendrierDeConservation calendrier, DepotGelsDeConservation gels,
                                     DepotEpurations epurations, FaitsDeConservation faits,
                                     ConsulterLesReferentiels referentiels, Clock horloge,
                                     CalendrierDesEtablissements calendrierDesEtablissements) {
        CategoriesDeConservation categories = etablissement -> referentiels
                .referentiel(etablissement, CategorieDeConservation.REFERENTIEL).valeurs().stream()
                .map(CategorieDeConservation::depuis).toList();
        this.portes = new PortesDeLaConservation(calendrier, gels, epurations, faits, categories,
                new Horodatage(horloge, UUID::randomUUID, calendrierDesEtablissements));
    }

    @Bean
    public GererLeCalendrierDeConservation gererLeCalendrierDeConservation() {
        return new GererLeCalendrierDeConservation(portes);
    }

    @Bean
    public GererLesGelsDeConservation gererLesGelsDeConservation() {
        return new GererLesGelsDeConservation(portes);
    }

    @Bean
    public EpurerSelonLeCalendrier epurerSelonLeCalendrier(DetruireLesDonnees destruction, EpurateurDuJournal epurateur,
                                                           DepotEtablissements etablissements) {
        return new EpurerSelonLeCalendrier(portes, destruction, epurateur, etablissements);
    }
}
