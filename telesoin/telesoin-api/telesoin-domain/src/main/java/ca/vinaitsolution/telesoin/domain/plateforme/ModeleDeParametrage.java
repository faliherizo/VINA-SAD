package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Un modèle de paramétrage (DYN-06, ADR-0009) : des valeurs de référentiels, des rôles, des
 * paramètres, des formulaires et des cycles de vie, qu'on applique à un établissement pour l'ouvrir
 * en une action.
 *
 * <p>Un modèle se <strong>capture</strong> d'un établissement déjà configuré, plutôt que de s'écrire
 * de toutes pièces : c'est le paramétrage éprouvé par un établissement pilote qui se propage aux
 * suivants, non une liste imaginée par le fournisseur.
 */
public record ModeleDeParametrage(String code, String libelle, List<ValeurDeModele> valeurs,
                                  List<RoleDeModele> roles, List<ParametreDeModele> parametres,
                                  List<FormulaireDeModele> formulaires, List<CycleDeModele> cycles,
                                  String capturePar, Instant captureA) {

    private static final Pattern CODE = Pattern.compile("[a-z][a-z0-9]*(-[a-z0-9]+)*");

    public ModeleDeParametrage {
        if (code == null || !CODE.matcher(code).matches() || code.length() > 60) {
            throw new RegleMetierViolee("refus.domaine.plateforme.code-modele-invalide-minuscules-chiffres-tirets",
                    "Code de modèle invalide : « {{code}} » — minuscules, chiffres et tirets.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        if (libelle == null || libelle.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.plateforme.modele-porte-libelle", "Un modèle porte un libellé.");
        }
        if (capturePar == null || captureA == null) {
            throw new RegleMetierViolee("refus.domaine.plateforme.modele-dit-qui-capture-quand",
                    "Un modèle dit qui l'a capturé, et quand.");
        }
        libelle = libelle.strip();
        valeurs = List.copyOf(valeurs == null ? List.of() : valeurs);
        roles = List.copyOf(roles == null ? List.of() : roles);
        parametres = List.copyOf(parametres == null ? List.of() : parametres);
        // Un modèle capturé avant l'arrivée des formulaires et des cycles se relit sans eux.
        formulaires = List.copyOf(formulaires == null ? List.of() : formulaires);
        cycles = List.copyOf(cycles == null ? List.of() : cycles);
    }

    /** Une valeur de référentiel, identifiée par son type et son code. */
    public record ValeurDeModele(String type, String code, String libelleFrancais, String libelleAnglais,
                                 Map<String, String> attributs) {

        public ValeurDeModele {
            attributs = Map.copyOf(attributs == null ? Map.of() : attributs);
        }
    }

    /** Un rôle personnalisé, identifié par son code. */
    public record RoleDeModele(String code, String libelle, Set<String> permissions) {

        public RoleDeModele {
            permissions = Set.copyOf(permissions == null ? Set.of() : permissions);
        }
    }

    /** Un paramètre fixé, identifié par son module et sa clé. */
    public record ParametreDeModele(String module, String cle, String valeur) {
    }
}
