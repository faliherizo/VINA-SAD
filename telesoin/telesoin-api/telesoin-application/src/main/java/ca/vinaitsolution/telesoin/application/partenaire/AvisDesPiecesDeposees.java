package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPiecesDeposees;
import ca.vinaitsolution.telesoin.domain.partenaire.ModificationAAviser;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire;
import java.util.List;

/**
 * La décision de l'établissement sur une pièce que le partenaire a déposée — acceptée, ou refusée avec un motif
 * (critères 8.4 et 8.6; US-617, ADR-0218) —, relue des dépôts en ajout seul de ses mandats.
 */
public class AvisDesPiecesDeposees implements SourceDesAvis {

    private final DepotPiecesDeposees depots;

    public AvisDesPiecesDeposees(DepotPiecesDeposees depots) {
        this.depots = depots;
    }

    @Override
    public List<ModificationAAviser> modifications(ContexteAutorisation contexte, SuiviDuPartenaire suivi) {
        return depots.desMandats(contexte, suivi.identifiants()).stream()
                .flatMap(depot -> depot.decision().stream().map(decision -> decision(depot, decision))).toList();
    }

    private static ModificationAAviser decision(PieceDeposeeParLePartenaire depot,
                                                PieceDeposeeParLePartenaire.Decision decision) {
        return new ModificationAAviser(decision.acceptee() ? NatureDAvis.DEPOT_ACCEPTE : NatureDAvis.DEPOT_REFUSE,
                depot.partenaire(), depot.mandat(), decision.le());
    }
}
