package ca.vinaitsolution.telesoin.application.facturationusagers;

import java.util.List;

/**
 * Le tableau de bord de l'exploitation, tous établissements confondus (entra-id.md, B.4 point 6; US-630, ADR-0250) :
 * la facturation du mois, sa tendance et l'écart au volume prévu. Des totaux seulement.
 *
 * @param montantTotal somme des montants des établissements facturables
 * @param montantNet   la même, avoirs déduits
 */
public record TableauDeBordDeLaFacturation(String mois, List<LigneDuTableau> etablissements, String montantTotal,
                                           String montantNet, List<PointDeTendance> tendance) {

    public TableauDeBordDeLaFacturation {
        etablissements = List.copyOf(etablissements);
        tendance = List.copyOf(tendance);
    }

    /** Ce que le mois donne pour un établissement, ou pourquoi il ne donne rien. */
    public enum Situation { PROVISOIRE, CLOS, SANS_CONTRAT, SANS_GRILLE, HORS_CONTRAT }

    /**
     * @param modele      {@code null} sans grille
     * @param montantNet  {@code null} si le relevé ne porte pas de montant
     */
    public record LigneDuTableau(String etablissement, String nom, Situation situation, String modele,
                                 int facturablesCourtTerme, int facturablesLongTerme, String montantTotal,
                                 String montantNet, Long consommationCourtTerme, Long consommationLongTerme,
                                 boolean alerte) {

        static LigneDuTableau sans(String etablissement, String nom, Situation situation) {
            return new LigneDuTableau(etablissement, nom, situation, null, 0, 0, null, null, null, null, false);
        }
    }

    /** Le montant net clos d'un mois, tous établissements confondus. */
    public record PointDeTendance(String mois, String montantNet) {
    }
}
