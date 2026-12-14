package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * La qualité choisie exige une pièce justificative (US-646, attribut « exigeUnePieceJustificative » du référentiel des qualités) : jugement de tutelle, mandat homologué, acte de naissance… La liste exacte des pièces revient à l'organisme (Q-638c).
 */
public class PieceJustificativeExigee extends RegleMetierViolee {

    public PieceJustificativeExigee() {
        super("refus.domaine.usager.piece-justificative-exigee",
                "Cette qualité de représentant exige une pièce justificative : sa nature et sa référence.");
    }
}
