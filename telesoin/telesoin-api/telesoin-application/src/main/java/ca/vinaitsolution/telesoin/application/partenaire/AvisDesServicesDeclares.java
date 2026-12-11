package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotServicesDeclares;
import ca.vinaitsolution.telesoin.domain.partenaire.ModificationAAviser;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire;
import java.util.List;

/**
 * La décision de l'établissement sur un service que le partenaire a déclaré — reconnu, ou contesté avec un motif
 * (critères 8.5 et 8.6; US-617, ADR-0218) —, relue des déclarations de ses mandats.
 */
public class AvisDesServicesDeclares implements SourceDesAvis {

    private final DepotServicesDeclares services;

    public AvisDesServicesDeclares(DepotServicesDeclares services) {
        this.services = services;
    }

    @Override
    public List<ModificationAAviser> modifications(ContexteAutorisation contexte, SuiviDuPartenaire suivi) {
        return services.desMandats(contexte, suivi.identifiants()).stream()
                .flatMap(service -> service.decision().stream().map(decision -> decision(service, decision)))
                .toList();
    }

    private static ModificationAAviser decision(ServiceDeclareParLePartenaire service,
                                                ServiceDeclareParLePartenaire.Decision decision) {
        return new ModificationAAviser(decision.reconnu() ? NatureDAvis.SERVICE_DECLARE_RECONNU
                : NatureDAvis.SERVICE_DECLARE_CONTESTE, service.partenaire(), service.mandat(), decision.le());
    }
}
