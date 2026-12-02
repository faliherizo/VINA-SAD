package ca.vinaitsolution.telesoin.infrastructure.continuite;

import ca.vinaitsolution.telesoin.application.demande.ConsulterLesDemandes;
import ca.vinaitsolution.telesoin.application.demande.GererLesDemandes;
import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes.VueDemande;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.domain.continuite.ChargeDUnAutreModule;
import ca.vinaitsolution.telesoin.domain.continuite.ElementDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.NatureDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.PerimetreDuTransfert;
import ca.vinaitsolution.telesoin.domain.demande.CategorieDeFile;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Les demandes de services ouvertes confiées à un intervenant, dans un transfert de charge (critère 5.12,
 * ADR-0044). Passe par les cas d'utilisation des demandes : leur portée s'applique, et chaque demande
 * transférée reçoit son événement d'assignation motivé à son historique (ADR-0029). Une demande ne se
 * confie qu'à un membre de son équipe : sinon, elle reste en place, et l'aperçu le dit.
 */
@Component
public class ChargeDesDemandes implements ChargeDUnAutreModule {

    private static final CleDeModule MODULE = new CleDeModule("demandes");

    private final ConsulterLesDemandes consulter;
    private final GererLesDemandes gerer;
    private final DepotOrganisation organisation;
    private final GardeDesModules modules;

    public ChargeDesDemandes(ConsulterLesDemandes consulter, GererLesDemandes gerer, DepotOrganisation organisation,
                             GardeDesModules modules) {
        this.consulter = consulter;
        this.gerer = gerer;
        this.organisation = organisation;
        this.modules = modules;
    }

    @Override
    public NatureDeCharge nature() {
        return NatureDeCharge.DEMANDE;
    }

    /** Le module des demandes est offert, et la personne lit et traite les demandes. */
    @Override
    public boolean estOfferte(ContexteAutorisation contexte) {
        return modules.estActif(contexte, MODULE)
                && contexte.possedePermission("demandes.demandes.consulter", Role.ROLE_TS_INTERVENANT,
                        Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INSCRIPTION)
                && contexte.possedePermission("demandes.demandes.traiter", Role.ROLE_TS_INTERVENANT,
                        Role.ROLE_TS_PILOTAGE);
    }

    /** Les demandes ouvertes confiées à l'intervenant qui part, page après page. */
    @Override
    public List<ElementDeCharge> elements(ContexteAutorisation contexte, PerimetreDuTransfert perimetre) {
        List<ElementDeCharge> elements = new ArrayList<>();
        Page<VueDemande> page;
        int numero = 0;
        do {
            page = consulter.file(contexte,
                    new ConsulterLesDemandes.FiltreDeLaFile(CategorieDeFile.ASSIGNEES.name(), null, null),
                    new Pagination(numero++, Pagination.TAILLE_MAXIMALE));
            page.elements().stream()
                    .filter(demande -> perimetre.sortant().equals(demande.intervenant()))
                    .filter(demande -> perimetre.usager().map(usager -> usager.toString().equals(demande.usager()))
                            .orElse(true))
                    .map(demande -> element(contexte, demande, perimetre.entrant()))
                    .forEach(elements::add);
        } while (page.aUnePageSuivante());
        return elements;
    }

    private ElementDeCharge element(ContexteAutorisation contexte, VueDemande demande, String entrant) {
        ElementDeCharge element = new ElementDeCharge(NatureDeCharge.DEMANDE, UUID.fromString(demande.identifiant()),
                Optional.ofNullable(demande.usager()).map(IdentifiantUsager::de),
                "%s — %s (%s)".formatted(demande.service().libelle(), demande.nomUsager(), demande.libelleEtat()),
                Optional.empty());
        boolean membre = organisation.equipe(contexte, new IdentifiantEquipe(UUID.fromString(
                        demande.equipe().identifiant())))
                .filter(Equipe::estActive).map(equipe -> equipe.compte(entrant)).orElse(false);
        return membre ? element : element.empeche("%s n'est pas membre de l'équipe « %s » qui porte la demande."
                .formatted(entrant, demande.equipe().libelle()));
    }

    @Override
    public void transferer(ContexteAutorisation contexte, ElementDeCharge element, PerimetreDuTransfert perimetre,
                           String motif) {
        gerer.assigner(contexte, element.identifiant().toString(), perimetre.entrant(), motif);
    }
}
