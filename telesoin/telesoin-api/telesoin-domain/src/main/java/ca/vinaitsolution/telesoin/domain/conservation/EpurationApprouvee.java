package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.donnees.DestructionApprouvee;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.UUID;

/**
 * Une proposition d'épuration approuvée : l'autorisation que le moteur de destruction exige pour
 * détruire le dossier d'un usager hors d'une instruction de l'organisme (ADR-0036), et celle que l'export
 * du dossier exige pour en sceller le paquet d'archive (ADR-0092).
 *
 * <p>Seule {@link PropositionDEpuration#approuver} la construit : la signature du moteur rend
 * impossible une épuration sans approbation.
 */
public final class EpurationApprouvee implements DestructionApprouvee, ArchivageApprouve {

    private final PropositionDEpuration proposition;

    EpurationApprouvee(PropositionDEpuration proposition) {
        this.proposition = proposition;
    }

    /** La proposition, avec sa décision d'approbation. */
    public PropositionDEpuration proposition() {
        return proposition;
    }

    @Override
    public IdentifiantEtablissement etablissement() {
        return proposition.consignation().etablissement();
    }

    @Override
    public String approuveePar() {
        return proposition.decision().orElseThrow().par();
    }

    @Override
    public Instant approuveeA() {
        return proposition.decision().orElseThrow().a();
    }

    @Override
    public String donneePar() {
        return "Épuration %s selon le calendrier de conservation, approuvée par %s"
                .formatted(proposition.consignation().identifiant(), approuveePar());
    }

    /**
     * Seul un élément « dossier de l'usager » à détruire ouvre la destruction du dossier entier : un dossier à
     * archiver ne se détruit pas.
     */
    @Override
    public boolean vise(UUID usager) {
        return proposition.elements().stream()
                .anyMatch(element -> element.viseLeDossier(usager, ActionALEcheance.DETRUIRE));
    }

    /** Seul un élément « dossier de l'usager » à archiver ouvre son paquet d'archive. */
    @Override
    public boolean archive(UUID usager) {
        return proposition.elements().stream()
                .anyMatch(element -> element.viseLeDossier(usager, ActionALEcheance.ARCHIVER));
    }

    @Override
    public boolean viseDesPieces(UUID usager) {
        return proposition.elements().stream().anyMatch(element -> element.objet() == ObjetConserve.PIECES_JOINTES
                && element.usager().filter(usager::equals).isPresent());
    }
}
