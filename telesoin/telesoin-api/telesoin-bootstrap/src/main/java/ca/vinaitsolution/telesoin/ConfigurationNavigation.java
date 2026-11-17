package ca.vinaitsolution.telesoin;

import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_ADMINISTRATION;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_EXTRACTION;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_INSCRIPTION;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_INTERVENANT;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_MILIEU_VIE;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_PARC;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_PILOTAGE;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_PROCHE;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_SUPER_ADMIN;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_USAGER;
import static ca.vinaitsolution.telesoin.domain.plateforme.EcranDeNavigation.mobile;
import static ca.vinaitsolution.telesoin.domain.plateforme.EcranDeNavigation.web;

import ca.vinaitsolution.telesoin.application.plateforme.CalculerLaNavigation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.PlanDeNavigation;
import java.time.Clock;
import java.time.ZoneId;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Écrans de la version déployée, rattachés à leur module (US-105, DYN-09, FONC-T06).
 *
 * <p>Les rôles déclarés ici sont ceux qu'applique la sécurité des adresses que chaque écran appelle;
 * ils remplaceront par des permissions de module avec les rôles dynamiques (US-204). Le libellé,
 * le regroupement et l'ordre restent à l'interface : ce sont des choix de présentation.
 */
@Configuration
public class ConfigurationNavigation {

    private static final String TELESURVEILLANCE = "telesurveillance";
    private static final String OBJETS_CONNECTES = "objets-connectes";
    private static final String RAPPORTS = "rapports";
    private static final String PLATEFORME = "plateforme";

    @Bean
    public PlanDeNavigation planDeNavigation(CatalogueDesModules catalogue) {
        return PlanDeNavigation.constituer(catalogue, List.of(
                web("/mon-suivi", "espace-usager", ROLE_TS_USAGER),
                web("/mes-acces", "espace-usager", ROLE_TS_PROCHE, ROLE_TS_MILIEU_VIE),
                web("/messagerie", "communication", ROLE_TS_USAGER, ROLE_TS_PROCHE, ROLE_TS_MILIEU_VIE,
                        ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE),
                web("/tableau-bord", TELESURVEILLANCE, ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE),
                web("/cohorte", TELESURVEILLANCE, ROLE_TS_INSCRIPTION, ROLE_TS_INTERVENANT,
                        ROLE_TS_PILOTAGE),
                web("/registre-usagers", "usager", ROLE_TS_INSCRIPTION, ROLE_TS_INTERVENANT,
                        ROLE_TS_PILOTAGE),
                web("/interpretations", "dossier-sante", ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE),
                web("/taches", TELESURVEILLANCE, ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE,
                        ROLE_TS_INSCRIPTION, ROLE_TS_PARC),
                web("/protocoles", TELESURVEILLANCE, ROLE_TS_PILOTAGE),
                web("/horaire-des-rappels", "communication", ROLE_TS_PILOTAGE, ROLE_TS_INTERVENANT,
                        ROLE_TS_INSCRIPTION),
                web("/organisation", "organisation", ROLE_TS_PILOTAGE, ROLE_TS_INTERVENANT,
                        ROLE_TS_INSCRIPTION),
                web("/questionnaires", "questionnaires", ROLE_TS_PILOTAGE),
                web("/parc", OBJETS_CONNECTES, ROLE_TS_PARC, ROLE_TS_INTERVENANT, ROLE_TS_PILOTAGE),
                web("/objets-connectes", OBJETS_CONNECTES, ROLE_TS_PARC, ROLE_TS_INTERVENANT,
                        ROLE_TS_PILOTAGE, ROLE_TS_INSCRIPTION),
                web("/integration", OBJETS_CONNECTES, ROLE_TS_PARC, ROLE_TS_PILOTAGE,
                        ROLE_TS_INTERVENANT, ROLE_TS_INSCRIPTION),
                web("/console-objets", OBJETS_CONNECTES, ROLE_TS_PARC, ROLE_TS_INTERVENANT,
                        ROLE_TS_PILOTAGE, ROLE_TS_ADMINISTRATION),
                web("/utilisation", RAPPORTS, ROLE_TS_PILOTAGE, ROLE_TS_EXTRACTION),
                web("/rapports", RAPPORTS, ROLE_TS_PILOTAGE, ROLE_TS_EXTRACTION),
                web("/extraction", RAPPORTS, ROLE_TS_EXTRACTION, ROLE_TS_PILOTAGE),
                web("/administration", "identite", ROLE_TS_ADMINISTRATION),
                web("/journal", PLATEFORME, ROLE_TS_ADMINISTRATION, ROLE_TS_PILOTAGE),
                web("/referentiels", "referentiel", ROLE_TS_ADMINISTRATION),
                web("/roles", "identite", ROLE_TS_ADMINISTRATION),
                web("/parametres", PLATEFORME, ROLE_TS_ADMINISTRATION),
                web("/cycles-de-vie", PLATEFORME, ROLE_TS_ADMINISTRATION),
                web("/gouvernance-ia", PLATEFORME, ROLE_TS_ADMINISTRATION),
                web("/evenements-de-securite", PLATEFORME, ROLE_TS_ADMINISTRATION),
                web("/donnees", PLATEFORME, ROLE_TS_ADMINISTRATION),
                web("/destructions", PLATEFORME, ROLE_TS_ADMINISTRATION),
                // FONC-S12 : la version servie et les notes de livraison, pour tout compte.
                web("/nouveautes", PLATEFORME, Role.values()),
                web("/exploitation", PLATEFORME, ROLE_TS_SUPER_ADMIN),
                web("/exploitation/modules", PLATEFORME, ROLE_TS_SUPER_ADMIN),
                web("/exploitation/evenements-de-securite", PLATEFORME, ROLE_TS_SUPER_ADMIN),
                web("/exploitation/destructions", PLATEFORME, ROLE_TS_SUPER_ADMIN),
                web("/exploitation/modeles-de-parametrage", "modele", ROLE_TS_SUPER_ADMIN),
                mobile("taches", TELESURVEILLANCE, ROLE_TS_USAGER, ROLE_TS_PROCHE, ROLE_TS_MILIEU_VIE),
                mobile("questionnaires", "questionnaires", ROLE_TS_USAGER, ROLE_TS_PROCHE,
                        ROLE_TS_MILIEU_VIE),
                mobile("messages", "communication", ROLE_TS_USAGER, ROLE_TS_PROCHE, ROLE_TS_MILIEU_VIE),
                mobile("sante", "dossier-sante", ROLE_TS_USAGER, ROLE_TS_PROCHE, ROLE_TS_MILIEU_VIE),
                mobile("fiches", "education", ROLE_TS_USAGER, ROLE_TS_PROCHE, ROLE_TS_MILIEU_VIE),
                mobile("compte", "identite", ROLE_TS_USAGER, ROLE_TS_PROCHE, ROLE_TS_MILIEU_VIE)));
    }

    /* Même fuseau que la garde des modules : le menu et l'API basculent au même instant. */
    @Bean
    public CalculerLaNavigation calculerLaNavigation(PlanDeNavigation plan,
                                                     CatalogueDesModules catalogue,
                                                     DepotModulesDuTenant depot, Clock horloge,
                                                     @Value("${telesoin.fuseau-horaire:America/Toronto}")
                                                     ZoneId fuseau) {
        return new CalculerLaNavigation(plan, catalogue, depot, horloge.withZone(fuseau));
    }
}
