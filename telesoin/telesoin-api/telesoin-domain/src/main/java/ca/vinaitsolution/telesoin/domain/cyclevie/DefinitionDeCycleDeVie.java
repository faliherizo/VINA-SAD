package ca.vinaitsolution.telesoin.domain.cyclevie;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Version publiée, immuable, du cycle de vie d'un objet dans un établissement (DYN-08, ADR-0011).
 *
 * <p>Validée à la publication plutôt qu'à l'usage : un état inatteignable ou un état terminal dont on
 * sort encore ne se manifesteraient qu'en production, par une tâche bloquée que personne ne peut
 * clore. Une instance retient la version sous laquelle elle a été ouverte (FONC-T05) : publier une
 * nouvelle version ne change jamais les transitions d'une tâche déjà en cours.
 */
public record DefinitionDeCycleDeVie(String objet, int version, Contenu contenu, String publiePar,
                                     Instant publieA) {

    private static final Pattern CODE = Pattern.compile("[A-Z][A-Z0-9_]{0,39}");

    /** États, état initial et transitions — ce que l'administration compose. */
    public record Contenu(String etatInitial, List<EtatDuCycle> etats, List<TransitionDuCycle> transitions) {

        public Contenu {
            etats = List.copyOf(etats);
            transitions = List.copyOf(transitions);
        }
    }

    public DefinitionDeCycleDeVie {
        if (version < 1 || contenu == null || publiePar == null || publieA == null) {
            throw new CycleDeVieInvalide("refus.domaine.cyclevie.version-publiee-porte-numero-contenu-auteur-date",
                    "Une version publiée porte son numéro, son contenu, son auteur et sa date.");
        }
    }

    /**
     * Valide un contenu pour un objet et le fige en version.
     *
     * @throws CycleDeVieInvalide avec la raison lisible : c'est l'administration qui corrige
     */
    public static DefinitionDeCycleDeVie publier(ObjetACycleDeVie objet, Contenu contenu,
                                                 Publication publication) {
        new Validation(objet, contenu, publication.permissionsConnues()).valider();
        return new DefinitionDeCycleDeVie(objet.cle(), publication.version(), contenu, publication.auteur(),
                publication.le());
    }

    /** Circonstances d'une publication, regroupées pour garder des signatures courtes. */
    public record Publication(int version, String auteur, Instant le, Predicate<String> permissionsConnues) {
    }

    public EtatDuCycle etat(String code) {
        return contenu.etats().stream().filter(etat -> etat.code().equals(code)).findFirst()
                .orElseThrow(() -> new CycleDeVieInvalide("refus.domaine.cyclevie.etat-existe-version",
                        "L'état « {{code}} » n'existe pas dans la version {{version}}.",
                        ParametreDeRefus.texte("code", String.valueOf(code)),
                        ParametreDeRefus.nombre("version", version)));
    }

    public EtatDuCycle etatInitial() {
        return etat(contenu.etatInitial());
    }

    /** Transitions qu'une personne peut emprunter depuis l'état courant. */
    public List<TransitionDuCycle> offertes(String etatCourant, Predicate<String> aLaPermission) {
        return contenu.transitions().stream()
                .filter(transition -> transition.de().equals(etatCourant))
                .filter(transition -> aLaPermission.test(transition.permission()))
                .toList();
    }

    /** La transition demandée, depuis l'état courant, si elle existe dans cette version. */
    public TransitionDuCycle transition(String code, String etatCourant) {
        return contenu.transitions().stream()
                .filter(transition -> transition.code().equals(code) && transition.de().equals(etatCourant))
                .findFirst()
                .orElseThrow(() -> new CycleDeVieInvalide("refus.domaine.cyclevie.possible-depuis",
                        "« {{code}} » n'est pas possible depuis « {{libelle}} ».",
                        ParametreDeRefus.texte("code", String.valueOf(code)),
                        ParametreDeRefus.texte("libelle", String.valueOf(etat(etatCourant).libelle()))));
    }

    static void exigerCode(String code, String de) {
        if (code == null || !CODE.matcher(code).matches()) {
            throw new CycleDeVieInvalide("refus.domaine.cyclevie.code-invalide-majuscules-chiffres-soulignement-40-caracteres",
                    "Code {{de}} invalide : « {{code}} » — majuscules, chiffres ou soulignement, 40 caractères "
                    + "au plus.",
                    ParametreDeRefus.texte("de", String.valueOf(de)),
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
    }

    /** Règles de forme d'un cycle de vie, chacune avec la raison que lira l'administration. */
    private record Validation(ObjetACycleDeVie objet, Contenu contenu, Predicate<String> permissionsConnues) {

        void valider() {
            Map<String, EtatDuCycle> etats = codesUniques();
            exigerNaturesConnues(etats);
            EtatDuCycle initial = Optional.ofNullable(etats.get(contenu.etatInitial()))
                    .orElseThrow(() -> new CycleDeVieInvalide("refus.domaine.cyclevie.etat-initial-etats",
                            "L'état initial doit être l'un des états."));
            if (!initial.nature().equals(objet.natureInitiale())) {
                throw new CycleDeVieInvalide("refus.domaine.cyclevie.etat-initial-nature",
                        "L'état initial est de nature « {{natureInitiale}} ».",
                        ParametreDeRefus.texte("natureInitiale", String.valueOf(objet.natureInitiale())));
            }
            contenu.transitions().forEach(transition -> exigerTransition(transition, etats));
            exigerAccessibilite(etats);
        }

        private Map<String, EtatDuCycle> codesUniques() {
            Map<String, EtatDuCycle> etats = contenu.etats().stream()
                    .collect(Collectors.toMap(EtatDuCycle::code, Function.identity(), (un, autre) -> {
                        throw new CycleDeVieInvalide("refus.domaine.cyclevie.deux-etats-portent-code",
                                "Deux états portent le code « {{code}} ».",
                                ParametreDeRefus.texte("code", String.valueOf(un.code())));
                    }));
            Set<String> transitions = new HashSet<>();
            for (TransitionDuCycle transition : contenu.transitions()) {
                if (!transitions.add(transition.code() + "/" + transition.de())) {
                    throw new CycleDeVieInvalide("refus.domaine.cyclevie.transition-part-deux-fois",
                            "La transition « {{code}} » part deux fois de « {{de}} ».",
                            ParametreDeRefus.texte("code", String.valueOf(transition.code())),
                            ParametreDeRefus.texte("de", String.valueOf(transition.de())));
                }
            }
            return etats;
        }

        private void exigerNaturesConnues(Map<String, EtatDuCycle> etats) {
            etats.values().stream().filter(etat -> !objet.natures().contains(etat.nature())).findFirst()
                    .ifPresent(etat -> {
                        throw new CycleDeVieInvalide("refus.domaine.cyclevie.nature-reconnue",
                                "La nature « {{nature}} » de « {{code}} » n'est pas reconnue : {{naturesTriees}}.",
                                ParametreDeRefus.texte("nature", String.valueOf(etat.nature())),
                                ParametreDeRefus.texte("code", String.valueOf(etat.code())),
                                ParametreDeRefus.texte("naturesTriees", String.valueOf(String.join(", ", objet.naturesTriees()))));
                    });
            Set<String> presentes = etats.values().stream().map(EtatDuCycle::nature).collect(Collectors.toSet());
            if (objet.naturesTerminales().stream().noneMatch(presentes::contains)) {
                throw new CycleDeVieInvalide("refus.domaine.cyclevie.moins-etat-clore-cycle",
                        "Au moins un état doit clore le cycle.");
            }
        }

        private void exigerTransition(TransitionDuCycle transition, Map<String, EtatDuCycle> etats) {
            EtatDuCycle de = etats.get(transition.de());
            if (de == null || !etats.containsKey(transition.vers())) {
                throw new CycleDeVieInvalide("refus.domaine.cyclevie.transition-relie-etats-inconnus",
                        "La transition « {{code}} » relie des états inconnus.",
                        ParametreDeRefus.texte("code", String.valueOf(transition.code())));
            }
            if (objet.estTerminale(de.nature())) {
                throw new CycleDeVieInvalide("refus.domaine.cyclevie.clot-cycle-transition-part",
                        "« {{libelle}} » clôt le cycle : aucune transition n'en part.",
                        ParametreDeRefus.texte("libelle", String.valueOf(de.libelle())));
            }
            if (!permissionsConnues.test(transition.permission())) {
                throw new CycleDeVieInvalide("refus.domaine.cyclevie.permission-declaree-module",
                        "La permission « {{permission}} » n'est déclarée par aucun module.",
                        ParametreDeRefus.texte("permission", String.valueOf(transition.permission())));
            }
        }

        /** Tout état est atteignable depuis l'initial, et de tout état non terminal on peut sortir. */
        private void exigerAccessibilite(Map<String, EtatDuCycle> etats) {
            Set<String> atteints = new HashSet<>();
            Deque<String> aVisiter = new ArrayDeque<>(List.of(contenu.etatInitial()));
            while (!aVisiter.isEmpty()) {
                String courant = aVisiter.pop();
                if (atteints.add(courant)) {
                    contenu.transitions().stream().filter(transition -> transition.de().equals(courant))
                            .forEach(transition -> aVisiter.push(transition.vers()));
                }
            }
            etats.values().stream().filter(etat -> !atteints.contains(etat.code())).findFirst()
                    .ifPresent(etat -> {
                        throw new CycleDeVieInvalide("refus.domaine.cyclevie.inatteignable-depuis-etat-initial",
                                "« {{libelle}} » est inatteignable depuis l'état initial.",
                                ParametreDeRefus.texte("libelle", String.valueOf(etat.libelle())));
                    });
            etats.values().stream()
                    .filter(etat -> !objet.estTerminale(etat.nature()))
                    .filter(etat -> contenu.transitions().stream().noneMatch(t -> t.de().equals(etat.code())))
                    .findFirst()
                    .ifPresent(etat -> {
                        throw new CycleDeVieInvalide("refus.domaine.cyclevie.clot-cycle-mais-sortie",
                                "« {{libelle}} » ne clôt pas le cycle mais n'a aucune sortie.",
                                ParametreDeRefus.texte("libelle", String.valueOf(etat.libelle())));
                    });
        }
    }
}
