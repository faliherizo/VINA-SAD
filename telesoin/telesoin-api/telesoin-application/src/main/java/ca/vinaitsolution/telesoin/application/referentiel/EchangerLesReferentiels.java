package ca.vinaitsolution.telesoin.application.referentiel;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ReferentielInvalide;
import ca.vinaitsolution.telesoin.domain.referentiel.SaisieDeValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Export et import en tableau des valeurs d'un référentiel (DYN-03).
 *
 * <p>L'import est <strong>tout ou rien</strong> : chaque ligne est éprouvée contre les règles du
 * domaine, et une seule ligne refusée suffit pour que rien ne soit enregistré — un fichier à moitié
 * appliqué laisserait une liste que personne n'a voulue. Le rapport dit, ligne par ligne, ce qui
 * serait créé, modifié, laissé tel quel ou refusé, et pourquoi; une simulation le produit sans rien
 * écrire. Rien ne se supprime : une valeur absente du fichier reste, et « actif » à « non » la
 * désactive (FONC-T04).
 */
public class EchangerLesReferentiels {

    static final String CODE = "code";
    static final String FRANCAIS = "libelle_fr";
    static final String ANGLAIS = "libelle_en";
    static final String ACTIF = "actif";
    static final String PARENT = "parent";
    static final String CODE_EXTERNE = "code_externe";
    private static final List<String> FIXES = List.of(CODE, FRANCAIS, ANGLAIS, ACTIF, PARENT, CODE_EXTERNE);

    private final ChargementDesReferentiels chargement;
    private final GardeDesModules garde;

    public EchangerLesReferentiels(ChargementDesReferentiels chargement, GardeDesModules garde) {
        this.chargement = chargement;
        this.garde = garde;
    }

    /** Un tableau neutre : l'adaptateur choisit le format (CSV). */
    public record Tableau(List<String> entetes, List<List<String>> lignes) {
    }

    /** Une ligne lue, numérotée comme dans le fichier (l'en-tête est la ligne 1). */
    public record LigneLue(int numero, Map<String, String> champs) {
    }

    public enum Issue { CREEE, MODIFIEE, INCHANGEE, REFUSEE }

    public record LigneDuRapport(int numero, String code, Issue issue, String raison) {
    }

    /** @param applique vrai seulement si le fichier a été enregistré — jamais en simulation ni s'il y a un refus */
    public record Rapport(boolean applique, List<LigneDuRapport> lignes) {

        public long nombre(Issue issue) {
            return lignes.stream().filter(ligne -> ligne.issue() == issue).count();
        }
    }

    public Tableau exporter(ContexteAutorisation contexte, String type) {
        Referentiel referentiel = charger(contexte, type);
        Optional<Referentiel> parents = chargement.parents(contexte.etablissement(), referentiel.type());
        List<String> attributs = clesDesAttributs(referentiel);
        List<List<String>> lignes = referentiel.valeurs().stream()
                .map(valeur -> versLigne(valeur, attributs, parents))
                .toList();
        return new Tableau(Stream.concat(FIXES.stream(), attributs.stream()).toList(), lignes);
    }

    @Journalise(ActeJournalise.ADMINISTRER_UN_REFERENTIEL)
    public Rapport importer(ContexteAutorisation contexte, String type, List<LigneLue> lignes, boolean simulation) {
        Referentiel courant = charger(contexte, type);
        // Une colonne obligatoire absente est une faute du fichier, non de chaque ligne : on le dit une fois.
        for (String obligatoire : List.of(CODE, FRANCAIS)) {
            if (lignes.stream().anyMatch(ligne -> !ligne.champs().containsKey(obligatoire))) {
                throw new ReferentielInvalide("refus.application.referentiel.colonne-absente-fichier",
                        "Colonne « {{obligatoire}} » absente du fichier.",
                        ParametreDeRefus.texte("obligatoire", String.valueOf(obligatoire)));
            }
        }
        Optional<Referentiel> parents = chargement.parents(contexte.etablissement(), courant.type());
        List<LigneDuRapport> rapport = new ArrayList<>();
        Set<String> vus = new HashSet<>();
        for (LigneLue ligne : lignes) {
            String code = valeur(ligne, CODE);
            try {
                if (code != null && !vus.add(code)) {
                    throw new ReferentielInvalide("refus.application.referentiel.code-figure-deux-fois-fichier",
                            "Le code « {{code}} » figure deux fois dans le fichier.",
                            ParametreDeRefus.texte("code", String.valueOf(code)));
                }
                Application appliquee = appliquer(courant, ligne, parents);
                courant = appliquee.referentiel();
                rapport.add(new LigneDuRapport(ligne.numero(), code, appliquee.issue(), null));
            } catch (RegleMetierViolee refus) {
                rapport.add(new LigneDuRapport(ligne.numero(), code, Issue.REFUSEE, refus.getMessage()));
            }
        }
        boolean applique = !simulation && rapport.stream().noneMatch(l -> l.issue() == Issue.REFUSEE);
        if (applique) {
            chargement.enregistrer(courant);
        }
        return new Rapport(applique, List.copyOf(rapport));
    }

    private record Application(Referentiel referentiel, Issue issue) {
    }

    private Application appliquer(Referentiel referentiel, LigneLue ligne, Optional<Referentiel> parents) {
        String code = valeur(ligne, CODE);
        Libelles libelles = new Libelles(valeur(ligne, FRANCAIS), valeur(ligne, ANGLAIS));
        SaisieDeValeur saisie = new SaisieDeValeur(code, libelles, attributs(ligne, referentiel),
                parent(ligne, parents), valeur(ligne, CODE_EXTERNE));
        Optional<ValeurDeReferentiel> existante = code == null ? Optional.empty() : referentiel.parCode(code);
        if (existante.isEmpty()) {
            IdentifiantValeur id = new IdentifiantValeur(chargement.nouvelIdentifiant());
            Referentiel ajoute = referentiel.ajouter(id, saisie, parents);
            return new Application(actif(ligne, true) ? ajoute : ajoute.desactiver(id), Issue.CREEE);
        }
        IdentifiantValeur id = existante.get().id();
        Referentiel modifie = referentiel.modifier(id, saisie, parents);
        boolean actif = actif(ligne, existante.get().active());
        modifie = actif ? modifie.reactiver(id) : modifie.desactiver(id);
        boolean inchangee = modifie.valeur(id).equals(existante.get());
        return new Application(inchangee ? referentiel : modifie, inchangee ? Issue.INCHANGEE : Issue.MODIFIEE);
    }

    private static boolean actif(LigneLue ligne, boolean parDefaut) {
        String actif = valeur(ligne, ACTIF);
        if (actif == null) {
            return parDefaut;
        }
        return switch (actif.toLowerCase(java.util.Locale.ROOT)) {
            case "oui" -> true;
            case "non" -> false;
            default -> throw new ReferentielInvalide("refus.application.referentiel.actif-vaut-oui-non-non",
                    "« actif » vaut « oui » ou « non », non « {{actif}} ».",
                    ParametreDeRefus.texte("actif", String.valueOf(actif)));
        };
    }

    private static IdentifiantValeur parent(LigneLue ligne, Optional<Referentiel> parents) {
        String code = valeur(ligne, PARENT);
        if (code == null) {
            return null;
        }
        return parents.flatMap(referentiel -> referentiel.parCode(code)).map(ValeurDeReferentiel::id)
                .orElseThrow(() -> new ReferentielInvalide("refus.application.referentiel.valeur-parente-inconnue",
                        "Valeur parente inconnue : « {{code}} ».",
                        ParametreDeRefus.texte("code", String.valueOf(code))));
    }

    private static Map<String, String> attributs(LigneLue ligne, Referentiel referentiel) {
        Map<String, String> attributs = new LinkedHashMap<>();
        for (String cle : clesDesAttributs(referentiel)) {
            String valeur = valeur(ligne, cle);
            if (valeur != null) {
                attributs.put(cle, valeur);
            }
        }
        return attributs;
    }

    private static List<String> clesDesAttributs(Referentiel referentiel) {
        return referentiel.type().attributs().champs().stream().map(ChampDeConfiguration::cle).toList();
    }

    /** Une cellule vide vaut absence : c'est ce qu'un tableur rend pour une case laissée blanche. */
    private static String valeur(LigneLue ligne, String colonne) {
        String brute = ligne.champs().get(colonne);
        return brute == null || brute.isBlank() ? null : brute.strip();
    }

    private static List<String> versLigne(ValeurDeReferentiel valeur, List<String> attributs,
                                          Optional<Referentiel> parents) {
        List<String> ligne = new ArrayList<>(List.of(valeur.code(), valeur.libelles().francais(),
                Optional.ofNullable(valeur.libelles().anglais()).orElse(""), valeur.active() ? "oui" : "non",
                valeur.parentEventuel().flatMap(id -> parents.map(p -> p.valeur(id).code())).orElse(""),
                Optional.ofNullable(valeur.codeExterne()).orElse("")));
        attributs.forEach(cle -> ligne.add(valeur.attributs().getOrDefault(cle, "")));
        return ligne;
    }

    private Referentiel charger(ContexteAutorisation contexte, String type) {
        contexte.exigerPermission("referentiel.referentiels.administrer", Role.ROLE_TS_ADMINISTRATION);
        garde.exigerActif(contexte, chargement.catalogue().type(type).module());
        return chargement.charger(contexte.etablissement(), type);
    }
}
