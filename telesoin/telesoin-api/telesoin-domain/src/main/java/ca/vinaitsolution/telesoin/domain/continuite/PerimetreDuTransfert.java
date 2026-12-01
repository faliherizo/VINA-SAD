package ca.vinaitsolution.telesoin.domain.continuite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Ce qu'un transfert de charge déplace (critères 2.7 et 5.12, ADR-0044) : de l'intervenant qui part à
 * celui qui reçoit, à compter d'une date d'effet, pour un usager — le transfert de son suivi — ou pour
 * toute la charge de l'intervenant — le transfert en bloc.
 */
public record PerimetreDuTransfert(String sortant, String entrant, Optional<IdentifiantUsager> usager,
                                   LocalDate dateDEffet) {

    public PerimetreDuTransfert {
        if (sortant == null || sortant.isBlank() || entrant == null || entrant.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.continuite.transfert-nomme-intervenant-qui-part-celui-qui",
                    "Un transfert nomme l'intervenant qui part et celui qui reçoit.");
        }
        sortant = sortant.strip();
        entrant = entrant.strip();
        if (sortant.equals(entrant)) {
            throw new RegleMetierViolee("refus.domaine.continuite.transfert-va-intervenant-autre",
                    "Un transfert va d'un intervenant à un autre.");
        }
        if (dateDEffet == null) {
            throw new RegleMetierViolee("refus.domaine.continuite.transfert-date-effet",
                    "Un transfert a une date d'effet.");
        }
        usager = usager == null ? Optional.empty() : usager;
    }

    /** Toute la charge de l'intervenant, et non le suivi d'un seul usager. */
    public boolean estEnBloc() {
        return usager.isEmpty();
    }

    /** Refuse une date d'effet passée : ce qui a eu lieu ne change pas de porteur. */
    public void exigerAVenir(LocalDate aujourdHui) {
        if (dateDEffet.isBefore(aujourdHui)) {
            throw new RegleMetierViolee("refus.domaine.continuite.transfert-prend-effet-aujourd-hui-plus-tard",
                    "Un transfert prend effet aujourd'hui ou plus tard, au calendrier de "
                    + "l'établissement.");
        }
    }

    /**
     * Vrai si le transfert déplace cette occurrence : prévue, à venir, à compter de la date d'effet, portée
     * par l'intervenant qui part et, pour un suivi, celle de l'usager.
     */
    public boolean vise(OccurrenceDIntervention occurrence, Instant maintenant) {
        return occurrence.estPrevue()
                && occurrence.intervenants().contains(sortant)
                && !occurrence.jour().isBefore(dateDEffet)
                && !occurrence.periode().debut().isBefore(maintenant)
                && usager.map(vise -> occurrence.usager().filter(vise::equals).isPresent()).orElse(true);
    }
}
