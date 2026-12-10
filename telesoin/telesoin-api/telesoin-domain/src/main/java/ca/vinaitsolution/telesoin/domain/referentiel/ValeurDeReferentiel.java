package ca.vinaitsolution.telesoin.domain.referentiel;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Une valeur d'un référentiel, propre à un établissement (US-202).
 *
 * <p>Elle ne se supprime jamais : une donnée qui la référence doit pouvoir être relue, des années
 * plus tard, avec le libellé qu'elle avait (FONC-T04). Retirée de l'usage, elle est
 * <strong>désactivée</strong> : absente des listes de saisie, toujours résolue à l'affichage.
 *
 * <p>Le {@code code} identifie la valeur pour l'import, l'export et les correspondances externes;
 * le code applicatif ne le compare jamais — il lit les attributs sémantiques (ADR-0004).
 */
public record ValeurDeReferentiel(IdentifiantValeur id, IdentifiantEtablissement etablissement,
                                  String type, String code, Libelles libelles, int ordre,
                                  boolean active, IdentifiantValeur parent,
                                  SortedMap<String, String> attributs, String codeExterne) {

    private static final Pattern CODE = Pattern.compile("[A-Z0-9][A-Z0-9_-]{0,39}");

    public ValeurDeReferentiel {
        if (id == null || etablissement == null || type == null || libelles == null) {
            throw new ReferentielInvalide("refus.domaine.referentiel.valeur-porte-identifiant-etablissement-type-libelles",
                    "Une valeur porte son identifiant, son établissement, son type et ses libellés.");
        }
        exigerCode(code);
        if (ordre < 0) {
            throw new ReferentielInvalide("refus.domaine.referentiel.ordre-valeur-positif",
                    "L'ordre d'une valeur est positif.");
        }
        attributs = java.util.Collections.unmodifiableSortedMap(new TreeMap<>(attributs == null ? Map.of() : attributs));
        codeExterne = codeExterne == null || codeExterne.isBlank() ? null : codeExterne.strip();
        if (codeExterne != null && codeExterne.length() > 60) {
            throw new ReferentielInvalide("refus.domaine.referentiel.code-externe-depasse-60-caracteres",
                    "Un code externe ne dépasse pas 60 caractères.");
        }
    }

    static void exigerCode(String code) {
        if (code == null || !CODE.matcher(code).matches()) {
            throw new ReferentielInvalide("refus.domaine.referentiel.code-valeur-invalide-majuscules-chiffres-tiret-soulignement",
                    "Code de valeur invalide : « {{code}} » — majuscules, chiffres, tiret ou soulignement, 40 "
                    + "caractères au plus.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
    }

    public ValeurDeReferentiel renommer(Libelles nouveaux) {
        return new ValeurDeReferentiel(id, etablissement, type, code, nouveaux, ordre, active, parent,
                attributs, codeExterne);
    }

    public ValeurDeReferentiel placer(int rang) {
        return new ValeurDeReferentiel(id, etablissement, type, code, libelles, rang, active, parent,
                attributs, codeExterne);
    }

    public ValeurDeReferentiel desactiver() {
        return new ValeurDeReferentiel(id, etablissement, type, code, libelles, ordre, false, parent,
                attributs, codeExterne);
    }

    public ValeurDeReferentiel reactiver() {
        return new ValeurDeReferentiel(id, etablissement, type, code, libelles, ordre, true, parent,
                attributs, codeExterne);
    }

    /** Attributs déjà validés par le schéma du type. */
    ValeurDeReferentiel avecAttributs(SortedMap<String, String> valides) {
        return new ValeurDeReferentiel(id, etablissement, type, code, libelles, ordre, active, parent,
                valides, codeExterne);
    }

    public ValeurDeReferentiel avecCodeExterne(String externe) {
        return new ValeurDeReferentiel(id, etablissement, type, code, libelles, ordre, active, parent,
                attributs, externe);
    }

    ValeurDeReferentiel rattacher(IdentifiantValeur nouveauParent) {
        return new ValeurDeReferentiel(id, etablissement, type, code, libelles, ordre, active,
                nouveauParent, attributs, codeExterne);
    }

    public Optional<IdentifiantValeur> parentEventuel() {
        return Optional.ofNullable(parent);
    }

    /** Lecture d'un attribut sémantique booléen — ce que le code consulte au lieu du code. */
    public boolean attributVrai(String attribut) {
        return Boolean.parseBoolean(attributs.get(attribut));
    }

    public Optional<String> attribut(String attribut) {
        return Optional.ofNullable(attributs.get(attribut));
    }
}
