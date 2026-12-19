package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.demande.ConstaterLaPremiereIntervention;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.servicerendu.ConfirmerLesServicesRendus;
import ca.vinaitsolution.telesoin.application.servicerendu.CorrigerLesServicesRendus;
import ca.vinaitsolution.telesoin.application.servicerendu.OutilsDesPreuves;
import ca.vinaitsolution.telesoin.application.servicerendu.SignatureSurPlaceDeLUsager;
import ca.vinaitsolution.telesoin.domain.servicerendu.SignaturesSurPlace;
import ca.vinaitsolution.telesoin.application.signature.FournisseursDeSignatureElectronique;
import ca.vinaitsolution.telesoin.domain.route.DepotLieux;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import ca.vinaitsolution.telesoin.application.servicerendu.RapprocherLesServices;
import ca.vinaitsolution.telesoin.application.servicerendu.RelierLesAppels;
import ca.vinaitsolution.telesoin.application.servicerendu.RelierLesConsultations;
import ca.vinaitsolution.telesoin.application.servicerendu.ServicesRendusAuDossier;
import ca.vinaitsolution.telesoin.application.servicerendu.ReglesDesServicesRendusDeLEtablissement;
import ca.vinaitsolution.telesoin.application.servicerendu.SourcesDesServicesRendus;
import ca.vinaitsolution.telesoin.application.servicerendu.SuivreLesInterventions;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.servicerendu.AutorisationsDesServices;
import ca.vinaitsolution.telesoin.domain.servicerendu.AppelsTenus;
import ca.vinaitsolution.telesoin.domain.sante.DepotConsultations;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotLiensDAppel;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotLiensDeConsultation;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServicesFactures;
import ca.vinaitsolution.telesoin.domain.servicerendu.InterventionsASuivre;
import ca.vinaitsolution.telesoin.domain.servicerendu.MandatsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencesPrevues;
import ca.vinaitsolution.telesoin.domain.servicerendu.PremieresInterventions;
import ca.vinaitsolution.telesoin.domain.usager.ConsignesEnVigueur;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Services rendus, corrections et rapprochement (critères 7.1 à 7.6, 2.3 et 9.1 du Devis, ADR-0043). Le
 * calendrier est celui de l'établissement, les identifiants aléatoires : les essais les remplacent. Les
 * occurrences viennent de la planification, l'autorisation des demandes et des plans, par des ports.
 *
 * <p>La première intervention d'une demande est signalée au module des demandes s'il est actif dans
 * l'établissement : un établissement qui planifie sans tenir ses demandes dans la plateforme n'en a pas.
 */
@Configuration
public class ConfigurationServicesRendus {

    private final SourcesDesServicesRendus sources;
    private final OutilsDesPreuves outils;

    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public ConfigurationServicesRendus(DepotServicesRendus services, OccurrencesPrevues occurrences,
                                       AutorisationsDesServices autorisations,
                                       ConstaterLaPremiereIntervention constatation, GardeDesModules garde,
                                       DepotOrganisation organisation, DepotUsagers usagers,
                                       ConsulterLesReferentiels referentiels, ParametresDEtablissement parametres,
                                       MandatsDesPartenaires mandats, OutilsDesPreuvesBranches preuves) {
        this.sources = new SourcesDesServicesRendus(services,
                new SourcesDesServicesRendus.Ailleurs(occurrences, autorisations,
                        premieresInterventions(constatation, garde), organisation, usagers, mandats),
                referentiels, parametres, UUID::randomUUID, ReglesDesServicesRendusDeLEtablissement.selon(parametres));
        this.outils = preuves.outils();
    }

    /**
     * Ce que les mécanismes à preuve emploient (ADR-0103), injecté d'un bloc pour garder le constructeur court : le
     * registre des fournisseurs de signature, le cache des lieux, l'horloge et l'adresse du géocodeur des routes.
     */
    record OutilsDesPreuvesBranches(OutilsDesPreuves outils) {
    }

    @Bean
    static OutilsDesPreuvesBranches outilsDesPreuvesBranches(FournisseursDeSignatureElectronique fournisseurs,
                                                             DepotLieux lieux, Clock horloge,
                                                             @Value("${telesoin.routes.geocodeur:}") String geocodeur,
                                                             @Value("${telesoin.routes.autorite:}") String autorite,
                                                             SignaturesSurPlace surPlace) {
        OutilsDesPreuves outils = AdaptateursDesPreuves.outils(fournisseurs, lieux, horloge, geocodeur, autorite);
        return new OutilsDesPreuvesBranches(new OutilsDesPreuves(outils.scellement(), outils.lieux(), surPlace));
    }

    /** La signature de l'usager sur place, dans une session du fournisseur de signature (critère 7.6, ADR-0209). */
    @Bean
    public SignatureSurPlaceDeLUsager signatureSurPlaceDeLUsager() {
        return new SignatureSurPlaceDeLUsager(sources, outils);
    }


    static PremieresInterventions premieresInterventions(ConstaterLaPremiereIntervention constatation,
                                                         GardeDesModules garde) {
        CleDeModule demandes = new CleDeModule("demandes");
        return (contexte, demande, debut) -> {
            if (garde.estActif(contexte, demandes)) {
                constatation.constater(contexte, demande, debut);
            }
        };
    }

    /** Critère 8.5 (ADR-0135) : un service déclaré reconnu devient le service rendu de l'occurrence qu'il concerne. */
    @Bean
    public ca.vinaitsolution.telesoin.application.servicerendu.RattacherLesServicesDeclares rattacherLesServicesDeclares(
            ca.vinaitsolution.telesoin.domain.journal.DepotJournal journal) {
        return new ca.vinaitsolution.telesoin.application.servicerendu.RattacherLesServicesDeclares(sources, journal);
    }

    @Bean
    public ConfirmerLesServicesRendus confirmerLesServicesRendus() {
        return new ConfirmerLesServicesRendus(sources, outils);
    }

    /** Les appels qui réalisent une occurrence planifiée (critère 5.8, ADR-0074). */
    @Bean
    public RelierLesAppels relierLesAppels(AppelsTenus appels, DepotLiensDAppel liens) {
        return new RelierLesAppels(sources, appels, liens);
    }

    /** Les consultations consignées qui réalisent une occurrence planifiée (critère 5.8, ADR-0076). */
    @Bean
    public RelierLesConsultations relierLesConsultations(DepotConsultations consultations,
                                                         DepotLiensDeConsultation liens) {
        return new RelierLesConsultations(sources, new ConsultationsTenuesDuDossier(consultations), liens);
    }

    /** Les services rendus dans la chronologie du dossier (critère 3.6, ADR-0042). */
    @Bean
    public ServicesRendusAuDossier servicesRendusAuDossier() {
        return new ServicesRendusAuDossier(sources);
    }

    @Bean
    public CorrigerLesServicesRendus corrigerLesServicesRendus() {
        return new CorrigerLesServicesRendus(sources, outils);
    }

    @Bean
    public RapprocherLesServices rapprocherLesServices(ServicesFactures factures) {
        return new RapprocherLesServices(sources, factures);
    }

    /**
     * Le suivi des interventions (critères 5.6 et 3.5, ADR-0051) : la planification et les consignes en vigueur
     * de la fiche usager, lues par leurs ports.
     */
    @Bean
    public SuivreLesInterventions suivreLesInterventions(InterventionsASuivre interventions,
                                                         ConsignesEnVigueur consignes) {
        return new SuivreLesInterventions(sources, interventions, consignes);
    }
}
