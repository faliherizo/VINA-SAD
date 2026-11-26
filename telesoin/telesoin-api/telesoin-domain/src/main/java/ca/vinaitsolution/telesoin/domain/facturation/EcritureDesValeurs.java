package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Comment dates et nombres s'écrivent dans un fichier de facture, et ce qu'ils comptent (critère 9.1, ADR-0110). */
public record EcritureDesValeurs(FormatDeDate date, SeparateurDecimal decimale, SeparateurDeMilliers milliers,
                                 boolean dollarTolere, UniteDeMontant montant, UniteFacturee quantite) {

    public EcritureDesValeurs {
        if (date == null || decimale == null || milliers == null || montant == null || quantite == null) {
            throw new RegleMetierViolee("refus.domaine.facturation.format-dit-ecriture-dates-nombres-leurs-unites",
                    "Un format dit l'écriture des dates et des nombres, et leurs unités.");
        }
        if (milliers.seConfondAvec(decimale)) {
            throw new RegleMetierViolee("refus.domaine.facturation.meme-signe-separe-fois-milliers-decimales",
                    "Le même signe ne sépare pas à la fois les milliers et les décimales.");
        }
    }
}
