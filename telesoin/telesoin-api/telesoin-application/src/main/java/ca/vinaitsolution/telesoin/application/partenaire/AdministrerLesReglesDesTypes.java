package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueChoix;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.CategoriesDesPieces;
import ca.vinaitsolution.telesoin.domain.partenaire.DossierPourLesPiecesDeposees.Categorie;
import ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.PlageDAcces;
import ca.vinaitsolution.telesoin.domain.partenaire.ReferentielsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.ReglesDuTypeDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.RenseignementDuDossier;
import ca.vinaitsolution.telesoin.domain.partenaire.SecondFacteurExige;
import ca.vinaitsolution.telesoin.domain.partenaire.VersionDesReglesDuType;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * L'administration des règles et accès propres à chaque type de prestataire (critère 8.3 du Devis, ADR-0141).
 * L'établissement règle, pour chacun de ses types, les fonctions du portail, les renseignements et catégories de pièces
 * que ses partenaires voient, la durée maximale d'un mandat, le second facteur, les plages d'accès, le nombre maximal de
 * comptes et l'approbation des services déclarés. Chaque changement publie une version signée et motivée, en ajout
 * seul; un type jamais réglé a les règles fermées.
 *
 * <p>Rien n'est deviné : chaque condition est saisie explicitement — « sans limite » est un choix, jamais un oubli.
 */
public class AdministrerLesReglesDesTypes {

    static final String ADMINISTRER = "partenaires.regles.administrer";

    private final AccesAuxPartenaires acces;
    private final CategoriesDesPieces categories;

    public AdministrerLesReglesDesTypes(SourcesDesPartenaires sources, CategoriesDesPieces categories) {
        this.acces = new AccesAuxPartenaires(sources);
        this.categories = categories;
    }

    /** Une plage d'accès : jours ({@code MONDAY} à {@code SUNDAY}), première et dernière minute ({@code HH:MM}). */
    public record CommandePlage(List<String> jours, String debut, String fin) {
    }

    /**
     * Les règles saisies. Une durée ou un nombre de comptes absent veut dire « sans limite »; le second facteur exigé
     * (une valeur de {@link SecondFacteurExige}, jamais « aucun », ADR-0234) et l'approbation des services déclarés
     * sont obligatoires.
     */
    public record CommandeRegles(List<String> fonctions, List<String> renseignements, List<UUID> piecesVisibles,
                                 List<UUID> piecesDeposables, Integer dureeMaximaleDuMandat, String secondFacteur,
                                 List<CommandePlage> plages, Integer comptesMaximum,
                                 Boolean approbationDesServicesDeclares, String motif) {
    }

    public record VuePlage(List<String> jours, String debut, String fin) {
    }

    public record VueRegles(List<String> fonctions, List<String> renseignements, List<VueChoix> piecesVisibles,
                            List<VueChoix> piecesDeposables, Integer dureeMaximaleDuMandat, String secondFacteur,
                            List<VuePlage> plages, Integer comptesMaximum, boolean approbationDesServicesDeclares) {
    }

    public record VueVersion(int numero, String par, Instant le, String motif, VueRegles regles) {
    }

    /**
     * Un type de prestataire et ses règles en vigueur.
     *
     * @param regle   faux si l'établissement ne l'a jamais réglé : ses règles sont alors les règles fermées
     * @param version la version en vigueur; {@code null} si le type n'est pas réglé
     */
    public record VueType(VueChoix type, boolean actif, boolean regle, VueVersion version, VueRegles regles) {
    }

    /** Les types de l'établissement, et ce que leurs règles peuvent nommer. */
    public record VueReglesDesTypes(List<VueType> types, List<String> fonctions, List<String> renseignements,
                                    List<VueChoix> categoriesDePieces) {
    }

    static void exigerLAdministration(ContexteAutorisation contexte) {
        contexte.exigerPermission(ADMINISTRER, Role.ROLE_TS_ADMINISTRATION);
    }

    @Journalise(ActeJournalise.CONSULTER_LES_REGLES_DES_TYPES_DE_PARTENAIRES)
    public VueReglesDesTypes consulter(ContexteAutorisation contexte) {
        exigerLAdministration(contexte);
        return vue(contexte);
    }

    /** Toutes les versions des règles de ce type, de la plus récente à la plus ancienne. */
    @Journalise(ActeJournalise.CONSULTER_LES_REGLES_DES_TYPES_DE_PARTENAIRES)
    public List<VueVersion> versions(ContexteAutorisation contexte, String type) {
        exigerLAdministration(contexte);
        IdentifiantValeur lu = type(contexte, type).id();
        Map<IdentifiantValeur, String> libelles = libellesDesCategories(contexte);
        return acces.sources().regles().versions().versions(contexte, lu).stream()
                .map(version -> vue(version, libelles)).toList();
    }

    /** Publie la version suivante des règles de ce type, si elle change quelque chose. */
    @Journalise(ActeJournalise.PUBLIER_LES_REGLES_D_UN_TYPE_DE_PARTENAIRE)
    public VueReglesDesTypes publier(ContexteAutorisation contexte, String type, CommandeRegles commande) {
        exigerLAdministration(contexte);
        IdentifiantValeur lu = type(contexte, type).id();
        if (commande == null) {
            throw new RegleMetierViolee("refus.application.partenaire.regles-du-type-a-saisir",
                    "Saisissez les règles du type et le motif du changement.");
        }
        ReglesDuTypeDePartenaire regles = regles(contexte, commande);
        VersionDesReglesDuType.Signature signature = new VersionDesReglesDuType.Signature(
                contexte.identifiantUtilisateur(), acces.maintenant(contexte), commande.motif());
        VersionDesReglesDuType version = acces.sources().regles().versions().enVigueur(contexte, lu)
                .map(enVigueur -> enVigueur.suivante(regles, signature))
                .orElseGet(() -> VersionDesReglesDuType.premiere(contexte.etablissement(), lu, regles, signature));
        if (!acces.sources().regles().versions().publier(version)) {
            throw new RegleMetierViolee("refus.application.partenaire.regles-du-type-publiees-entre-temps",
                    "Une autre version des règles de ce type vient d'être publiée : rechargez.");
        }
        return vue(contexte);
    }

    private ValeurDeReferentiel type(ContexteAutorisation contexte, String type) {
        UUID cle = AccesAuxPartenaires.cle(type, "Type de partenaire");
        return acces.sources().referentiels().referentiel(contexte.etablissement(), ReferentielsDesPartenaires.TYPE)
                .valeurs().stream().filter(valeur -> valeur.id().valeur().equals(cle)).findFirst()
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.partenaire.type-de-partenaire-introuvable",
                        "Type de partenaire introuvable : {{type}}", ParametreDeRefus.texte("type", type)));
    }

    private ReglesDuTypeDePartenaire regles(ContexteAutorisation contexte, CommandeRegles commande) {
        if (commande.secondFacteur() == null || commande.approbationDesServicesDeclares() == null) {
            throw new RegleMetierViolee("refus.application.partenaire.regles-du-type-reponses-obligatoires",
                    "Nommez le second facteur exigé du type (APPLICATION_D_AUTHENTIFICATION) et dites si ses services "
                    + "déclarés demandent une approbation.");
        }
        Set<UUID> actives = categories.categories(contexte).stream().map(Categorie::identifiant).map(UUID::fromString)
                .collect(Collectors.toSet());
        return new ReglesDuTypeDePartenaire(noms(commande.fonctions(), FonctionDuPortail.class),
                noms(commande.renseignements(), RenseignementDuDossier.class),
                categoriesActives(commande.piecesVisibles(), actives),
                categoriesActives(commande.piecesDeposables(), actives),
                Optional.ofNullable(commande.dureeMaximaleDuMandat()),
                nom(commande.secondFacteur(), SecondFacteurExige.class),
                Optional.ofNullable(commande.plages()).orElse(List.of()).stream().map(AdministrerLesReglesDesTypes::plage)
                        .toList(),
                Optional.ofNullable(commande.comptesMaximum()), commande.approbationDesServicesDeclares());
    }

    private static <E extends Enum<E>> Set<E> noms(Collection<String> noms, Class<E> enumeration) {
        return Optional.ofNullable(noms).orElse(List.of()).stream().map(nom -> nom(nom, enumeration))
                .collect(Collectors.toSet());
    }

    private static <E extends Enum<E>> E nom(String nom, Class<E> enumeration) {
        return Arrays.stream(enumeration.getEnumConstants()).filter(constante -> constante.name().equals(nom))
                .findFirst().orElseThrow(() -> new RegleMetierViolee(
                        "refus.application.partenaire.regles-du-type-valeur-inconnue",
                        "Valeur inconnue dans les règles du type : « {{valeur}} ».",
                        ParametreDeRefus.texte("valeur", nom)));
    }

    private static Set<IdentifiantValeur> categoriesActives(Collection<UUID> choisies, Set<UUID> actives) {
        return Optional.ofNullable(choisies).orElse(List.of()).stream().map(choisie -> {
            if (!actives.contains(choisie)) {
                throw new RegleMetierViolee("refus.application.partenaire.regles-du-type-categorie-inconnue",
                        "Choisissez des catégories de pièces actives de l'établissement.");
            }
            return new IdentifiantValeur(choisie);
        }).collect(Collectors.toSet());
    }

    private static PlageDAcces plage(CommandePlage commande) {
        return new PlageDAcces(noms(commande.jours(), DayOfWeek.class), heure(commande.debut()),
                heure(commande.fin()));
    }

    private static LocalTime heure(String heure) {
        try {
            return LocalTime.parse(Optional.ofNullable(heure).orElse(""));
        } catch (DateTimeParseException malFormee) {
            throw new RegleMetierViolee("refus.application.partenaire.regles-du-type-heure-mal-formee",
                    "Une plage d'accès donne ses heures au format HH:MM.");
        }
    }

    private VueReglesDesTypes vue(ContexteAutorisation contexte) {
        Map<IdentifiantValeur, VersionDesReglesDuType> enVigueur = acces.sources().regles().versions()
                .enVigueurDeLEtablissement(contexte).stream()
                .collect(Collectors.toMap(VersionDesReglesDuType::type, Function.identity(), (une, autre) -> une));
        List<Categorie> actives = categories.categories(contexte);
        Map<IdentifiantValeur, String> libelles = libellesDesCategories(actives);
        List<VueType> types = acces.sources().referentiels().referentiel(contexte.etablissement(),
                        ReferentielsDesPartenaires.TYPE).valeurs().stream()
                .sorted(Comparator.comparingInt(ValeurDeReferentiel::ordre))
                .map(type -> vue(type, Optional.ofNullable(enVigueur.get(type.id())), libelles)).toList();
        return new VueReglesDesTypes(types, Arrays.stream(FonctionDuPortail.values()).map(Enum::name).toList(),
                Arrays.stream(RenseignementDuDossier.values()).map(Enum::name).toList(),
                actives.stream().map(categorie -> new VueChoix(categorie.identifiant(), categorie.libelle())).toList());
    }

    private static VueType vue(ValeurDeReferentiel type, Optional<VersionDesReglesDuType> version,
                               Map<IdentifiantValeur, String> libelles) {
        Optional<VueVersion> vueVersion = version.map(lue -> vue(lue, libelles));
        return new VueType(new VueChoix(type.id().valeur().toString(), type.libelles().francais()), type.active(),
                version.isPresent(), vueVersion.orElse(null), vueVersion.map(VueVersion::regles)
                .orElseGet(() -> vue(ReglesDuTypeDePartenaire.fermees(), libelles)));
    }

    private static VueVersion vue(VersionDesReglesDuType version, Map<IdentifiantValeur, String> libelles) {
        return new VueVersion(version.numero(), version.signature().par(), version.signature().le(),
                version.signature().motif(), vue(version.regles(), libelles));
    }

    private static VueRegles vue(ReglesDuTypeDePartenaire regles, Map<IdentifiantValeur, String> libelles) {
        return new VueRegles(regles.fonctions().stream().sorted().map(Enum::name).toList(),
                regles.renseignements().stream().sorted().map(Enum::name).toList(),
                choix(regles.piecesVisibles(), libelles), choix(regles.piecesDeposables(), libelles),
                regles.dureeMaximaleDuMandat().orElse(null), regles.secondFacteur().name(),
                regles.plages().stream().map(plage -> new VuePlage(plage.jours().stream().sorted().map(Enum::name)
                        .toList(), plage.debut().toString(), plage.fin().toString())).toList(),
                regles.comptesMaximum().orElse(null), regles.approbationDesServicesDeclares());
    }

    private static List<VueChoix> choix(Set<IdentifiantValeur> ids, Map<IdentifiantValeur, String> libelles) {
        return ids.stream().map(id -> new VueChoix(id.valeur().toString(),
                        libelles.getOrDefault(id, "Catégorie retirée")))
                .sorted(Comparator.comparing(VueChoix::libelle)).toList();
    }

    private Map<IdentifiantValeur, String> libellesDesCategories(ContexteAutorisation contexte) {
        return libellesDesCategories(categories.categories(contexte));
    }

    private static Map<IdentifiantValeur, String> libellesDesCategories(List<Categorie> actives) {
        return actives.stream().collect(Collectors.toMap(
                categorie -> new IdentifiantValeur(UUID.fromString(categorie.identifiant())), Categorie::libelle,
                (une, autre) -> une));
    }
}
