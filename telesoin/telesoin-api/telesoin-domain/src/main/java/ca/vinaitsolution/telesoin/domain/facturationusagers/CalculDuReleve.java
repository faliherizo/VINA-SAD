package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tenant.ContratDeLicence;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Le relevé mensuel d'un établissement, calculé (entra-id.md, B.2 et B.4; US-630, ADR-0250) : effectifs, usagers
 * facturables par type, montant au prix de l'année du contrat, cumul au regard du volume du bordereau.
 *
 * <p>Fonction pure : mêmes entrées, même relevé. C'est ce qui permet de figer un mois clos par une empreinte et de la
 * recalculer.
 */
public final class CalculDuReleve {

    private CalculDuReleve() {
    }

    /** Les usagers-mois déjà facturés dans l'année du contrat, par les mois clos qui précèdent le relevé. */
    public record CumulAnterieur(long courtTerme, long longTerme) {

        public static final CumulAnterieur AUCUN = new CumulAnterieur(0, 0);

        public long de(TypeDeSuivi type) {
            return type == TypeDeSuivi.COURT_TERME ? courtTerme : longTerme;
        }
    }

    /**
     * @param types type déclaré de chaque épisode; un épisode absent est long terme
     */
    public record Entrees(MoisDeFacturation mois, ContratDeLicence contrat, GrilleDePrix grille,
                          List<SuiviDuMois> suivis, Map<UUID, TypeDeSuivi> types, CumulAnterieur cumulAnterieur) {

        public Entrees {
            if (mois == null || contrat == null || grille == null || cumulAnterieur == null) {
                throw new RegleMetierViolee("refus.domaine.facturationusagers.entrees-du-releve-completes",
                        "Un relevé se calcule pour un mois, sous un contrat et une grille de prix.");
            }
            if (!contrat.etablissement().equals(grille.etablissement())) {
                throw new RegleMetierViolee("refus.domaine.facturationusagers.grille-d-un-autre-etablissement",
                        "La grille de prix appartient à l'établissement du contrat.");
            }
            suivis = List.copyOf(suivis == null ? List.of() : suivis);
            types = Map.copyOf(types == null ? Map.of() : types);
        }
    }

    /** Le relevé calculé : ses totaux, et ses facturables, qui ne quittent l'application que pseudonymisés. */
    public record ReleveCalcule(TotauxDuReleve totaux, List<UsagerFacturable> facturables) {

        public ReleveCalcule {
            facturables = List.copyOf(facturables);
        }
    }

    public static ReleveCalcule calculer(Entrees entrees) {
        PositionDansLeContrat position = PositionDansLeContrat.de(entrees.contrat(), entrees.mois());
        DecompteDesUsagers.Decompte decompte = DecompteDesUsagers.du(entrees.mois(), entrees.suivis(),
                entrees.types());
        FacturationDuType courtTerme = facturation(TypeDeSuivi.COURT_TERME, entrees, position, decompte);
        FacturationDuType longTerme = facturation(TypeDeSuivi.LONG_TERME, entrees, position, decompte);
        Montant total = courtTerme.montant() == null || longTerme.montant() == null ? null
                : courtTerme.montant().plus(longTerme.montant());
        GrilleDePrix grille = entrees.grille();
        TotauxDuReleve totaux = new TotauxDuReleve(grille.etablissement(), entrees.mois(), grille.modele(),
                position.annee(), grille.version(), decompte.effectifs(), courtTerme, longTerme, total);
        return new ReleveCalcule(totaux, decompte.facturables());
    }

    private static FacturationDuType facturation(TypeDeSuivi type, Entrees entrees, PositionDansLeContrat position,
                                                 DecompteDesUsagers.Decompte decompte) {
        GrilleDePrix grille = entrees.grille();
        Optional<PrixDeLItem> prix = grille.prixDe(ItemDuBordereau.pour(type), position.annee());
        int facturables = decompte.effectifs().facturablesDe(type);
        Montant cout = prix.map(PrixDeLItem::coutUnitaireAnnuel).orElse(null);
        Montant montant = cout == null ? null : cout.mensualite(facturables);
        CumulAuVolume cumul = CumulAuVolume.de(entrees.cumulAnterieur().de(type) + facturables,
                prix.map(PrixDeLItem::volume).orElse(null), position.rangDuMois(), grille.seuilDAlerte());
        return new FacturationDuType(type, facturables, cout, montant, cumul);
    }
}
