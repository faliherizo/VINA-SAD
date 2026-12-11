package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartagesDePieces;
import ca.vinaitsolution.telesoin.domain.partenaire.ModificationAAviser;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import ca.vinaitsolution.telesoin.domain.partenaire.PartageDePiece;
import java.util.List;
import java.util.stream.Stream;

/**
 * Une pièce du dossier partagée avec le partenaire, ou retirée du partage (critères 8.2, 8.4 et 8.6; US-617,
 * ADR-0218), relue des partages en ajout seul de ses mandats. L'avis désigne le mandat, jamais la pièce.
 */
public class AvisDesPiecesPartagees implements SourceDesAvis {

    private final DepotPartagesDePieces partages;

    public AvisDesPiecesPartagees(DepotPartagesDePieces partages) {
        this.partages = partages;
    }

    @Override
    public List<ModificationAAviser> modifications(ContexteAutorisation contexte, SuiviDuPartenaire suivi) {
        return partages.desMandats(contexte, suivi.identifiants()).stream()
                .flatMap(AvisDesPiecesPartagees::gestes).toList();
    }

    private static Stream<ModificationAAviser> gestes(PartageDePiece partage) {
        ModificationAAviser partagee = new ModificationAAviser(NatureDAvis.PIECE_PARTAGEE, partage.partenaire(),
                partage.mandat(), partage.le());
        return Stream.concat(Stream.of(partagee), partage.retrait().stream().map(retrait -> new ModificationAAviser(
                NatureDAvis.PIECE_RETIREE_DU_PARTAGE, partage.partenaire(), partage.mandat(), retrait.le())));
    }
}
