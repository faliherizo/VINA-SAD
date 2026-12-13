package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.StringJoiner;

/**
 * Un relevé mensuel clos (entra-id.md, B.4 point 4; US-630, ADR-0250) : figé, horodaté et signé par l'empreinte de
 * ses totaux et de ses lignes.
 *
 * <p><strong>Immuable</strong> : un mois clos ne se recalcule ni ne se réécrit. Une correction s'écrit par un
 * {@link Avoir}. L'empreinte se recalcule à la lecture ({@link #estIntegre()}) : une ligne modifiée en base, hors de
 * l'application, se voit.
 *
 * @param versionDuSel version du sel sous laquelle les pseudonymes des lignes ont été calculés (ADR-0101)
 */
public record ReleveClos(TotauxDuReleve totaux, List<LigneDuReleve> lignes, int versionDuSel,
                         EmpreinteDuReleve empreinte, Instant closLe, String closPar) {

    /** Version de l'écriture canonique : une autre écriture ferait une autre empreinte. */
    static final String CANON = "telesoin-releve-v1";

    public ReleveClos {
        if (totaux == null || empreinte == null || closLe == null || closPar == null || closPar.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.releve-clos-complet",
                    "Un relevé clos porte ses totaux, son empreinte, sa date et son auteur.");
        }
        lignes = List.copyOf(lignes == null ? List.of() : lignes);
    }

    /**
     * Clôt le relevé : ses lignes sont triées, son empreinte calculée.
     *
     * @throws ReleveNonFacturable si le relevé ne porte pas de montant
     */
    public static ReleveClos clore(TotauxDuReleve totaux, List<LigneDuReleve> lignes, int versionDuSel,
                                   Geste geste) {
        if (!totaux.estFacturable()) {
            throw new ReleveNonFacturable(totaux.mois());
        }
        List<LigneDuReleve> triees = new ArrayList<>(lignes);
        triees.sort(Comparator.comparing(ligne -> ligne.pseudonyme().valeur()));
        EmpreinteDuReleve empreinte = EmpreinteDuReleve.de(canonique(totaux, triees, versionDuSel, geste.le()));
        return new ReleveClos(totaux, triees, versionDuSel, empreinte, geste.le(), geste.par());
    }

    /** Vrai si l'empreinte enregistrée est celle des totaux et des lignes tels qu'ils sont lus. */
    public boolean estIntegre() {
        return empreinte.equals(EmpreinteDuReleve.de(canonique(totaux, lignes, versionDuSel, closLe)));
    }

    /** L'écriture canonique du relevé : une ligne par fait, dans un ordre fixe, montants au cent. */
    static String canonique(TotauxDuReleve totaux, List<LigneDuReleve> lignes, int versionDuSel, Instant closLe) {
        StringJoiner texte = new StringJoiner("\n");
        texte.add(CANON);
        texte.add("etablissement=" + totaux.etablissement().code());
        texte.add("mois=" + totaux.mois());
        texte.add("modele=" + totaux.modele());
        texte.add("annee=" + totaux.anneeDuContrat());
        texte.add("grille=" + totaux.versionDeLaGrille());
        texte.add(canonique(totaux.effectifs()));
        texte.add(canonique(totaux.courtTerme()));
        texte.add(canonique(totaux.longTerme()));
        texte.add("total=" + totaux.montantTotal());
        texte.add("sel=" + versionDuSel);
        texte.add("closLe=" + closLe);
        lignes.forEach(ligne -> texte.add(ligne.canonique()));
        return texte.toString();
    }

    private static String canonique(EffectifsDuMois effectifs) {
        return "effectifs=" + effectifs.actifsAuDebut() + ";" + effectifs.nouveaux() + ";" + effectifs.termines() + ";"
                + effectifs.actifsALaFin() + ";" + effectifs.facturablesCourtTerme() + ";"
                + effectifs.facturablesLongTerme() + ";" + effectifs.basculesEnLongTerme();
    }

    private static String canonique(FacturationDuType facturation) {
        CumulAuVolume cumul = facturation.cumul();
        return facturation.type() + "=" + facturation.facturables() + ";" + facturation.coutUnitaireAnnuel() + ";"
                + facturation.montant() + ";" + cumul.usagersMois() + ";" + cumul.volumeAnnuel() + ";"
                + cumul.consommation() + ";" + cumul.ecartAuProrata() + ";" + cumul.alerte();
    }
}
