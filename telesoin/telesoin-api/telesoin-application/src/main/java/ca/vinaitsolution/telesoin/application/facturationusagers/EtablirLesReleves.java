package ca.vinaitsolution.telesoin.application.facturationusagers;

import ca.vinaitsolution.telesoin.domain.cles.SelDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.facturationusagers.Avoir;
import ca.vinaitsolution.telesoin.domain.facturationusagers.CalculDuReleve;
import ca.vinaitsolution.telesoin.domain.facturationusagers.ContratAbsent;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotAvoirs;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotRelevesClos;
import ca.vinaitsolution.telesoin.domain.facturationusagers.Geste;
import ca.vinaitsolution.telesoin.domain.facturationusagers.GrilleDePrix;
import ca.vinaitsolution.telesoin.domain.facturationusagers.GrilleDePrixAbsente;
import ca.vinaitsolution.telesoin.domain.facturationusagers.LigneDuReleve;
import ca.vinaitsolution.telesoin.domain.facturationusagers.MoisDeFacturation;
import ca.vinaitsolution.telesoin.domain.facturationusagers.MoisDejaClos;
import ca.vinaitsolution.telesoin.domain.facturationusagers.PositionDansLeContrat;
import ca.vinaitsolution.telesoin.domain.facturationusagers.ReleveClos;
import ca.vinaitsolution.telesoin.domain.facturationusagers.SuiviDuMois;
import ca.vinaitsolution.telesoin.domain.facturationusagers.TotauxDuReleve;
import ca.vinaitsolution.telesoin.domain.facturationusagers.TypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.facturationusagers.UsagerPseudonymise;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.ContratDeLicence;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Le relevé mensuel d'un établissement, établi pour les deux publics (US-630, ADR-0250) : relu s'il est clos, calculé
 * sinon.
 *
 * <p>Service de la couche application, sans contrôle d'accès : les cas d'utilisation qui l'appellent décident. Chaque
 * méthode prend l'établissement en premier paramètre, ce qui restreint la base à lui seul (ADR-0090).
 *
 * <p>Le cumul de l'année du contrat additionne les <strong>mois clos</strong> qui précèdent le relevé : un mois
 * provisoire n'est pas encore une facture.
 */
public class EtablirLesReleves {

    private final SourcesDuReleve sources;
    private final DepotRelevesClos clos;
    private final DepotAvoirs avoirs;

    public EtablirLesReleves(SourcesDuReleve sources, DepotRelevesClos clos, DepotAvoirs avoirs) {
        this.sources = sources;
        this.clos = clos;
        this.avoirs = avoirs;
    }

    /**
     * Un relevé, son état et ses avoirs.
     *
     * @param lignes vide quand on ne demande que les totaux
     */
    public record ReleveEtabli(TotauxDuReleve totaux, List<LigneDuReleve> lignes, Optional<ReleveClos> clos,
                               List<Avoir> avoirs) {

        public ReleveEtabli {
            lignes = List.copyOf(lignes);
            avoirs = List.copyOf(avoirs);
        }
    }

    /** Les totaux du mois, sans détail : aucun pseudonyme n'est calculé. */
    public ReleveEtabli totaux(IdentifiantEtablissement etablissement, MoisDeFacturation mois) {
        Optional<ReleveClos> releveClos = clos.de(etablissement, mois);
        TotauxDuReleve totaux = releveClos.map(ReleveClos::totaux)
                .orElseGet(() -> calculer(etablissement, mois).totaux());
        return new ReleveEtabli(totaux, List.of(), releveClos, avoirs.du(etablissement, mois));
    }

    /** Les totaux et le détail pseudonymisé : celui du relevé clos, ou celui du calcul, sous le sel en vigueur. */
    public ReleveEtabli detaille(IdentifiantEtablissement etablissement, MoisDeFacturation mois) {
        Optional<ReleveClos> releveClos = clos.de(etablissement, mois);
        if (releveClos.isPresent()) {
            return new ReleveEtabli(releveClos.get().totaux(), releveClos.get().lignes(), releveClos,
                    avoirs.du(etablissement, mois));
        }
        CalculDuReleve.ReleveCalcule calcule = calculer(etablissement, mois);
        return new ReleveEtabli(calcule.totaux(), pseudonymiser(calcule, sources.sels().courant(etablissement)),
                Optional.empty(), avoirs.du(etablissement, mois));
    }

    /**
     * Clôt le mois : le relevé est calculé, pseudonymisé, figé par son empreinte et ajouté.
     *
     * @throws MoisDejaClos si le mois l'est déjà
     */
    public ReleveClos clore(IdentifiantEtablissement etablissement, MoisDeFacturation mois, Geste geste) {
        if (clos.de(etablissement, mois).isPresent()) {
            throw new MoisDejaClos(mois);
        }
        CalculDuReleve.ReleveCalcule calcule = calculer(etablissement, mois);
        SelDePseudonymisation sel = sources.sels().courant(etablissement);
        ReleveClos releve = ReleveClos.clore(calcule.totaux(), pseudonymiser(calcule, sel), sel.version(), geste);
        clos.ajouter(releve);
        return releve;
    }

    /** Les avoirs émis sur ce mois. */
    public List<Avoir> avoirs(IdentifiantEtablissement etablissement, MoisDeFacturation mois) {
        return avoirs.du(etablissement, mois);
    }

    /** Les relevés clos de ces mois, du plus ancien au plus récent. */
    public List<ReleveClos> clos(IdentifiantEtablissement etablissement, MoisDeFacturation premier,
                                 MoisDeFacturation dernier) {
        return clos.entre(etablissement, premier, dernier);
    }

    private CalculDuReleve.ReleveCalcule calculer(IdentifiantEtablissement etablissement, MoisDeFacturation mois) {
        ContratDeLicence contrat = sources.contrats().de(etablissement)
                .orElseThrow(() -> new ContratAbsent(etablissement.code()));
        GrilleDePrix grille = sources.grilles().enVigueur(etablissement)
                .orElseThrow(() -> new GrilleDePrixAbsente(etablissement.code()));
        List<SuiviDuMois> suivis = sources.suivis().lire(etablissement, mois);
        return CalculDuReleve.calculer(new CalculDuReleve.Entrees(mois, contrat, grille, suivis,
                sources.types().enVigueur(etablissement, suivis.stream().map(SuiviDuMois::episode).toList()),
                cumulAnterieur(etablissement, contrat, mois)));
    }

    private CalculDuReleve.CumulAnterieur cumulAnterieur(IdentifiantEtablissement etablissement,
                                                         ContratDeLicence contrat, MoisDeFacturation mois) {
        PositionDansLeContrat position = PositionDansLeContrat.de(contrat, mois);
        if (position.rangDuMois() == 1) {
            return CalculDuReleve.CumulAnterieur.AUCUN;
        }
        List<TotauxDuReleve> precedents = clos.entre(etablissement, position.premierMoisDeLAnnee(mois),
                mois.precedent()).stream().map(ReleveClos::totaux).toList();
        return new CalculDuReleve.CumulAnterieur(somme(precedents, TypeDeSuivi.COURT_TERME),
                somme(precedents, TypeDeSuivi.LONG_TERME));
    }

    private static long somme(List<TotauxDuReleve> releves, TypeDeSuivi type) {
        return releves.stream().mapToLong(totaux -> totaux.effectifs().facturablesDe(type)).sum();
    }

    private static List<LigneDuReleve> pseudonymiser(CalculDuReleve.ReleveCalcule calcule,
                                                     SelDePseudonymisation sel) {
        return calcule.facturables().stream()
                .map(facturable -> new LigneDuReleve(UsagerPseudonymise.de(facturable.usager(), sel),
                        facturable.type(), facturable.basculeEnLongTerme()))
                .sorted(Comparator.comparing(ligne -> ligne.pseudonyme().valeur()))
                .toList();
    }
}
