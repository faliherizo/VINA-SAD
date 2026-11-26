package ca.vinaitsolution.telesoin.application.facturation;

import ca.vinaitsolution.telesoin.domain.facturation.ChampDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.ColonneDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.CorrespondanceDesCodes;
import ca.vinaitsolution.telesoin.domain.facturation.DescriptionDeFormat;
import ca.vinaitsolution.telesoin.domain.facturation.EcritureDesValeurs;
import ca.vinaitsolution.telesoin.domain.facturation.EncodageDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.FormatDeDate;
import ca.vinaitsolution.telesoin.domain.facturation.SeparateurDeChamps;
import ca.vinaitsolution.telesoin.domain.facturation.SeparateurDeMilliers;
import ca.vinaitsolution.telesoin.domain.facturation.SeparateurDecimal;
import ca.vinaitsolution.telesoin.domain.facturation.StructureDuFichier;
import ca.vinaitsolution.telesoin.domain.facturation.UniteDeMontant;
import ca.vinaitsolution.telesoin.domain.facturation.UniteFacturee;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * La description d'un format telle que l'écran la saisit et la relit (critère 9.1, ADR-0110), à plat. Le domaine la
 * valide : {@link #description()} refuse ce qui manque ou se contredit.
 */
public record SaisieDeFormat(EncodageDeFacture encodage, SeparateurDeChamps separateur, boolean guillemets,
                             boolean entete, int ignoreesDebut, int ignoreesFin, String ignoreesPrefixe,
                             List<Colonne> colonnes, String date, SeparateurDecimal decimale,
                             SeparateurDeMilliers milliers, boolean dollarTolere, UniteDeMontant montant,
                             UniteFacturee quantite, Map<String, UniteFacturee> unites, Map<String, String> services,
                             Map<String, UUID> prestataires) {

    /** La colonne d'un champ, par son nom ou par sa position. */
    public record Colonne(ChampDeFacture champ, String nom, Integer position) {
    }

    public DescriptionDeFormat description() {
        return new DescriptionDeFormat(new StructureDuFichier(encodage, separateur, guillemets, entete,
                new StructureDuFichier.LignesIgnorees(ignoreesDebut, ignoreesFin, ignoreesPrefixe)), lesColonnes(),
                new EcritureDesValeurs(new FormatDeDate(date), decimale, milliers, dollarTolere, montant, quantite),
                new CorrespondanceDesCodes(unites, services, prestataires));
    }

    public static SaisieDeFormat de(DescriptionDeFormat format) {
        StructureDuFichier structure = format.structure();
        EcritureDesValeurs ecriture = format.ecriture();
        return new SaisieDeFormat(structure.encodage(), structure.separateur(), structure.guillemets(),
                structure.entete(), structure.ignorees().debut(), structure.ignorees().fin(),
                structure.ignorees().prefixe(), format.colonnes().entrySet().stream().map(colonne -> new Colonne(
                colonne.getKey(), colonne.getValue().nom(), colonne.getValue().position())).toList(),
                ecriture.date().motif(), ecriture.decimale(), ecriture.milliers(), ecriture.dollarTolere(),
                ecriture.montant(), ecriture.quantite(), format.codes().unites(), format.codes().services(),
                format.codes().prestataires());
    }

    private Map<ChampDeFacture, ColonneDeFacture> lesColonnes() {
        Map<ChampDeFacture, ColonneDeFacture> retenues = new EnumMap<>(ChampDeFacture.class);
        for (Colonne colonne : colonnes == null ? List.<Colonne>of() : colonnes) {
            if (colonne.champ() == null || retenues.put(colonne.champ(),
                    new ColonneDeFacture(colonne.nom(), colonne.position())) != null) {
                throw new RegleMetierViolee("refus.application.facturation.chaque-champ-facture-seule-colonne",
                        "Chaque champ de la facture a une seule colonne.");
            }
        }
        return retenues;
    }
}
