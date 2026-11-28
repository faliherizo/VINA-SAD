package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.identite.AnnuaireDesAdministrateurs;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotConfigurationsDeFederation;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContacts;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContrats;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.domain.tenant.PreparationDeLEtablissement;
import java.time.LocalDate;
import java.util.List;

/**
 * US-550 (DYN-SA-01 à DYN-SA-05, ADR-0148) — l'exploitation voit, pour un établissement, ce qui est fait et ce qui
 * manque avant de l'ouvrir aux sessions : contrat, administrateur actif, contacts, modules, fournisseur d'identités.
 *
 * <p>Dans le contexte de l'identité, et non du registre : il lit les administrateurs et la fédération, que le module
 * d'identité possède et qui dépend du socle de la plateforme — l'inverse ferait dépendre le socle d'un module.
 *
 * <p>Réservé à l'exploitation. La vue ne dit que « fait » ou « à faire » : ni nom d'administrateur, ni configuration
 * du fournisseur — ce que les panneaux dédiés montrent à qui les ouvre.
 */
public class ConsulterLaPreparation {

    private final DepotEtablissements etablissements;
    private final Sources sources;

    /** Les registres que la liste interroge, chacun pour un point. */
    public record Sources(DepotContrats contrats, AnnuaireDesAdministrateurs administrateurs, DepotContacts contacts,
                          DepotModulesDuTenant modules, CatalogueDesModules catalogue,
                          DepotConfigurationsDeFederation federations, CalendrierDesEtablissements calendrier) {
    }

    public ConsulterLaPreparation(DepotEtablissements etablissements, Sources sources) {
        this.etablissements = etablissements;
        this.sources = sources;
    }

    /** @param manquants clés des points requis qui ne sont pas faits */
    public record VuePreparation(String code, String etat, boolean prete, boolean attendLaMiseEnService,
                                 List<VuePoint> points, List<String> manquants) {

        public VuePreparation {
            points = List.copyOf(points);
            manquants = List.copyOf(manquants);
        }
    }

    public record VuePoint(String cle, boolean requis, boolean fait) {
    }

    public VuePreparation executer(ContexteAutorisation contexte, String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        Etablissement etablissement = etablissements.parIdentifiant(new IdentifiantEtablissement(code))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.identite.preparation-introuvable",
                        "Aucun établissement inscrit sous le code « {{code}} ».", ParametreDeRefus.texte("code", code)));
        IdentifiantEtablissement identifiant = etablissement.identifiant();
        PreparationDeLEtablissement preparation = PreparationDeLEtablissement.evaluer(etablissement.etat(),
                new PreparationDeLEtablissement.Constats(
                        sources.contrats().de(identifiant).isPresent(),
                        sources.administrateurs().administrateursDe(identifiant).stream().anyMatch(CompteUtilisateur::estActif),
                        !sources.contacts().de(identifiant).estVide(),
                        modulesChoisis(identifiant),
                        sources.federations().de(identifiant).filter(ConfigurationDeFederation::active).isPresent()));
        return new VuePreparation(identifiant.code(), etablissement.etat().name(), preparation.estPrete(),
                preparation.attendLaMiseEnService(),
                preparation.points().stream().map(point -> new VuePoint(point.cle(), point.requis(), point.fait())).toList(),
                preparation.manquants());
    }

    /* Un module hors du socle, activé aujourd'hui ou à une date à venir, au jour civil de l'établissement. */
    private boolean modulesChoisis(IdentifiantEtablissement identifiant) {
        LocalDate aujourdHui = sources.calendrier().aujourdHui(identifiant);
        return sources.modules().de(identifiant).activations().values().stream()
                .filter(activation -> !sources.catalogue().estSocle(activation.cle()))
                .anyMatch(activation -> activation.fin().map(aujourdHui::isBefore).orElse(true));
    }
}
