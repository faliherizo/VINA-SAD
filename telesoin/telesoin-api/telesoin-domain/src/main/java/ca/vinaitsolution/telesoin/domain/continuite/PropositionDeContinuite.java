package ca.vinaitsolution.telesoin.domain.continuite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Ce que la continuité propose pour une absence selon le seuil de son type (US-584, critères 2.7, 5.5, 5.11 et
 * 5.12 du Devis, ADR-0186) : au-delà du seuil, le transfert temporaire de la charge pour la période de l'absence;
 * jusqu'au seuil, la réaffectation occurrence par occurrence.
 *
 * <p>Le jour en cours reste toujours traité à l'occurrence, même pour une longue absence : ses interventions sont
 * déjà en route ou attendues dans l'heure, et les confier en bloc à quelqu'un qui n'a pas préparé sa journée
 * créerait plus de ruptures qu'il n'en évite — c'est la « période en cours » que les réponses de l'addenda 7 (Q7)
 * d'Urgences-santé excluent du remplacement de long terme. Les jours passés ne se proposent plus.
 *
 * <p>Une proposition n'est jamais un geste : le pilotage la confirme par le transfert ou les remplacements, qui
 * gardent chacun leur trace.
 *
 * @param absence      tous les jours de l'absence, ceux qui sont passés compris : la durée se juge sur le tout
 * @param aLOccurrence les jours à réaffecter une intervention à la fois, s'il en reste
 * @param enTransfert  les jours que le transfert temporaire couvrirait, s'il est proposé
 */
public record PropositionDeContinuite(JoursDAbsence absence, SeuilDeTransfertTemporaire seuil, VoieDeContinuite voie,
                                      Optional<JoursDAbsence> aLOccurrence, Optional<JoursDAbsence> enTransfert) {

    public PropositionDeContinuite {
        if (absence == null || seuil == null || voie == null) {
            throw new RegleMetierViolee("refus.domaine.continuite.proposition-absence-seuil-voie",
                    "Une proposition de continuité nomme l'absence, le seuil de son type et la voie proposée.");
        }
        aLOccurrence = aLOccurrence == null ? Optional.empty() : aLOccurrence;
        enTransfert = enTransfert == null ? Optional.empty() : enTransfert;
    }

    /** La proposition pour une absence encore en cours ou à venir, au jour de l'établissement. */
    public static PropositionDeContinuite pour(JoursDAbsence absence, SeuilDeTransfertTemporaire seuil,
                                               LocalDate aujourdHui) {
        if (absence.au().isBefore(aujourdHui)) {
            throw new RegleMetierViolee("refus.domaine.continuite.absence-terminee-rien-proposer",
                    "Cette absence est terminée : il n'y a plus rien à proposer.");
        }
        LocalDate premierRestant = absence.du().isBefore(aujourdHui) ? aujourdHui : absence.du();
        LocalDate premierTransferable = absence.du().isAfter(aujourdHui) ? absence.du() : aujourdHui.plusDays(1);
        if (!seuil.estDepassePar(absence.nombre()) || premierTransferable.isAfter(absence.au())) {
            return new PropositionDeContinuite(absence, seuil, VoieDeContinuite.REAFFECTATION_A_L_OCCURRENCE,
                    Optional.of(new JoursDAbsence(premierRestant, absence.au())), Optional.empty());
        }
        Optional<JoursDAbsence> aujourdHuiSeul = premierRestant.equals(aujourdHui)
                ? Optional.of(new JoursDAbsence(aujourdHui, aujourdHui)) : Optional.empty();
        return new PropositionDeContinuite(absence, seuil, VoieDeContinuite.TRANSFERT_TEMPORAIRE, aujourdHuiSeul,
                Optional.of(new JoursDAbsence(premierTransferable, absence.au())));
    }
}
