package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.donnees.DestructionApprouvee;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.UUID;

/**
 * Une proposition d'épuration approuvée : l'autorisation que le moteur de destruction exige pour
 * détruire le dossier d'un usager hors d'une instruction de l'organisme (ADR-0036).
 *
 * <p>Seule {@link PropositionDEpuration#approuver} la construit : la signature du moteur rend
 * impossible une épuration sans approbation.
 */
public final class EpurationApprouvee implements DestructionApprouvee {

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

    @Override
    public boolean vise(UUID usager) {
        return proposition.elements().stream().anyMatch(element -> element.usager().filter(usager::equals).isPresent());
    }
}
