package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.demande.NatureDeDemande;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.Autorisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.AutorisationsDesServices;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ce qu'autorisent une demande (Liquibase 076) ou un plan (077), dans l'établissement du contexte (critère 7.4,
 * ADR-0043; ADR-0229). Lecture étroite, par projection : la nature et le service d'une demande, le nombre de versions
 * en vigueur d'un plan, rien d'autre.
 *
 * <p>Une demande refusée ou annulée n'autorise rien; une demande reçue, en cours, en attente ou fermée autorise le
 * service qu'elle nomme. Un plan autorise à partir du jour où sa première version entre en vigueur; il nomme le
 * service de sa demande s'il en a une.
 */
@Repository
public class AutorisationsDesServicesJpa implements AutorisationsDesServices {

    private static final Set<String> SANS_AUTORISATION = Set.of(NatureDeDemande.REFUSEE.name(),
            NatureDeDemande.ANNULEE.name());

    private final DemandesDeServiceRepository demandes;
    private final PlansCitesRepository plans;

    public AutorisationsDesServicesJpa(DemandesDeServiceRepository demandes, PlansCitesRepository plans) {
        this.demandes = demandes;
        this.plans = plans;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Autorisation> parLaDemande(ContexteAutorisation contexte, UUID demande) {
        return demandes.natureEtService(demande, contexte.etablissement().code())
                .map(lue -> new Autorisation(!SANS_AUTORISATION.contains(lue.nature()),
                        Optional.of(new IdentifiantValeur(lue.service()))));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Autorisation> parLePlan(ContexteAutorisation contexte, UUID plan, LocalDate jour) {
        return plans.vigueurEtService(plan, contexte.etablissement().code(), jour)
                .map(lu -> new Autorisation(lu.versionsEnVigueur() > 0,
                        Optional.ofNullable(lu.service()).map(IdentifiantValeur::new)));
    }
}
