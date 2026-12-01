package ca.vinaitsolution.telesoin.application.chronologie;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.chronologie.ChronologieDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.ComplementDElement;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.FiltreDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.HistoriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.ModificationDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.PeriodeDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.Prestation;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.Signalement;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLHistorique;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLaChronologie;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Chronologie unifiée et historique du dossier d'un usager (critères 3.4 et 3.6 du Devis, ADR-0042).
 *
 * <p><strong>Assembleur, non magasin</strong>. Chaque rubrique est lue par sa source, réalisée dans le
 * module qui la tient, avec la permission et la portée de ce module : la chronologie ne lit aucune table
 * d'un autre module et ne recopie rien. Un module inactif pour l'établissement n'est pas lu; une rubrique
 * que la personne n'a pas le droit de lire n'apparaît pas, sans refuser le reste.
 *
 * <p><strong>Accès</strong>. La vue elle-même exige sa permission, l'usager dans l'établissement (sinon
 * « introuvable ») et la portée d'équipe de cette permission (FONC-T01). Une seule trace au journal par
 * lecture, l'usager nommé (ADR-0031) : les sources ne journalisent pas, elles sont lues sous cette trace.
 *
 * <p><strong>Période</strong>. Les jours de l'écran sont ceux du calendrier de l'établissement : « du 3 au
 * 5 » retient du 3 à minuit au 6 à minuit, à l'heure de l'établissement (DYN-05).
 */
public class ConsulterLeDossierChronologique {

    static final String CONSULTER = "usager.chronologie.consulter";

    private final Sources sources;
    private final Acces acces;

    /**
     * @param chronologie les sources de la chronologie, une par module qui tient une rubrique
     * @param historique  les sources de l'historique des modifications
     */
    public record Sources(List<SourceDeLaChronologie> chronologie, List<SourceDeLHistorique> historique) {

        public Sources {
            chronologie = List.copyOf(chronologie);
            historique = List.copyOf(historique);
        }
    }

    /**
     * @param modulesOfferts les modules actifs pour l'établissement du contexte, ce jour-là
     */
    public record Acces(DepotUsagers usagers, PorteeDAccesAuDossier portee, CalendrierDesEtablissements calendrier,
                        Function<ContexteAutorisation, Predicate<CleDeModule>> modulesOfferts) {
    }

    public ConsulterLeDossierChronologique(Sources sources, Acces acces) {
        this.sources = sources;
        this.acces = acces;
    }

    /**
     * Les filtres tels que l'écran les envoie; tous facultatifs.
     *
     * @param rubriques codes de {@link RubriqueDuDossier}; toutes si vide
     * @param du        premier jour retenu, au calendrier de l'établissement
     * @param au        dernier jour retenu, compris
     * @param auteur    identifiant du compte qui a consigné
     * @param equipe    équipe qui répond de l'élément (chronologie seulement)
     * @param texte     texte cherché dans le titre, le détail et les compléments
     * @param service   identifiant du service que l'élément porte (chronologie seulement)
     * @param acte      identifiant d'un acte réalisé que l'élément compte (chronologie seulement)
     */
    public record Criteres(Set<String> rubriques, LocalDate du, LocalDate au, String auteur, UUID equipe,
                           String texte, String service, String acte) {

        public static final Criteres AUCUN = new Criteres(Set.of(), null, null, null, null, null, null, null);

        /** Les critères d'avant le service et l'acte. */
        public Criteres(Set<String> rubriques, LocalDate du, LocalDate au, String auteur, UUID equipe,
                        String texte) {
            this(rubriques, du, au, auteur, equipe, texte, null, null);
        }
    }

    public record VueRubrique(String code, String libelle) {
    }

    /** Un service ou un acte cité au dossier, tel que l'écran le propose en filtre et l'affiche. */
    public record VueValeur(String identifiant, String libelle) {
    }

    public record VueComplement(String nature, String texte, String auteur, Instant consigneA) {
    }

    /**
     * @param signalements libellés des signalements (« Note tardive », « Rectifiée depuis »…), dans l'ordre
     * @param lieA         identifiant de l'élément de la même rubrique auquel il renvoie
     * @param service      le service que l'élément porte; absent s'il n'en porte pas
     * @param actes        les actes réalisés qu'il compte
     */
    public record VueElement(String identifiant, String rubrique, String rubriqueLibelle, String titre,
                             String detail, Instant effetA, Instant consigneA, String auteur, String equipe,
                             List<String> signalements, List<VueComplement> complements, String lieA,
                             VueValeur service, List<VueValeur> actes) {
    }

    public record VueModification(String identifiant, String rubrique, String rubriqueLibelle, String objet,
                                  List<String> changements, String auteur, Instant consigneeA) {
    }

    /**
     * Une page, et ce que l'écran propose en filtre : les rubriques que l'établissement offre aujourd'hui,
     * puis les services et les actes que portent les éléments lisibles de ce dossier — proposer un service
     * absent du dossier ne mènerait qu'à une page vide.
     */
    public record Resultat<T>(Page<T> page, List<VueRubrique> rubriques, List<VueValeur> services,
                              List<VueValeur> actes) {

        /** L'historique : ses modifications ne portent ni service ni acte. */
        public Resultat(Page<T> page, List<VueRubrique> rubriques) {
            this(page, rubriques, List.of(), List.of());
        }
    }

    @Journalise(ActeJournalise.CONSULTER_LA_CHRONOLOGIE_DU_DOSSIER)
    public Resultat<VueElement> chronologie(ContexteAutorisation contexte, IdentifiantUsager usager,
                                            Criteres criteres, Pagination pagination) {
        exigerLAcces(contexte, usager);
        FiltreDuDossier filtre = filtre(contexte, criteres, Optional.ofNullable(criteres.equipe()),
                new FiltreDuDossier.Objet(Optional.ofNullable(criteres.texte()),
                        Optional.ofNullable(criteres.service()), Optional.ofNullable(criteres.acte())));
        Predicate<CleDeModule> offerts = acces.modulesOfferts().apply(contexte);
        List<SourceDeLaChronologie> lues = sources.chronologie().stream()
                .filter(source -> offerts.test(source.module())).toList();
        List<ElementDeChronologie> rendus = lues.stream()
                .flatMap(source -> source.elements(contexte, usager).stream()).toList();
        Page<VueElement> page = ChronologieDuDossier.reunir(rendus).page(filtre, pagination)
                .transformer(ConsulterLeDossierChronologique::vue);
        return new Resultat<>(page, rubriques(lues.stream().flatMap(source -> source.rubriques().stream())),
                valeurs(rendus.stream().flatMap(element -> element.prestation().service().stream())),
                valeurs(rendus.stream().flatMap(element -> element.prestation().actes().stream())));
    }

    @Journalise(ActeJournalise.CONSULTER_L_HISTORIQUE_DU_DOSSIER)
    public Resultat<VueModification> historique(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                Criteres criteres, Pagination pagination) {
        exigerLAcces(contexte, usager);
        // Une modification est imputée à une personne, non à une équipe, et ne porte ni service ni acte : ces
        // filtres ne s'y appliquent pas.
        FiltreDuDossier filtre = filtre(contexte, criteres, Optional.empty(),
                FiltreDuDossier.Objet.texte(Optional.ofNullable(criteres.texte())));
        Predicate<CleDeModule> offerts = acces.modulesOfferts().apply(contexte);
        List<SourceDeLHistorique> lues = sources.historique().stream()
                .filter(source -> offerts.test(source.module())).toList();
        List<ModificationDuDossier> rendues = lues.stream()
                .flatMap(source -> source.modifications(contexte, usager).stream()).toList();
        Page<VueModification> page = HistoriqueDuDossier.reunir(rendues).page(filtre, pagination)
                .transformer(ConsulterLeDossierChronologique::vue);
        return new Resultat<>(page, rubriques(lues.stream().flatMap(source -> source.rubriques().stream())));
    }

    private void exigerLAcces(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission("usager.chronologie.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        acces.usagers().parIdentifiant(contexte, usager)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.chronologie.usager-introuvable",
                        "Usager introuvable."));
        acces.portee().exiger(contexte, CONSULTER, usager);
    }

    private FiltreDuDossier filtre(ContexteAutorisation contexte, Criteres criteres, Optional<UUID> equipe,
                                   FiltreDuDossier.Objet objet) {
        ZoneId fuseau = acces.calendrier().horlogeDe(contexte.etablissement()).getZone();
        PeriodeDuDossier periode = new PeriodeDuDossier(
                Optional.ofNullable(criteres.du()).map(jour -> jour.atStartOfDay(fuseau).toInstant()),
                Optional.ofNullable(criteres.au()).map(jour -> jour.plusDays(1).atStartOfDay(fuseau).toInstant()));
        return new FiltreDuDossier(rubriques(criteres.rubriques()), periode,
                new FiltreDuDossier.Provenance(Optional.ofNullable(criteres.auteur()),
                        equipe.map(IdentifiantEquipe::new)), objet);
    }

    private static Set<RubriqueDuDossier> rubriques(Set<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return Set.of();
        }
        Set<RubriqueDuDossier> rubriques = EnumSet.noneOf(RubriqueDuDossier.class);
        for (String code : codes) {
            rubriques.add(Arrays.stream(RubriqueDuDossier.values()).filter(rubrique -> rubrique.name().equals(code))
                    .findFirst().orElseThrow(() -> new RegleMetierViolee("refus.application.chronologie.rubrique-dossier-inconnue",
                            "Rubrique du dossier inconnue : {{code}}",
                            ParametreDeRefus.texte("code", String.valueOf(code)))));
        }
        return rubriques;
    }

    private static List<VueRubrique> rubriques(Stream<RubriqueDuDossier> offertes) {
        return offertes.collect(Collectors.toCollection(() -> EnumSet.noneOf(RubriqueDuDossier.class))).stream()
                .sorted(Comparator.comparing(Enum::ordinal))
                .map(rubrique -> new VueRubrique(rubrique.name(), rubrique.libelle())).toList();
    }

    /** Les valeurs citées, une fois chacune, par ordre de libellé. */
    private static List<VueValeur> valeurs(Stream<Prestation.Valeur> citees) {
        Map<String, Prestation.Valeur> uniques = new LinkedHashMap<>();
        citees.forEach(valeur -> uniques.putIfAbsent(valeur.identifiant(), valeur));
        return uniques.values().stream().sorted(Comparator.comparing(Prestation.Valeur::libelle))
                .map(ConsulterLeDossierChronologique::vue).toList();
    }

    private static VueValeur vue(Prestation.Valeur valeur) {
        return new VueValeur(valeur.identifiant(), valeur.libelle());
    }

    private static VueElement vue(ElementDeChronologie element) {
        ElementDeChronologie.Imputation imputation = element.imputation();
        return new VueElement(element.reference().identifiant(), element.rubrique().name(),
                element.rubrique().libelle(), element.contenu().titre(), element.contenu().detail(),
                imputation.effetA(), imputation.consigneA(), imputation.auteur(),
                imputation.equipe().map(equipe -> equipe.valeur().toString()).orElse(null),
                element.annotations().signalements().stream().map(Signalement::libelle).toList(),
                element.annotations().complements().stream().map(ConsulterLeDossierChronologique::vue).toList(),
                element.annotations().lieA().orElse(null),
                element.prestation().service().map(ConsulterLeDossierChronologique::vue).orElse(null),
                element.prestation().actes().stream().map(ConsulterLeDossierChronologique::vue).toList());
    }

    private static VueComplement vue(ComplementDElement complement) {
        return new VueComplement(complement.nature(), complement.texte(), complement.auteur(),
                complement.consigneA());
    }

    private static VueModification vue(ModificationDuDossier modification) {
        return new VueModification(modification.reference().identifiant(), modification.rubrique().name(),
                modification.rubrique().libelle(), modification.description().objet(),
                modification.description().changements(), modification.auteur(), modification.consigneeA());
    }
}
