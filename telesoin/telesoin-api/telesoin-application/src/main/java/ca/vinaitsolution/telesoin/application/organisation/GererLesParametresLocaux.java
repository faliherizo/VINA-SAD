package ca.vinaitsolution.telesoin.application.organisation;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.application.plateforme.VueChamp;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.CibleDeSurcharge;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.DepotSurchargesDeParametres;
import ca.vinaitsolution.telesoin.domain.organisation.Localisation;
import ca.vinaitsolution.telesoin.domain.organisation.ParametresLocaux;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.SurchargeDeParametre;
import ca.vinaitsolution.telesoin.domain.organisation.Territoire;
import ca.vinaitsolution.telesoin.domain.organisation.ValeurResolue;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.SchemaDeConfiguration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;

/**
 * Critère 1.3 du Devis (ADR-0024) — l'administration de l'établissement fixe, pour un territoire ou
 * une unité administrative, une valeur distincte de celle de l'établissement, avec une date d'effet.
 *
 * <p>Rien ne s'efface : chaque surcharge reste à l'historique avec son auteur, et revenir à la valeur
 * héritée est une surcharge de plus, sans valeur. On répond ainsi, des mois plus tard, à « quelle
 * charge cible valait pour ce CLSC le jour de ce rapport, et qui l'avait fixée? ».
 */
public class GererLesParametresLocaux {

    private final ParametresDesLieux lieux;
    private final DepotSurchargesDeParametres depot;
    private final DepotOrganisation organisation;
    private final GardeDesModules garde;
    private final Function<String, String> libelle;

    public GererLesParametresLocaux(ParametresDesLieux lieux, DepotSurchargesDeParametres depot,
                                    DepotOrganisation organisation, GardeDesModules garde) {
        this.lieux = lieux;
        this.depot = depot;
        this.organisation = organisation;
        this.garde = garde;
        this.libelle = Function.identity();
    }

    private GererLesParametresLocaux(GererLesParametresLocaux source, Function<String, String> libelle) {
        this.lieux = source.lieux;
        this.depot = source.depot;
        this.organisation = source.organisation;
        this.garde = source.garde;
        this.libelle = libelle;
    }

    /**
     * Le même cas d'utilisation, qui nomme chaque paramètre par son libellé (« parametre.{cle}.libelle »), comme
     * l'écran des paramètres de l'établissement : jamais par sa clé technique (US-613). Un paramètre livré sans
     * libellé garde sa clé.
     */
    public GererLesParametresLocaux nommePar(TraductionDesLibelles traduction) {
        return new GererLesParametresLocaux(this,
                cle -> traduction.traduire("parametre." + cle + ".libelle").orElse(cle));
    }

    /** Ce qu'on demande de fixer; une valeur vide rend le lieu à la valeur héritée. */
    public record CommandeSurcharge(String niveau, String code, String valeur, LocalDate effectifDu) {
    }

    /** Une surcharge telle que l'historique la montre; {@code valeur} absente : retour à l'héritage. */
    public record VueSurcharge(String cle, String valeur, LocalDate effectifDu, String auteur, Instant saisieA) {
    }

    /** Un territoire ou une unité : ce qui y vaut aujourd'hui, et d'où cela vient. */
    public record VueLieu(String niveau, String code, String libelle, boolean actif,
                          List<ValeurResolue> valeurs, List<VueSurcharge> historique, List<VueLieu> unites) {
    }

    public record VueModuleLocal(String module, List<VueChamp> champs, List<ValeurResolue> etablissement,
                                 List<VueLieu> territoires) {
    }

    public List<VueModuleLocal> lister(ContexteAutorisation contexte) {
        exigerAdministration(contexte);
        LocalDate aujourdHui = lieux.aujourdHui(contexte.etablissement());
        List<Territoire> territoires = organisation.territoires(contexte);
        List<PointDeService> unites = organisation.pointsDeService(contexte, null);
        return lieux.modulesLocalisables().stream()
                .filter(module -> garde.estActif(contexte, module.cle()))
                .map(module -> vue(module, lieux.charger(contexte.etablissement(), module.cle().valeur()),
                        aujourdHui, territoires, unites))
                .toList();
    }

    @Journalise(ActeJournalise.SURCHARGER_UN_PARAMETRE)
    public VueSurcharge surcharger(ContexteAutorisation contexte, String module, String cle,
                                   CommandeSurcharge commande) {
        exigerAdministration(contexte);
        garde.exigerActif(contexte, new CleDeModule(module));
        CibleDeSurcharge cible = new CibleDeSurcharge(commande.niveau(), commande.code());
        exigerUnLieuActif(contexte, cible);
        SurchargeDeParametre surcharge = lieux.charger(contexte.etablissement(), module).surcharger(cible, cle,
                commande.valeur(), commande.effectifDu(), lieux.aujourdHui(contexte.etablissement()),
                contexte.identifiantUtilisateur(), lieux.maintenant());
        depot.ajouter(contexte.etablissement(), surcharge);
        return vue(surcharge);
    }

    /*
     * Un lieu désactivé ne reçoit plus de valeur nouvelle : y régler un paramètre laisserait croire
     * qu'il sert encore. Ce qui y a été fixé reste à l'historique, lisible.
     */
    private void exigerUnLieuActif(ContexteAutorisation contexte, CibleDeSurcharge cible) {
        boolean actif = cible.estUneUnite()
                ? organisation.pointDeService(contexte, cible.code()).map(PointDeService::actif)
                        .orElseThrow(() -> new RessourceIntrouvable("refus.application.organisation.unite-introuvable-2",
                                "Unité introuvable : {{cible}}",
                                ParametreDeRefus.texte("cible", String.valueOf(cible.code()))))
                : organisation.territoire(contexte, cible.code()).map(Territoire::actif)
                        .orElseThrow(() -> new RessourceIntrouvable("refus.application.organisation.territoire-introuvable-2",
                                "Territoire introuvable : {{cible}}",
                                ParametreDeRefus.texte("cible", String.valueOf(cible.code()))));
        if (!actif) {
            throw new RegleMetierViolee("refus.application.organisation.desactive-reactivez-avant-regler-parametre",
                    "« {{cible}} » est désactivé : réactivez-le avant d'y régler un paramètre.",
                    ParametreDeRefus.texte("cible", String.valueOf(cible.code())));
        }
    }

    private VueModuleLocal vue(DescripteurDeModule module, ParametresLocaux locaux, LocalDate jour,
                               List<Territoire> territoires, List<PointDeService> unites) {
        SchemaDeConfiguration localisables = new SchemaDeConfiguration(module.parametres().champs().stream()
                .filter(champ -> locaux.localisables().contains(champ.cle())).toList());
        List<VueLieu> desTerritoires = territoires.stream().map(territoire -> new VueLieu(
                CibleDeSurcharge.TERRITOIRE,
                territoire.code(), territoire.libelle(), territoire.actif(),
                locaux.resoudre(jour, Localisation.duTerritoire(territoire.code())),
                historique(locaux, CibleDeSurcharge.territoire(territoire.code())),
                unites.stream().filter(unite -> unite.codeTerritoire().equals(territoire.code()))
                        .map(unite -> vue(locaux, jour, unite)).toList())).toList();
        return new VueModuleLocal(module.cle().valeur(), VueChamp.de(localisables, libelle),
                locaux.deLEtablissementLe(jour), desTerritoires);
    }

    private static VueLieu vue(ParametresLocaux locaux, LocalDate jour, PointDeService unite) {
        return new VueLieu(CibleDeSurcharge.UNITE, unite.code(), unite.libelle(), unite.actif(),
                locaux.resoudre(jour, Localisation.deLUnite(unite)),
                historique(locaux, CibleDeSurcharge.unite(unite.code())), List.of());
    }

    private static List<VueSurcharge> historique(ParametresLocaux locaux, CibleDeSurcharge cible) {
        return locaux.historique(cible).stream().map(GererLesParametresLocaux::vue).toList().reversed();
    }

    private static VueSurcharge vue(SurchargeDeParametre surcharge) {
        return new VueSurcharge(surcharge.cle(), surcharge.valeur().orElse(null), surcharge.effectifDu(),
                surcharge.auteur(), surcharge.saisieA());
    }

    private static void exigerAdministration(ContexteAutorisation contexte) {
        contexte.exigerPermission("organisation.parametres-locaux.administrer", Role.ROLE_TS_ADMINISTRATION);
    }
}
