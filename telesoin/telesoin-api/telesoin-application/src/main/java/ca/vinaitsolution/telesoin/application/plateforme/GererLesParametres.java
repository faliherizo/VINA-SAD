package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotParametres;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ParametresDuModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ValeurDeParametre;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * US-205 (DYN-05) — l'administration de l'établissement fixe les paramètres que déclarent ses
 * modules actifs, avec une date d'effet.
 *
 * <p>Rien ne s'efface : chaque valeur fixée reste à l'historique, avec son auteur. C'est ce qui
 * permet de répondre, des mois plus tard, à « quel délai cible valait le jour de cette demande? ».
 */
public class GererLesParametres {

    private final ParametresDEtablissement parametres;
    private final DepotParametres depot;
    private final Declarations declarations;
    private final GardeDesModules garde;

    /**
     * Ce que déclarent les modules déployés, et de quoi le nommer : l'écran présente chaque module et chaque paramètre
     * par son libellé, jamais par sa clé technique (« archivageDureeMois »). Un choix que la plateforme n'offre pas ne
     * se montre ni ne se fixe (US-636, ADR-0242).
     */
    public record Declarations(CatalogueDesModules catalogue, TraductionDesLibelles traduction,
                               ValeursOffertes offertes) {

        /** Toutes les valeurs déclarées sont offertes. */
        public Declarations(CatalogueDesModules catalogue, TraductionDesLibelles traduction) {
            this(catalogue, traduction, ValeursOffertes.toutes());
        }
    }

    public GererLesParametres(ParametresDEtablissement parametres, DepotParametres depot, Declarations declarations,
                              GardeDesModules garde) {
        this.parametres = parametres;
        this.depot = depot;
        this.declarations = declarations;
        this.garde = garde;
    }

    /** Une valeur fixée, telle que l'historique la montre. */
    public record VueValeur(String cle, String valeur, LocalDate effectifDu, String auteur, Instant saisieA) {
    }

    /** Les paramètres d'un module : leur schéma, les valeurs en vigueur, celles à venir, l'historique. */
    public record VueModule(String module, String libelle, List<VueChamp> champs, Map<String, String> enVigueur,
                            List<VueValeur> aVenir, List<VueValeur> historique) {
    }

    public List<VueModule> lister(ContexteAutorisation contexte) {
        exigerAdministration(contexte);
        LocalDate aujourdHui = parametres.aujourdHui(contexte.etablissement());
        return declarations.catalogue().modules().stream()
                .filter(module -> !module.parametres().champs().isEmpty())
                .filter(module -> garde.estActif(contexte, module.cle()))
                .map(module -> versVue(parametres.charger(contexte.etablissement(), module.cle().valeur()), aujourdHui,
                        module))
                .toList();
    }

    @Journalise(ActeJournalise.FIXER_UN_PARAMETRE)
    public VueValeur fixer(ContexteAutorisation contexte, String module, String cle, String valeur, LocalDate du) {
        exigerAdministration(contexte);
        ParametresDuModule courants = parametres.charger(contexte.etablissement(), module);
        garde.exigerActif(contexte, new ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule(module));
        ValeurDeParametre fixee = courants.fixer(cle, valeur, du, parametres.aujourdHui(contexte.etablissement()),
                contexte.identifiantUtilisateur(), parametres.maintenant());
        declarations.offertes().exigerOfferte(courants.module(), courants.schema().champ(cle).orElseThrow(),
                fixee.valeur());
        depot.ajouter(contexte.etablissement(), fixee);
        return vue(fixee);
    }

    private VueModule versVue(ParametresDuModule module, LocalDate aujourdHui, DescripteurDeModule descripteur) {
        String cle = descripteur.cle().valeur();
        return new VueModule(cle, libelle(descripteur.cleLibelle(), cle),
                champsOfferts(module),
                module.enVigueurLe(aujourdHui).valeurs(),
                module.aVenir(aujourdHui).stream().map(GererLesParametres::vue).toList(),
                module.historique().stream().map(GererLesParametres::vue).toList().reversed());
    }

    /** Les champs du module, nommés par leur libellé, chacun réduit aux choix que la plateforme offre. */
    private List<VueChamp> champsOfferts(ParametresDuModule module) {
        return VueChamp.de(module.schema(), parametre -> libelle("parametre." + parametre + ".libelle", parametre))
                .stream().map(champ -> champ.offrant(declarations.offertes().parmi(module.module(),
                        module.schema().champ(champ.cle()).orElseThrow()))).toList();
    }

    /** Le libellé de la clé; à défaut, la clé elle-même — un module livré sans libellé reste administrable. */
    private String libelle(String cleDeLibelle, String repli) {
        return declarations.traduction().traduire(cleDeLibelle).orElse(repli);
    }

    private static VueValeur vue(ValeurDeParametre valeur) {
        return new VueValeur(valeur.cle(), valeur.valeur(), valeur.effectifDu(), valeur.auteur(), valeur.saisieA());
    }

    private static void exigerAdministration(ContexteAutorisation contexte) {
        contexte.exigerPermission("plateforme.parametres.administrer", Role.ROLE_TS_ADMINISTRATION);
    }
}
