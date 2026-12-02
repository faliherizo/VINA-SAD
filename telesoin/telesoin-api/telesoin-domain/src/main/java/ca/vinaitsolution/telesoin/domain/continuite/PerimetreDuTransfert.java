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
 *
 * <p>Un transfert <strong>temporaire</strong> (US-584, ADR-0186) a aussi un dernier jour : il ne déplace que les
 * occurrences jusqu'à ce jour, celui de la fin de l'absence, et la charge des autres modules se rend ensuite à
 * l'intervenant de retour.
 *
 * @param jusquAu dernier jour couvert, compris, pour un transfert temporaire; vide pour un transfert sans terme
 */
public record PerimetreDuTransfert(String sortant, String entrant, Optional<IdentifiantUsager> usager,
                                   LocalDate dateDEffet, Optional<LocalDate> jusquAu) {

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
        jusquAu = jusquAu == null ? Optional.empty() : jusquAu;
        if (jusquAu.filter(dernier -> dernier.isBefore(dateDEffet)).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.continuite.transfert-temporaire-finit-apres-date-effet",
                    "Un transfert temporaire finit au plus tôt le jour de sa date d'effet.");
        }
    }

    /** Un transfert sans terme : la charge reste à l'intervenant qui reçoit. */
    public PerimetreDuTransfert(String sortant, String entrant, Optional<IdentifiantUsager> usager,
                                LocalDate dateDEffet) {
        this(sortant, entrant, usager, dateDEffet, Optional.empty());
    }

    /** Un transfert borné à la période d'une absence (US-584). */
    public boolean estTemporaire() {
        return jusquAu.isPresent();
    }

    /**
     * Le périmètre du retour d'un transfert temporaire : de l'intervenant qui a reçu à celui qui revient, pour le
     * même usager s'il y en avait un, à compter de ce jour, sans terme.
     */
    public PerimetreDuTransfert retour(LocalDate le) {
        return new PerimetreDuTransfert(entrant, sortant, usager, le, Optional.empty());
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
     * Vrai si le transfert déplace cette occurrence : prévue, à venir, à compter de la date d'effet et, s'il est
     * temporaire, jusqu'à son dernier jour, portée par l'intervenant qui part et, pour un suivi, celle de l'usager.
     */
    public boolean vise(OccurrenceDIntervention occurrence, Instant maintenant) {
        return occurrence.estPrevue()
                && occurrence.intervenants().contains(sortant)
                && !occurrence.jour().isBefore(dateDEffet)
                && jusquAu.filter(dernier -> occurrence.jour().isAfter(dernier)).isEmpty()
                && !occurrence.periode().debut().isBefore(maintenant)
                && usager.map(vise -> occurrence.usager().filter(vise::equals).isPresent()).orElse(true);
    }
}
