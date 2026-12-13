package ca.vinaitsolution.telesoin.application.facturationusagers;

import ca.vinaitsolution.telesoin.application.facturationusagers.EtablirLesReleves.ReleveEtabli;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDeLigne;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDuMoisClos;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDuReleve;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.facturationusagers.MoisDeFacturation;
import ca.vinaitsolution.telesoin.domain.facturationusagers.ReleveClos;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.ArrayList;
import java.util.List;

/**
 * US-630 (ADR-0250) — le contrôle de la facturation par l'organisme (entra-id.md, B.4 point 5) : l'administration de
 * l'établissement consulte ses relevés, leur détail <strong>sous pseudonymes</strong>, et les exporte.
 *
 * <p>Refus par défaut. Seul l'établissement du contexte est lu — aucun paramètre ne désigne un autre établissement —,
 * il faut la permission {@value #PERMISSION}, et l'exploitation de la plateforme est refusée même si elle la
 * tenait : elle ne voit que des totaux.
 */
public class FacturationDeLEtablissement {

    /** Permission du module « plateforme » qui ouvre le contrôle de la facturation. */
    public static final String PERMISSION = "plateforme.facturation-des-usagers.consulter";

    private static final MoisDeFacturation PREMIER_MOIS = MoisDeFacturation.de("2000-01");
    private static final MoisDeFacturation DERNIER_MOIS = MoisDeFacturation.de("2200-12");

    private final EtablirLesReleves releves;
    private final RedactionsDesReleves redactions;

    public FacturationDeLEtablissement(EtablirLesReleves releves, RedactionsDesReleves redactions) {
        this.releves = releves;
        this.redactions = redactions;
    }

    @Journalise(ActeJournalise.CONSULTER_LA_FACTURATION_DES_USAGERS)
    public VueDuReleve releve(ContexteAutorisation contexte, String mois) {
        exigerLAdministrationDeLEtablissement(contexte);
        ReleveEtabli etabli = releves.totaux(contexte.etablissement(), MoisDeFacturation.de(mois));
        return VueDuReleve.de(etabli.totaux(), etabli.clos(), etabli.avoirs());
    }

    /** Le détail du mois, sous pseudonymes, page par page. */
    @Journalise(ActeJournalise.CONSULTER_LA_FACTURATION_DES_USAGERS)
    public Page<VueDeLigne> lignes(ContexteAutorisation contexte, String mois, Pagination pagination) {
        exigerLAdministrationDeLEtablissement(contexte);
        List<VueDeLigne> lignes = detail(contexte.etablissement(), MoisDeFacturation.de(mois)).lignes();
        int debut = Math.min(pagination.decalage(), lignes.size());
        int fin = Math.min(debut + pagination.taillePage(), lignes.size());
        return Page.de(lignes.subList(debut, fin), pagination, lignes.size());
    }

    /** Les mois clos de l'établissement, du plus récent au plus ancien. */
    public List<VueDuMoisClos> historique(ContexteAutorisation contexte) {
        exigerLAdministrationDeLEtablissement(contexte);
        IdentifiantEtablissement etablissement = contexte.etablissement();
        List<VueDuMoisClos> historique = new ArrayList<>();
        for (ReleveClos releve : releves.clos(etablissement, PREMIER_MOIS, DERNIER_MOIS)) {
            historique.add(0, VueDuMoisClos.de(releve, releves.avoirs(etablissement, releve.totaux().mois())));
        }
        return historique;
    }

    /** Le relevé et son détail pseudonymisé, dans le format demandé. */
    @Journalise(ActeJournalise.EXPORTER_UN_RELEVE_MENSUEL)
    public DocumentExporte exporter(ContexteAutorisation contexte, String mois, FormatDExport format,
                                    LangueDeLibelle langue) {
        exigerLAdministrationDeLEtablissement(contexte);
        return redactions.rediger(format, detail(contexte.etablissement(), MoisDeFacturation.de(mois)).avec(langue));
    }

    /** Le relevé et ses lignes, réunis pour la rédaction. */
    private record Detail(VueDuReleve releve, List<VueDeLigne> lignes) {

        ReleveARediger avec(LangueDeLibelle langue) {
            return ReleveARediger.detaille(releve, lignes, langue);
        }
    }

    private Detail detail(IdentifiantEtablissement etablissement, MoisDeFacturation mois) {
        ReleveEtabli etabli = releves.detaille(etablissement, mois);
        return new Detail(VueDuReleve.de(etabli.totaux(), etabli.clos(), etabli.avoirs()),
                etabli.lignes().stream().map(VueDeLigne::de).toList());
    }

    /*
     * Deux refus, dans cet ordre : l'exploitation de la plateforme, quelle que soit sa permission, puis toute personne
     * sans la permission du contrôle.
     */
    private static void exigerLAdministrationDeLEtablissement(ContexteAutorisation contexte) {
        if (contexte.possede(Role.ROLE_TS_SUPER_ADMIN)) {
            throw new AccesRefuse("refus.application.facturationusagers.exploitation-sans-detail",
                    "L'exploitation de la plateforme ne voit que les totaux : le détail de la facturation, même "
                            + "pseudonymisé, est réservé à l'établissement.");
        }
        contexte.exigerPermission(PERMISSION, Role.ROLE_TS_ADMINISTRATION);
    }
}
