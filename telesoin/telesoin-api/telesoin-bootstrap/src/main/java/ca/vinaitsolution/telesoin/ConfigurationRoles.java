package ca.vinaitsolution.telesoin;

import static ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole.de;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_ADMINISTRATION;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_EXTRACTION;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_INSCRIPTION;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_INTERVENANT;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_MILIEU_VIE;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_PARC;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_PILOTAGE;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_PROCHE;
import static ca.vinaitsolution.telesoin.domain.partage.Role.ROLE_TS_USAGER;

import ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles;
import ca.vinaitsolution.telesoin.application.identite.GererLesRoles;
import ca.vinaitsolution.telesoin.application.identite.ResoudreLesPermissions;
import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.identite.DepotAttributionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotRolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Rôles de départ (ADR-0007, DYN-04) : l'équivalent, en permissions, de chaque rôle codé d'un
 * établissement.
 *
 * <p>Pour une permission que vérifie un cas d'utilisation, les modèles qui la contiennent doivent
 * être exactement les rôles de départ que cite la vérification — {@code PermissionsDesModelesTest}
 * le contrôle. C'est ce qui garde le comportement constant pendant la migration. Les autres
 * permissions décrivent ce que chaque rôle fait aujourd'hui; elles serviront à mesure que les
 * vérifications par rôle codé seront remplacées.
 */
@Configuration
public class ConfigurationRoles {

    private static final String PROFIL = "identite.profil.modifier";
    private static final String MESSAGES = "communication.messages.echanger";
    private static final String ESPACE = "espace-usager.espace.consulter";

    public static List<ModeleDeRole> modeles() {
        return List.of(
                de(ROLE_TS_INTERVENANT, "Intervenant", true, PROFIL, MESSAGES,
                        "telesurveillance.alertes.consulter", "telesurveillance.alertes.traiter",
                        "telesurveillance.cohorte.consulter", "telesurveillance.taches.gerer",
                        "telesurveillance.mesures.saisir", "dossier-sante.dossier.consulter",
                        "dossier-sante.dossier.consigner", "dossier-sante.interpretations.statuer",
                        "usager.usagers.consulter", "usager.consentements.gerer", "education.fiches.remettre",
                        "communication.appels.ouvrir", "communication.rappels.regler",
                        "organisation.organisation.consulter", "objets-connectes.appareils.appairer",
                        "ia-assistance.assistant.interroger", "ia-assistance.syntheses.produire",
                        "questionnaires.formulaires.remplir"),
                de(ROLE_TS_INSCRIPTION, "Inscription", true, PROFIL, "usager.usagers.consulter",
                        "usager.usagers.inscrire", "usager.consentements.gerer", "telesurveillance.cohorte.consulter",
                        "telesurveillance.taches.gerer", "organisation.organisation.consulter",
                        "communication.rappels.regler", "objets-connectes.appareils.appairer"),
                de(ROLE_TS_PILOTAGE, "Pilotage clinique", true, PROFIL, MESSAGES, "plateforme.journal.consulter",
                        "telesurveillance.alertes.consulter", "telesurveillance.cohorte.consulter",
                        "telesurveillance.protocoles.configurer", "telesurveillance.taches.gerer",
                        "questionnaires.questionnaires.configurer", "organisation.organisation.consulter",
                        "organisation.organisation.gerer", "education.fiches.publier", "dossier-sante.dossier.consulter",
                        "communication.rappels.regler", "rapports.rapports.produire", "rapports.donnees.extraire"),
                de(ROLE_TS_PARC, "Parc d'appareils", true, PROFIL, "objets-connectes.parc.gerer",
                        "objets-connectes.appareils.appairer", "telesurveillance.taches.gerer"),
                de(ROLE_TS_EXTRACTION, "Extraction", true, PROFIL, "rapports.rapports.produire",
                        "rapports.donnees.extraire"),
                de(ROLE_TS_ADMINISTRATION, "Administration de l'établissement", true, PROFIL,
                        "identite.comptes.gerer", "identite.roles.administrer", "referentiel.referentiels.administrer",
                        "plateforme.journal.consulter", "plateforme.parametres.administrer",
                        "plateforme.gouvernance-ia.consulter", "plateforme.evenements-securite.consulter",
                        "plateforme.evenements-securite.observer", "plateforme.donnees.exporter",
                        "plateforme.cycles-de-vie.administrer", "plateforme.destructions.consulter"),
                de(ROLE_TS_USAGER, "Usager", false, PROFIL, MESSAGES, ESPACE,
                        "questionnaires.questionnaires.repondre", "telesurveillance.mesures.saisir",
                        "ia-assistance.assistant.interroger"),
                de(ROLE_TS_PROCHE, "Proche aidant", false, PROFIL, MESSAGES, ESPACE),
                de(ROLE_TS_MILIEU_VIE, "Milieu de vie", true, PROFIL, MESSAGES, ESPACE,
                        "telesurveillance.mesures.saisir"));
    }

    @Bean
    public CatalogueDesPermissions catalogueDesPermissions(CatalogueDesModules modules) {
        return CatalogueDesPermissions.depuis(modules);
    }

    @Bean
    public ChargementDesRoles chargementDesRoles(DepotRolesDEtablissement depot) {
        return new ChargementDesRoles(modeles(), depot, UUID::randomUUID);
    }

    @Bean
    public ResoudreLesPermissions resoudreLesPermissions(ChargementDesRoles roles,
                                                         DepotAttributionsDeRoles attributions) {
        return new ResoudreLesPermissions(roles, attributions);
    }

    @Bean
    public GererLesRoles gererLesRoles(ChargementDesRoles roles, DepotAttributionsDeRoles attributions,
                                       DepotComptes comptes, CatalogueDesPermissions catalogue) {
        return new GererLesRoles(roles, attributions, comptes, catalogue);
    }
}
