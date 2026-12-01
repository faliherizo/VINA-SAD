package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Proposition d'épuration : ce que le calendrier a trouvé échu un jour donné, en attente d'une
 * décision (Devis 16.19, ADR-0036).
 *
 * <p>Rien n'est détruit sur proposition. Seule l'approbation d'une autre personne que celle qui l'a
 * proposée — l'ordonnanceur propose, une personne approuve — produit l'{@link EpurationApprouvee} que
 * le moteur de destruction exige. Une proposition se décide une fois.
 */
public record PropositionDEpuration(Consignation consignation, List<ElementDEpuration> elements,
                                    Optional<DecisionDEpuration> decision) {

    public PropositionDEpuration {
        if (consignation == null || elements == null || decision == null) {
            throw new RegleMetierViolee("refus.domaine.conservation.proposition-epuration-porte-consignation-elements-decision",
                    "Une proposition d'épuration porte sa consignation, ses éléments et sa décision.");
        }
        elements = List.copyOf(elements);
    }

    /** Propose ce qui est échu; une proposition vide n'aurait rien à faire approuver. */
    public static PropositionDEpuration proposer(Consignation consignation, List<ElementDEpuration> elements) {
        if (elements.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.conservation.rien-echu-calendrier-conservation-aucune-epuration-proposer",
                    "Rien n'est échu au calendrier de conservation : aucune épuration à proposer.");
        }
        return new PropositionDEpuration(consignation, elements, Optional.empty());
    }

    public SituationDeLEpuration situation() {
        return decision.map(prise -> prise.approuvee() ? SituationDeLEpuration.APPROUVEE : SituationDeLEpuration.REFUSEE)
                .orElse(SituationDeLEpuration.EN_ATTENTE);
    }

    /**
     * Approuve la proposition : la décision est prise, l'épuration peut s'exécuter.
     *
     * @throws AccesRefuse       si la personne qui approuve est celle qui a proposé
     * @throws RegleMetierViolee si la proposition est déjà décidée
     */
    public EpurationApprouvee approuver(String par, Instant a, Optional<String> motif) {
        exigerEnAttente();
        if (consignation.par().equals(par)) {
            throw new AccesRefuse("refus.domaine.conservation.epuration-approuve-autre-personne-celle-qui-proposee",
                    "Une épuration s'approuve par une autre personne que celle qui l'a proposée.");
        }
        return new EpurationApprouvee(decider(new DecisionDEpuration(true, par, a, motif)));
    }

    /** Refuse la proposition, motif à l'appui; rien n'est détruit. */
    public PropositionDEpuration refuser(String par, Instant a, String motif) {
        exigerEnAttente();
        return decider(new DecisionDEpuration(false, par, a, Optional.ofNullable(motif)));
    }

    private PropositionDEpuration decider(DecisionDEpuration prise) {
        if (prise.a().isBefore(consignation.a())) {
            throw new RegleMetierViolee("refus.domaine.conservation.proposition-decide-avant-avoir-ete-faite",
                    "Une proposition ne se décide pas avant d'avoir été faite.");
        }
        return new PropositionDEpuration(consignation, elements, Optional.of(prise));
    }

    private void exigerEnAttente() {
        if (decision.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.conservation.proposition-epuration-deja-decidee",
                    "Cette proposition d'épuration est déjà décidée : {{canadaFrench}}.",
                    ParametreDeRefus.texte("canadaFrench", String.valueOf(situation().libelle().toLowerCase(java.util.Locale.CANADA_FRENCH))));
        }
    }
}
