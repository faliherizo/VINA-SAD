package ca.vinaitsolution.telesoin.application.libelle;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.CleDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.DepotSurchargesDeLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.ParametresDInterpolation;
import ca.vinaitsolution.telesoin.domain.libelle.SurchargeDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.SurchargesDeLibelles;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.text.Normalizer;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Critère 1.2 du Devis (ADR-0087) — l'administration de l'établissement renomme les écrans et les
 * menus de l'interface, par clé de traduction et par langue, sans livraison du fournisseur.
 *
 * <p>Les fichiers {@code i18n} livrés restent la référence : une surcharge ne vaut que pour
 * l'établissement qui l'a saisie, et revenir au libellé livré est une surcharge de plus, sans valeur.
 * Rien ne s'efface : l'historique dit qui a renommé quoi, et quand. L'interface lit les libellés
 * effectifs à son chargement : une surcharge s'applique sans redémarrage.
 */
public class GererLesLibellesDeLInterface {

    static final String ADMINISTRER = "plateforme.libelles.administrer";

    /** Les clés de l'écran de connexion : les seules qui se lisent sans session (ADR-0120). */
    static final String AVANT_CONNEXION = "ecran.connexion.";

    private final CatalogueDesLibelles catalogue;
    private final DepotSurchargesDeLibelles depot;
    private final Clock horloge;

    public GererLesLibellesDeLInterface(CatalogueDesLibelles catalogue, DepotSurchargesDeLibelles depot,
                                        Clock horloge) {
        this.catalogue = catalogue;
        this.depot = depot;
        this.horloge = horloge;
    }

    /** Un libellé dans une langue : la valeur livrée, la surcharge en vigueur s'il y en a une, ses paramètres. */
    public record VueTraduction(String langue, String livre, String surcharge, String auteur, Instant saisieA,
                                List<String> parametres) {
    }

    /** Une clé de l'interface et ses traductions, une par langue livrée. */
    public record VueLibelle(String cle, List<VueTraduction> traductions) {
    }

    /** Une surcharge telle que l'historique la montre; {@code valeur} absente : retour au libellé livré. */
    public record VueSurcharge(String cle, String langue, String valeur, String auteur, Instant saisieA) {
    }

    /**
     * Les clés de l'interface, avec leur valeur livrée et leur surcharge, par langue.
     *
     * @param recherche texte cherché dans la clé, les valeurs livrées et les surcharges, sans égard aux
     *                  accents ni à la casse; tout, s'il est vide
     */
    public List<VueLibelle> lister(ContexteAutorisation contexte, String recherche) {
        exigerAdministration(contexte);
        SurchargesDeLibelles surcharges = charger(contexte);
        String cherche = normaliser(recherche == null ? "" : recherche.strip());
        return catalogue.cles().stream()
                .map(cle -> vue(surcharges, cle))
                .filter(vue -> cherche.isEmpty() || correspond(vue, cherche))
                .toList();
    }

    /** L'historique d'une clé, toutes langues, de la plus récente à la plus ancienne. */
    public List<VueSurcharge> historique(ContexteAutorisation contexte, String cle) {
        exigerAdministration(contexte);
        CleDeLibelle connue = catalogue.exigerCle(new CleDeLibelle(cle));
        return charger(contexte).historique(connue).stream().map(GererLesLibellesDeLInterface::vue).toList()
                .reversed();
    }

    @Journalise(ActeJournalise.SURCHARGER_UN_LIBELLE)
    public VueSurcharge surcharger(ContexteAutorisation contexte, String cle, String langue, String valeur) {
        exigerAdministration(contexte);
        SurchargeDeLibelle surcharge = charger(contexte).surcharger(new CleDeLibelle(cle), new LangueDeLibelle(langue),
                valeur, contexte.identifiantUtilisateur(), Instant.now(horloge));
        depot.ajouter(contexte.etablissement(), surcharge);
        return vue(surcharge);
    }

    @Journalise(ActeJournalise.RETABLIR_UN_LIBELLE)
    public VueSurcharge retablir(ContexteAutorisation contexte, String cle, String langue) {
        exigerAdministration(contexte);
        SurchargeDeLibelle retour = charger(contexte).retablir(new CleDeLibelle(cle), new LangueDeLibelle(langue),
                contexte.identifiantUtilisateur(), Instant.now(horloge));
        depot.ajouter(contexte.etablissement(), retour);
        return vue(retour);
    }

    /**
     * Les libellés qu'affiche l'interface de la personne connectée, dans la langue demandée — le
     * français si elle n'est pas livrée. Toute personne authentifiée les lit : ce sont les noms des
     * écrans et des menus de son établissement, sans donnée de quiconque.
     *
     * @param etiquette langue de la requête ({@code Accept-Language})
     */
    public Map<String, String> effectifs(ContexteAutorisation contexte, String etiquette) {
        Map<String, String> effectifs = new TreeMap<>();
        charger(contexte).effectifs(servie(etiquette)).forEach((cle, valeur) -> effectifs.put(cle.valeur(), valeur));
        return effectifs;
    }

    /**
     * Les libellés de l'écran de connexion, lus sans session (ADR-0120) : les valeurs <strong>livrées</strong>
     * des seules clés {@code ecran.connexion.*}, dans la langue demandée — le français si elle n'est pas
     * livrée. Avant la connexion, l'établissement n'est pas connu : aucune surcharge n'est rendue, et rien
     * d'autre que les textes que le fournisseur publie avec l'application ne sort.
     *
     * @param etiquette langue de la requête ({@code Accept-Language})
     */
    public Map<String, String> avantConnexion(String etiquette) {
        LangueDeLibelle langue = servie(etiquette);
        Map<String, String> livres = new TreeMap<>();
        catalogue.cles().stream().filter(cle -> cle.valeur().startsWith(AVANT_CONNEXION))
                .forEach(cle -> livres.put(cle.valeur(), catalogue.livre(cle, langue)));
        return livres;
    }

    private LangueDeLibelle servie(String etiquette) {
        LangueDeLibelle demandee = LangueDeLibelle.depuisEtiquette(etiquette);
        return catalogue.langues().contains(demandee) ? demandee : LangueDeLibelle.FRANCAIS;
    }

    private SurchargesDeLibelles charger(ContexteAutorisation contexte) {
        return new SurchargesDeLibelles(catalogue, depot.historique(contexte.etablissement()));
    }

    private VueLibelle vue(SurchargesDeLibelles surcharges, CleDeLibelle cle) {
        return new VueLibelle(cle.valeur(), catalogue.langues().stream().map(langue -> {
            String livre = catalogue.livre(cle, langue);
            Optional<SurchargeDeLibelle> enVigueur = surcharges.enVigueur(cle, langue);
            return new VueTraduction(langue.code(), livre, enVigueur.flatMap(SurchargeDeLibelle::valeur).orElse(null),
                    enVigueur.map(SurchargeDeLibelle::auteur).orElse(null),
                    enVigueur.map(SurchargeDeLibelle::saisieA).orElse(null),
                    List.copyOf(ParametresDInterpolation.de(livre)));
        }).toList());
    }

    private static boolean correspond(VueLibelle vue, String cherche) {
        return normaliser(vue.cle()).contains(cherche) || vue.traductions().stream().anyMatch(traduction ->
                normaliser(traduction.livre()).contains(cherche)
                        || (traduction.surcharge() != null && normaliser(traduction.surcharge()).contains(cherche)));
    }

    private static String normaliser(String texte) {
        return Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .replace('’', '\'').toLowerCase(Locale.ROOT);
    }

    private static VueSurcharge vue(SurchargeDeLibelle surcharge) {
        return new VueSurcharge(surcharge.cle().valeur(), surcharge.langue().code(), surcharge.valeur().orElse(null),
                surcharge.auteur(), surcharge.saisieA());
    }

    private static void exigerAdministration(ContexteAutorisation contexte) {
        contexte.exigerPermission(ADMINISTRER, Role.ROLE_TS_ADMINISTRATION);
    }
}
