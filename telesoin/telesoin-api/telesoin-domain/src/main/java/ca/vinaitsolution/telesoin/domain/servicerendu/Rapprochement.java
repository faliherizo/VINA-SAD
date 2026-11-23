package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Le rapprochement d'une occurrence (critère 7.4 du Devis, ADR-0043) : ce qui était autorisé, ce qui a été
 * planifié et ce qui a été rendu, comparés; les écarts en ressortent. Fonction pure : l'instant et la
 * tolérance sont donnés.
 *
 * <p>Une occurrence annulée à la planification n'attendait plus rien : elle ne fait pas écart. Une
 * intervention sans usager — rencontre, coordination — n'a pas à être autorisée.
 */
public final class Rapprochement {

    private Rapprochement() {
    }

    /**
     * @param autorisations ce qu'autorisent, ce jour-là, la demande et le plan cités par l'intervention
     * @param rendu         le constat qui vaut, si le service a été confirmé
     */
    public static Set<NatureDEcart> ecarts(OccurrencePrevue prevue, List<Autorisation> autorisations,
                                           Optional<ConstatDuService> rendu, Duration tolerance, Instant maintenant) {
        EnumSet<NatureDEcart> ecarts = EnumSet.noneOf(NatureDEcart.class);
        if (prevue.annulee()) {
            return ecarts;
        }
        IdentifiantValeur service = rendu.map(ConstatDuService::service).orElse(prevue.service());
        if (prevue.usager().isPresent()) {
            ecarts.addAll(autorisation(autorisations, service));
        }
        if (rendu.isEmpty()) {
            if (!prevue.periode().fin().isAfter(maintenant)) {
                ecarts.add(NatureDEcart.NON_CONFIRME);
            }
            return ecarts;
        }
        ecarts.addAll(realisation(prevue, rendu.get(), tolerance));
        return ecarts;
    }

    /**
     * Le facturé d'une occurrence (critère 7.4, ADR-0071) : les lignes de factures qui la facturent; une seule qui ne
     * concorde pas fait écart.
     */
    public static Set<NatureDEcart> facturation(List<ServiceFacture> facturees) {
        return facturees.stream().anyMatch(facturee -> !facturee.concorde()) ? Set.of(NatureDEcart.FACTURE_EN_ECART)
                : Set.of();
    }

    private static Set<NatureDEcart> autorisation(List<Autorisation> autorisations, IdentifiantValeur service) {
        List<Autorisation> accordees = autorisations.stream().filter(Autorisation::accordee).toList();
        if (accordees.isEmpty()) {
            return Set.of(NatureDEcart.SANS_AUTORISATION);
        }
        Set<IdentifiantValeur> autorises = accordees.stream().flatMap(accordee -> accordee.service().stream())
                .collect(Collectors.toSet());
        boolean nomme = accordees.stream().allMatch(accordee -> accordee.service().isPresent());
        return nomme && !autorises.contains(service) ? Set.of(NatureDEcart.HORS_AUTORISATION) : Set.of();
    }

    private static Set<NatureDEcart> realisation(OccurrencePrevue prevue, ConstatDuService rendu, Duration tolerance) {
        EnumSet<NatureDEcart> ecarts = EnumSet.noneOf(NatureDEcart.class);
        if (!rendu.nature().estEntierementRealise()) {
            ecarts.add(NatureDEcart.NON_ENTIEREMENT_REALISE);
        }
        if (!rendu.service().equals(prevue.service())) {
            ecarts.add(NatureDEcart.SERVICE_DIFFERENT_DU_PLANIFIE);
        }
        rendu.realisation().map(Realisation::duree)
                .filter(duree -> duree.minus(prevue.duree()).abs().compareTo(tolerance) > 0)
                .ifPresent(duree -> ecarts.add(NatureDEcart.DUREE_DIFFERENTE_DU_PLANIFIE));
        return ecarts;
    }
}
