package ca.vinaitsolution.telesoin.domain.partage;

/**
 * Établissement propriétaire d'une donnée. Objet valeur, jamais une simple chaîne : c'est le
 * discriminant de cloisonnement (AD-05) et il doit être impossible de le confondre avec un autre
 * identifiant en le passant en paramètre.
 *
 * <p>Sérialisable : il fait partie de l'identité déposée dans la session HTTP, que les instances de
 * l'API partagent en base (ADR-0049).
 */
public record IdentifiantEtablissement(String code) implements java.io.Serializable {

    public IdentifiantEtablissement {
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.partage.identifiant-etablissement-obligatoire",
                    "L'identifiant d'établissement est obligatoire.");
        }
        code = code.trim().toUpperCase();
    }

    /** Santé Québec Abitibi-Témiscamingue. */
    public static IdentifiantEtablissement abitibiTemiscamingue() {
        return new IdentifiantEtablissement("SQ-AT");
    }

    /** Santé Québec Capitale-Nationale — Universitaire. */
    public static IdentifiantEtablissement capitaleNationale() {
        return new IdentifiantEtablissement("SQ-CN");
    }

    @Override
    public String toString() {
        return code;
    }
}
