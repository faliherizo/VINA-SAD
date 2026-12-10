package ca.vinaitsolution.telesoin.domain.referentiel;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Les valeurs d'un type de référentiel pour un établissement (US-202) : l'agrégat qui garantit
 * qu'un code n'y figure qu'une fois, que chaque valeur relève d'un parent valide, et que ses
 * attributs respectent le schéma que le code déclare.
 *
 * <p>Aucune opération ne retire de valeur : on désactive (FONC-T04).
 */
public final class Referentiel {

    private final TypeDeReferentiel type;
    private final IdentifiantEtablissement etablissement;
    private final List<ValeurDeReferentiel> valeurs;

    private Referentiel(TypeDeReferentiel type, IdentifiantEtablissement etablissement,
                        List<ValeurDeReferentiel> valeurs) {
        this.type = type;
        this.etablissement = etablissement;
        this.valeurs = valeurs.stream()
                .sorted(Comparator.comparingInt(ValeurDeReferentiel::ordre)
                        .thenComparing(ValeurDeReferentiel::code))
                .toList();
    }

    public static Referentiel de(TypeDeReferentiel type, IdentifiantEtablissement etablissement,
                                 List<ValeurDeReferentiel> valeurs) {
        if (type == null || etablissement == null) {
            throw new ReferentielInvalide("refus.domaine.referentiel.referentiel-porte-type-etablissement",
                    "Un référentiel porte son type et son établissement.");
        }
        return new Referentiel(type, etablissement, valeurs == null ? List.of() : valeurs);
    }

    /**
     * Valeurs de départ du type pour un établissement qui n'en a encore aucune. Le parent de chaque
     * valeur est résolu dans le référentiel parent, déjà semé.
     */
    public static Referentiel semer(TypeDeReferentiel type, IdentifiantEtablissement etablissement,
                                    Supplier<UUID> identifiants, Optional<Referentiel> parents) {
        Referentiel referentiel = de(type, etablissement, List.of());
        for (SemenceDeValeur semence : type.semence()) {
            referentiel = referentiel.semerLaValeur(semence, identifiants, parents);
        }
        return referentiel;
    }

    /**
     * Vrai si une valeur de départ du type manque à cet établissement : une version l'a ajoutée après qu'il a été
     * semé (US-564). Une valeur ne se supprimant jamais, un code absent n'y a jamais figuré — désactivé, il serait là.
     */
    public boolean manqueDeSemence() {
        return type.semence().stream().anyMatch(semence -> parCode(semence.code()).isEmpty());
    }

    /**
     * Ajoute les valeurs de départ qui manquent, à la suite des valeurs de l'établissement, sans toucher à celles-ci.
     * Une valeur dont le parent manque lui aussi attend que l'établissement le crée : la lui imposer créerait un parent
     * qu'il n'a pas choisi.
     */
    public Referentiel completerLaSemence(Supplier<UUID> identifiants, Optional<Referentiel> parents) {
        Referentiel complete = this;
        for (SemenceDeValeur semence : type.semence()) {
            if (complete.parCode(semence.code()).isEmpty() && parentDisponible(semence, parents)) {
                complete = complete.semerLaValeur(semence, identifiants, parents);
            }
        }
        return complete;
    }

    private static boolean parentDisponible(SemenceDeValeur semence, Optional<Referentiel> parents) {
        return semence.codeParent() == null || parents.flatMap(p -> p.parCode(semence.codeParent())).isPresent();
    }

    private Referentiel semerLaValeur(SemenceDeValeur semence, Supplier<UUID> identifiants,
                                      Optional<Referentiel> parents) {
        IdentifiantValeur parent = semence.codeParent() == null ? null
                : parents.flatMap(p -> p.parCode(semence.codeParent()))
                        .map(ValeurDeReferentiel::id)
                        .orElseThrow(() -> new ReferentielInvalide("refus.domaine.referentiel.parent-introuvable",
                                "Parent « {{codeParent}} » introuvable pour « {{code}} ».",
                                ParametreDeRefus.texte("codeParent", String.valueOf(semence.codeParent())),
                                ParametreDeRefus.texte("code", String.valueOf(semence.code()))));
        return ajouter(new IdentifiantValeur(identifiants.get()),
                new SaisieDeValeur(semence.code(), semence.libelles(), semence.attributs(), parent, null), parents);
    }

    public TypeDeReferentiel type() {
        return type;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public List<ValeurDeReferentiel> valeurs() {
        return valeurs;
    }

    /** Ce qu'une liste de saisie propose : les valeurs actives, d'un parent donné s'il y a lieu. */
    public List<ValeurDeReferentiel> proposees(Optional<IdentifiantValeur> parent) {
        return valeurs.stream()
                .filter(ValeurDeReferentiel::active)
                .filter(valeur -> parent.isEmpty() || parent.equals(valeur.parentEventuel()))
                .toList();
    }

    public Optional<ValeurDeReferentiel> parCode(String code) {
        return valeurs.stream().filter(valeur -> valeur.code().equals(code)).findFirst();
    }

    public ValeurDeReferentiel valeur(IdentifiantValeur id) {
        return valeurs.stream().filter(valeur -> valeur.id().equals(id)).findFirst()
                .orElseThrow(() -> new RessourceIntrouvable("refus.domaine.referentiel.aucune-valeur",
                        "Aucune valeur « {{id}} » dans « {{type}} ».",
                        ParametreDeRefus.texte("id", String.valueOf(id.valeur())),
                        ParametreDeRefus.texte("type", String.valueOf(type.cle()))));
    }

    public Referentiel ajouter(IdentifiantValeur id, SaisieDeValeur saisie, Optional<Referentiel> parents) {
        if (parCode(saisie.code()).isPresent()) {
            throw new ReferentielInvalide("refus.domaine.referentiel.code-existe",
                    "Le code « {{code}} » existe déjà dans « {{cle}} ».",
                    ParametreDeRefus.texte("code", String.valueOf(saisie.code())),
                    ParametreDeRefus.texte("cle", String.valueOf(type.cle())));
        }
        ValeurDeReferentiel nouvelle = new ValeurDeReferentiel(id, etablissement, type.cle(), saisie.code(),
                saisie.libelles(), valeurs.size(), true, null, null, saisie.codeExterne());
        List<ValeurDeReferentiel> toutes = new ArrayList<>(valeurs);
        toutes.add(completer(nouvelle, saisie, parents));
        return new Referentiel(type, etablissement, toutes);
    }

    /** Le code ne change pas : il identifie la valeur dans les imports et les correspondances. */
    public Referentiel modifier(IdentifiantValeur id, SaisieDeValeur saisie, Optional<Referentiel> parents) {
        ValeurDeReferentiel courante = valeur(id);
        if (saisie.code() != null && !saisie.code().equals(courante.code())) {
            throw new ReferentielInvalide("refus.domaine.referentiel.code-valeur-change-creez-autre",
                    "Le code d'une valeur ne change pas ; créez-en une autre.");
        }
        ValeurDeReferentiel modifiee = completer(courante.renommer(saisie.libelles())
                .avecCodeExterne(saisie.codeExterne()), saisie, parents);
        return remplacer(modifiee);
    }

    public Referentiel desactiver(IdentifiantValeur id) {
        return remplacer(valeur(id).desactiver());
    }

    public Referentiel reactiver(IdentifiantValeur id) {
        return remplacer(valeur(id).reactiver());
    }

    /** Place la valeur au rang demandé (0 = en tête) et renumérote les autres sans trou. */
    public Referentiel deplacer(IdentifiantValeur id, int rang) {
        ValeurDeReferentiel deplacee = valeur(id);
        List<ValeurDeReferentiel> autres = new ArrayList<>(valeurs);
        autres.remove(deplacee);
        autres.add(Math.max(0, Math.min(rang, autres.size())), deplacee);
        List<ValeurDeReferentiel> renumerotees = new ArrayList<>();
        for (int position = 0; position < autres.size(); position++) {
            renumerotees.add(autres.get(position).placer(position));
        }
        return new Referentiel(type, etablissement, renumerotees);
    }

    private ValeurDeReferentiel completer(ValeurDeReferentiel valeur, SaisieDeValeur saisie,
                                          Optional<Referentiel> parents) {
        var attributs = type.attributs().appliquer(type.module(), saisie.attributs()).valeurs();
        return valeur.avecAttributs(attributs).rattacher(parentValide(saisie.parent(), parents));
    }

    private IdentifiantValeur parentValide(IdentifiantValeur parent, Optional<Referentiel> parents) {
        if (type.parent().isEmpty()) {
            if (parent != null) {
                throw new ReferentielInvalide("refus.domaine.referentiel.liste-dependante",
                        "« {{cle}} » n'est pas une liste dépendante.",
                        ParametreDeRefus.texte("cle", String.valueOf(type.cle())));
            }
            return null;
        }
        if (parent == null) {
            throw new ReferentielInvalide("refus.domaine.referentiel.valeur-releve-valeur",
                    "Une valeur de « {{cle}} » relève d'une valeur de « {{typeParent}} ».",
                    ParametreDeRefus.texte("cle", String.valueOf(type.cle())),
                    ParametreDeRefus.texte("typeParent", String.valueOf(type.typeParent())));
        }
        Referentiel referentielParent = parents.filter(p -> p.type().cle().equals(type.typeParent()))
                .orElseThrow(() -> new ReferentielInvalide("refus.domaine.referentiel.referentiel-parent-absent",
                        "Référentiel parent « {{typeParent}} » absent.",
                        ParametreDeRefus.texte("typeParent", String.valueOf(type.typeParent()))));
        referentielParent.valeur(parent);
        return parent;
    }

    private Referentiel remplacer(ValeurDeReferentiel modifiee) {
        Map<IdentifiantValeur, ValeurDeReferentiel> parId = new HashMap<>();
        valeurs.forEach(valeur -> parId.put(valeur.id(), valeur));
        parId.put(modifiee.id(), modifiee);
        return new Referentiel(type, etablissement, new ArrayList<>(parId.values()));
    }
}
