package ca.vinaitsolution.telesoin.infrastructure.continuite;

import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.suivi.PriseEnCharge;
import ca.vinaitsolution.telesoin.application.tache.GererLesTaches;
import ca.vinaitsolution.telesoin.domain.continuite.ChargeDUnAutreModule;
import ca.vinaitsolution.telesoin.domain.continuite.ElementDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.NatureDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.PerimetreDuTransfert;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import ca.vinaitsolution.telesoin.domain.tache.EtatTache;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Les tâches ouvertes d'un intervenant, dans un transfert de charge (critère 5.12, ADR-0044). Passe par
 * les cas d'utilisation des tâches : leur portée d'équipe s'applique, et chaque tâche transférée reçoit
 * sa ligne de réassignation motivée à son historique (ADR-0023) et son acte au journal.
 */
@Component
public class ChargeDesTaches implements ChargeDUnAutreModule {

    private static final CleDeModule MODULE = new CleDeModule(PriseEnCharge.MODULE);

    private final GererLesTaches taches;
    private final GardeDesModules modules;

    public ChargeDesTaches(GererLesTaches taches, GardeDesModules modules) {
        this.taches = taches;
        this.modules = modules;
    }

    @Override
    public NatureDeCharge nature() {
        return NatureDeCharge.TACHE;
    }

    /** Le module des tâches est offert, et la personne lit et réassigne les tâches. */
    @Override
    public boolean estOfferte(ContexteAutorisation contexte) {
        return modules.estActif(contexte, MODULE)
                && contexte.possedePermission("prise-en-charge.taches.consulter", Role.ROLE_TS_INTERVENANT,
                        Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PARC)
                && contexte.possedePermission("prise-en-charge.taches.gerer", Role.ROLE_TS_INTERVENANT,
                        Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PARC);
    }

    /** Les tâches à faire et en cours que porte l'intervenant qui part, page après page. */
    @Override
    public List<ElementDeCharge> elements(ContexteAutorisation contexte, PerimetreDuTransfert perimetre) {
        List<ElementDeCharge> elements = new ArrayList<>();
        for (EtatTache ouverte : List.of(EtatTache.A_FAIRE, EtatTache.EN_COURS)) {
            DepotTaches.CritereTaches critere = new DepotTaches.CritereTaches(ouverte,
                    perimetre.usager().orElse(null), perimetre.sortant(), false);
            Page<GererLesTaches.VueTache> page;
            int numero = 0;
            do {
                page = taches.file(contexte, critere, new Pagination(numero++, Pagination.TAILLE_MAXIMALE));
                page.elements().stream().map(ChargeDesTaches::element).forEach(elements::add);
            } while (page.aUnePageSuivante());
        }
        return elements;
    }

    private static ElementDeCharge element(GererLesTaches.VueTache tache) {
        return new ElementDeCharge(NatureDeCharge.TACHE, UUID.fromString(tache.identifiant()),
                Optional.ofNullable(tache.usager()).map(IdentifiantUsager::de),
                "%s — %s, échéance %s".formatted(tache.libelle(), tache.nomUsager(), tache.echeance()),
                Optional.empty());
    }

    @Override
    public void transferer(ContexteAutorisation contexte, ElementDeCharge element, PerimetreDuTransfert perimetre,
                           String motif) {
        taches.reassigner(contexte, element.identifiant().toString(),
                new GererLesTaches.Reassignation(perimetre.entrant(), motif));
    }
}
