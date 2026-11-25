package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.facturation.GererLesFormatsDeFacture;
import ca.vinaitsolution.telesoin.application.facturation.RapprocherLesFactures;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.facturation.DepotFactures;
import ca.vinaitsolution.telesoin.domain.facturation.DepotFormatsDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.DepotTarifs;
import ca.vinaitsolution.telesoin.domain.facturation.FaitsDeFacturation;
import ca.vinaitsolution.telesoin.domain.facturation.ServicesConnus;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartenaires;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ca.vinaitsolution.telesoin.application.facturation.FaitsAvecLesServicesDeclares;
import ca.vinaitsolution.telesoin.domain.facturation.ServicesDeclaresReconnus;

/** La facturation des prestataires (critère 9.1, ADR-0067, ADR-0110) : tarifs, factures, décision, formats d'import. */
@Configuration
public class ConfigurationFacturation {

    static final String MODULE = "facturation";

    @Bean
    public RapprocherLesFactures rapprocherLesFactures(DepotFactures factures, DepotTarifs tarifs,
                                                       FaitsDeFacturation faits, DepotPartenaires partenaires,
                                                       DepotFormatsDeFacture formats, ParametresDEtablissement parametres,
                                                       Clock horloge, ServicesDeclaresReconnus declares) {
        // Critère 8.5 (ADR-0119) : les services déclarés hors plan et reconnus comptent si l'établissement le règle.
        FaitsDeFacturation avecDeclares = new FaitsAvecLesServicesDeclares(faits, declares, etablissement -> parametres
                .enVigueur(etablissement, MODULE).valeur(FaitsAvecLesServicesDeclares.PARAMETRE)
                .map(Boolean::parseBoolean).orElse(false));
        return new RapprocherLesFactures(new RapprocherLesFactures.Registres(factures, tarifs, avecDeclares, partenaires,
                formats),
                parametres::fuseau, horloge, UUID::randomUUID);
    }

    /** Les grilles tarifaires importées (US-469) : services de l'établissement par code ou code externe. */
    @Bean
    public ca.vinaitsolution.telesoin.application.facturation.ImporterLesGrillesTarifaires importerLesGrillesTarifaires(
            ca.vinaitsolution.telesoin.domain.facturation.DepotGrillesTarifaires grilles, DepotPartenaires partenaires,
            ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels referentiels, Clock horloge) {
        return new ca.vinaitsolution.telesoin.application.facturation.ImporterLesGrillesTarifaires(
                new ca.vinaitsolution.telesoin.application.facturation.ImporterLesGrillesTarifaires.Registres(grilles,
                        partenaires, etablissement -> servicesParCode(referentiels.referentiel(etablissement,
                        "service-offert").valeurs())), horloge, UUID::randomUUID);
    }

    /** Chaque service par son code et, s'il en a un, son code externe. */
    static java.util.Map<String, ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur> servicesParCode(
            java.util.List<ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel> valeurs) {
        java.util.Map<String, ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur> parCode =
                new java.util.HashMap<>();
        for (ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel valeur : valeurs) {
            parCode.put(valeur.code(), valeur.id());
            if (valeur.codeExterne() != null && !valeur.codeExterne().isBlank()) {
                parCode.put(valeur.codeExterne(), valeur.id());
            }
        }
        return parCode;
    }

    @Bean
    public GererLesFormatsDeFacture gererLesFormatsDeFacture(DepotFormatsDeFacture formats,
                                                             DepotPartenaires partenaires, ServicesConnus services,
                                                             Clock horloge) {
        return new GererLesFormatsDeFacture(new GererLesFormatsDeFacture.Registres(formats, partenaires, services),
                horloge, UUID::randomUUID);
    }
}
