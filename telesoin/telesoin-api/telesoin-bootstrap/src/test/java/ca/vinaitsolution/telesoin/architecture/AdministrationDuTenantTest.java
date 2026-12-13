package ca.vinaitsolution.telesoin.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.ConfigurationModules;
import ca.vinaitsolution.telesoin.ConfigurationNavigation;
import ca.vinaitsolution.telesoin.ConfigurationRoles;
import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions.Paire;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.identite.PairesDeSeparationDeBase;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.EcranDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.PlanDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.Surface;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-635 (ADR-0240) — le rôle de départ « Administration de l'établissement » détient, par défaut, toute
 * l'administration de l'application, et rien du périmètre clinique.
 *
 * <p>Chaque permission déclarée par un module est classée ici, une fois : administration, périmètre clinique (le
 * dossier d'un usager, ses soins, ses échanges, ce qu'une personne voit de ses usagers) ou autre (pilotage,
 * logistique, rapports agrégés, fonctions communes). Refus par défaut : une permission nouvelle fait échouer l'essai
 * tant qu'elle n'est pas classée — c'est à ce moment qu'on décide si l'administration la reçoit.
 */
@DisplayName("Administration du tenant : toute l'administration, aucun accès clinique (US-635)")
class AdministrationDuTenantTest {

    private static final IdentifiantEtablissement CAPITALE = new IdentifiantEtablissement("SQ-CN");

    /** Ce qu'administre l'établissement : sa structure, ses accès, son paramétrage, sa conformité. */
    static final Set<String> ADMINISTRATION = Set.of(
            "identite.comptes.gerer", "identite.roles.administrer", "identite.licences.consulter",
            "identite.exercice.administrer",
            "referentiel.referentiels.administrer", "referentiel.dictionnaire.consulter",
            "referentiel.dictionnaire.administrer", "rapports.dictionnaire.consulter",
            "plateforme.journal.consulter", "plateforme.parametres.administrer", "plateforme.libelles.administrer",
            "plateforme.gouvernance-ia.consulter", "plateforme.gouvernance-ia.choisir-moteur",
            "plateforme.evenements-securite.consulter", "plateforme.evenements-securite.observer",
            "plateforme.cycles-de-vie.administrer", "plateforme.destructions.consulter",
            "plateforme.soutien.consulter", "plateforme.soutien.decider", "plateforme.billetterie.suivre",
            "plateforme.modules.activer",
            // US-630 (ADR-0250) : les relevés de facturation; le détail n'y paraît que sous pseudonyme.
            "plateforme.facturation-des-usagers.consulter",
            /*
             * Garde des données de l'établissement (FONC-S03, ADR-0083, ADR-0092, ADR-0128) : l'export complet, la
             * relecture d'un paquet d'archive et l'import de démarrage remettent ou versent un paquet; ils ne
             * présentent aucun dossier à l'écran. Leur exposition résiduelle est décrite à l'ADR-0240.
             */
            "plateforme.donnees.exporter", "conservation.archives.consulter", "prise-en-charge.demarrage.importer",
            "conservation.calendrier.consulter", "conservation.calendrier.administrer", "conservation.gels.gerer",
            "conservation.epurations.proposer", "conservation.epurations.approuver",
            "organisation.organisation.consulter", "organisation.organisation.gerer",
            "organisation.points-de-service.consulter", "organisation.rattachements.gerer",
            "organisation.parametres-locaux.administrer",
            "usager.rattachements.gerer", "usager.charge-des-territoires.consulter",
            "telesurveillance.rappels.consulter", "telesurveillance.rappels.regler",
            "telesurveillance.protocoles.consulter", "telesurveillance.protocoles.configurer",
            "questionnaires.questionnaires.consulter", "questionnaires.questionnaires.configurer",
            "questionnaires.versions.retirer",
            "dossier-sante.plans.configurer", "dossier-sante.signatures.configurer",
            "interfaces.suivi.consulter", "interfaces.messages.reprendre",
            "facturation.formats.administrer",
            "partenaires.repertoire.consulter", "partenaires.repertoire.gerer", "partenaires.comptes.rattacher",
            "partenaires.clients-externes.gerer", "partenaires.regles.administrer",
            "objets-connectes.catalogue.consulter", "objets-connectes.console.utiliser");

    /** Le dossier d'un usager, ses soins, ses échanges et ce qu'une personne voit de ses usagers. */
    static final Set<String> PERIMETRE_CLINIQUE = Set.of(
            "dossier-sante.dossier.consulter", "dossier-sante.dossier.consigner", "dossier-sante.allergies.consigner",
            "dossier-sante.domicile.consulter", "dossier-sante.plans.consulter", "dossier-sante.plans.rediger",
            "dossier-sante.plans.confier", "dossier-sante.signatures.consulter", "dossier-sante.signatures.signer",
            "dossier-sante.signatures.cosigner", "dossier-sante.signatures.approuver",
            "dossier-sante.pieces-jointes.consulter", "dossier-sante.pieces-jointes.deposer",
            "telesurveillance.alertes.consulter", "telesurveillance.alertes.traiter",
            "telesurveillance.cohorte.consulter", "telesurveillance.mesures.saisir",
            "telesurveillance.mesures.saisir-pour-autrui", "telesurveillance.suivis.inscrire",
            "telesurveillance.domicile.consulter", "telesurveillance.interpretations.consulter",
            "telesurveillance.interpretations.statuer", "telesurveillance.interpretations.demander",
            "telesurveillance.consentement-aide.gerer",
            "communication.messages.echanger", "communication.messages.ecrire-au-dossier",
            "communication.appels.ouvrir", "communication.appels.participer", "communication.domicile.consulter",
            "communication.echanges.participer", "communication.echanges.animer",
            "usager.usagers.consulter", "usager.usagers.inscrire", "usager.consentements.gerer",
            "usager.consentements.consulter", "usager.fiches.consulter", "usager.fiches.modifier",
            "usager.consignes.consulter", "usager.consignes.gerer", "usager.chronologie.consulter",
            "usager.dossier.exporter", "usager.doublons.gerer", "usager.rsipa.importer",
            "usager.comptes.inviter",
            "questionnaires.questionnaires.repondre", "questionnaires.formulaires.remplir",
            "questionnaires.domicile.consulter",
            "education.fiches.remettre", "education.domicile.consulter", "espace-usager.espace.consulter",
            "ia-assistance.assistant.interroger", "ia-assistance.syntheses.produire",
            "interfaces.messages.lire", "interfaces.situations.traiter",
            "prise-en-charge.taches.consulter", "prise-en-charge.taches.gerer", "prise-en-charge.suivis.gerer",
            "prise-en-charge.suivis.reattribuer",
            "demandes.demandes.consulter", "demandes.demandes.recevoir", "demandes.demandes.traiter",
            "demandes.orientations.gerer", "demandes.listes-d-attente.consulter", "demandes.listes-d-attente.gerer",
            "planification.agenda.consulter", "planification.equipe.consulter",
            "planification.interventions.planifier", "planification.interventions.realiser",
            "planification.continuite.gerer", "planification.conflits.deroger", "planification.traces.reconstituer",
            "services-rendus.services.consulter", "services-rendus.services.confirmer",
            "services-rendus.services.saisir", "services-rendus.corrections.proposer",
            "services-rendus.corrections.approuver", "services-rendus.ecarts.consulter",
            "services-rendus.services.confirmer-pour-un-partenaire",
            "services-rendus.services.recueillir-la-signature-de-l-usager",
            "services-rendus.services.confirmer-par-geolocalisation",
            "services-rendus.services.consigner-un-appel-de-confirmation", "services-rendus.interventions.suivre",
            "charges.cas.consulter", "charges.cas.attribuer",
            "partenaires.mandats.consulter", "partenaires.mandats.gerer", "partenaires.portail.utiliser",
            "terrain.tournee.consulter", "terrain.saisies.synchroniser", "terrain.saisies.reconcilier",
            "objets-connectes.appareils.appairer", "objets-connectes.appareils.consulter",
            "objets-connectes.parc.attribuer",
            "facturation.factures.rapprocher", "rapports.donnees.extraire", "rapports.detail.consulter");

    /** Ni administration ni clinique : pilotage, logistique, rapports agrégés, fonctions communes à tous. */
    static final Set<String> AUTRES = Set.of(
            "identite.profil.modifier", "identite.domicile.consulter", "plateforme.billetterie.demander",
            "plateforme.utilisation.consulter",
            "horaires.mon-horaire.consulter", "horaires.absences.declarer", "horaires.equipe.consulter",
            "horaires.horaires.gerer", "planification.competences.gerer",
            "charges.travail.consulter", "dossier-sante.interventions.compter", "communication.appels.compter",
            "prise-en-charge.taches.compter",
            "rapports.rapports.consulter", "rapports.rapports.produire", "rapports.volumetrie.consulter",
            "rapports.vues.partager", "rapports.analytique.construire", "rapports.cibles.gerer",
            "education.fiches.consulter", "education.fiches.publier",
            "objets-connectes.parc.consulter", "objets-connectes.parc.gerer", "objets-connectes.parc.suivre",
            "objets-connectes.parc.compter");

    /** Communes à toute personne connectée, que le modèle de l'administration porte comme les autres. */
    private static final Set<String> COMMUNES = Set.of("identite.profil.modifier", "plateforme.billetterie.demander");

    private static List<DescripteurDeModule> declarations() throws Exception {
        ConfigurationModules configuration = new ConfigurationModules();
        List<DescripteurDeModule> declarations = new ArrayList<>();
        for (Method methode : ConfigurationModules.class.getMethods()) {
            if (methode.getReturnType() == DescripteurDeModule.class && methode.getParameterCount() == 0) {
                declarations.add((DescripteurDeModule) methode.invoke(configuration));
            }
        }
        return declarations;
    }

    private static Set<String> composables() throws Exception {
        Set<String> toutes = new TreeSet<>();
        declarations().forEach(module -> toutes.addAll(module.permissions()));
        toutes.removeAll(Set.of("plateforme.etablissements.gerer", "plateforme.modules.gerer",
                "plateforme.notes-de-version.rediger", "plateforme.billetterie.traiter"));
        return toutes;
    }

    private static Set<String> administration() {
        return ConfigurationRoles.modeles().stream()
                .filter(modele -> modele.roleDeDepart() == Role.ROLE_TS_ADMINISTRATION)
                .findFirst().map(ModeleDeRole::permissions).orElseThrow();
    }

    @Test
    @DisplayName("chaque permission composable est classée une fois : administration, clinique ou autre")
    void classement() throws Exception {
        Set<String> classees = new HashSet<>();
        for (Set<String> famille : List.of(ADMINISTRATION, PERIMETRE_CLINIQUE, AUTRES)) {
            for (String permission : famille) {
                assertThat(classees.add(permission)).as("« %s » classée deux fois", permission).isTrue();
            }
        }
        Set<String> composables = composables();
        assertThat(new TreeSet<>(composables)).as("permissions à classer").isEqualTo(new TreeSet<>(classees));
    }

    @Test
    @DisplayName("l'administration détient par défaut toute l'administration, et seulement elle")
    void toutLAdministration() {
        Set<String> attendu = new TreeSet<>(ADMINISTRATION);
        attendu.addAll(COMMUNES);
        assertThat(new TreeSet<>(administration())).isEqualTo(attendu);
    }

    @Test
    @DisplayName("l'administration ne détient aucune permission du périmètre clinique")
    void aucunAccesClinique() {
        assertThat(administration()).doesNotContainAnyElementsOf(PERIMETRE_CLINIQUE);
    }

    @Test
    @DisplayName("l'administration ne réunit jamais les deux permissions d'une paire de base (critère 18.8)")
    void separationDesTaches() {
        for (Paire paire : PairesDeSeparationDeBase.PAIRES) {
            assertThat(administration().containsAll(Set.of(paire.une(), paire.autre())))
                    .as("%s / %s", paire.une(), paire.autre()).isFalse();
        }
    }

    @Test
    @DisplayName("chaque écran d'administration s'ouvre à l'administration; aucun écran clinique ne s'y ouvre")
    void ecrans() throws Exception {
        PlanDeNavigation plan = new ConfigurationNavigation()
                .planDeNavigation(CatalogueDesModules.constituer(declarations()));
        ContexteAutorisation admin = new ContexteAutorisation("admin", CAPITALE, Set.of(),
                Set.of(Role.ROLE_TS_ADMINISTRATION)).avecPermissions(administration());
        List<EcranDeNavigation> ouverts = plan.ouverts(Surface.WEB, admin, module -> true);
        List<EcranDeNavigation> tous = plan.ouverts(Surface.WEB, java.util.EnumSet.allOf(Role.class), module -> true);

        int administres = 0;
        for (EcranDeNavigation ecran : tous) {
            if (!ecran.permissions().isEmpty() && ADMINISTRATION.containsAll(ecran.permissions())) {
                assertThat(ouverts).as("écran d'administration %s", ecran.chemin()).contains(ecran);
                administres++;
            }
            if (!ecran.permissions().isEmpty() && PERIMETRE_CLINIQUE.containsAll(ecran.permissions())) {
                assertThat(ouverts).as("écran clinique %s", ecran.chemin()).doesNotContain(ecran);
            }
        }
        assertThat(administres).as("écrans d'administration").isGreaterThanOrEqualTo(30);
        assertThat(ouverts).extracting(EcranDeNavigation::chemin)
                .contains("/organisation", "/horaire-des-rappels", "/questionnaires", "/protocoles",
                        "/parametrage/types-de-plan", "/interfaces", "/formats-de-factures")
                .doesNotContain("/plans-d-intervention", "/cohorte", "/tableau-bord", "/registre-usagers",
                        "/changements-de-situation", "/faits-iclsc", "/extraction");
    }
}
