package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.Autorisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.AutorisationsDesServices;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDEcart;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.Rapprochement;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import ca.vinaitsolution.telesoin.domain.servicerendu.VersionDuServiceRendu;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Le rapprochement des occurrences d'une requête (critère 7.4, ADR-0043) : l'autorisation de chaque demande
 * et de chaque plan n'est lue qu'une fois, puis la fonction du domaine compare autorisé, planifié et rendu.
 */
final class Rapprochements {

    private final ContexteAutorisation contexte;
    private final AutorisationsDesServices autorisations;
    private final ReglesDesServicesRendus regles;
    private final Instant maintenant;
    private final Map<String, Optional<Autorisation>> lues = new HashMap<>();

    Rapprochements(AccesAuxServicesRendus acces, ContexteAutorisation contexte) {
        this.contexte = contexte;
        this.autorisations = acces.sources().ailleurs().autorisations();
        this.regles = acces.regles(contexte);
        this.maintenant = acces.maintenant(contexte);
    }

    Set<NatureDEcart> de(OccurrencePrevue prevue, Optional<ServiceRendu> service) {
        return Rapprochement.ecarts(prevue, autorisations(prevue),
                service.map(ServiceRendu::enVigueur).map(VersionDuServiceRendu::constat), regles.tolerance(),
                maintenant);
    }

    private List<Autorisation> autorisations(OccurrencePrevue prevue) {
        List<Autorisation> trouvees = new ArrayList<>(2);
        prevue.demande().flatMap(demande -> lues.computeIfAbsent("demande:" + demande,
                cle -> autorisations.parLaDemande(contexte, demande))).ifPresent(trouvees::add);
        prevue.plan().flatMap(plan -> lues.computeIfAbsent("plan:" + plan + ":" + prevue.jour(),
                cle -> autorisations.parLePlan(contexte, plan, prevue.jour()))).ifPresent(trouvees::add);
        return trouvees;
    }
}
