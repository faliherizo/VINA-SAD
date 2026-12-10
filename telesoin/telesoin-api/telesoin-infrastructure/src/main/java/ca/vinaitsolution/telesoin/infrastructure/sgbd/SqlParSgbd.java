package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Une instruction SQL d'un adaptateur, dans chacune de ses versions par SGBD (ADR-0213).
 *
 * <p>Chaque module porté garde son SQL près de son adaptateur, et non dans un dialecte central qui grossirait à
 * chaque module : l'adaptateur déclare l'instruction commune, ou une version par SGBD là où la syntaxe diverge
 * ({@code on conflict} contre {@code merge}). Une instruction sans version pour le SGBD servi refuse de s'exécuter.
 */
public final class SqlParSgbd {

    private final String nom;
    private final Map<Sgbd, String> versions;

    private SqlParSgbd(String nom, Map<Sgbd, String> versions) {
        this.nom = nom;
        this.versions = versions;
    }

    /** Une instruction que tous les SGBD pris en charge comprennent telle quelle. */
    public static SqlParSgbd commune(String nom, String sql) {
        Map<Sgbd, String> versions = new EnumMap<>(Sgbd.class);
        for (Sgbd sgbd : Sgbd.values()) {
            versions.put(sgbd, exigerUnTexte(sql, nom));
        }
        return new SqlParSgbd(exigerUnTexte(nom, "nom"), Collections.unmodifiableMap(versions));
    }

    /** Une instruction écrite pour chaque SGBD; ceux qui manquent la refuseront. */
    public static SqlParSgbd selon(String nom, Map<Sgbd, String> versions) {
        if (versions.isEmpty()) {
            throw new IllegalArgumentException("L'instruction « " + nom + " » n'a aucune version.");
        }
        Map<Sgbd, String> copie = new EnumMap<>(Sgbd.class);
        versions.forEach((sgbd, sql) -> copie.put(Objects.requireNonNull(sgbd), exigerUnTexte(sql, nom)));
        return new SqlParSgbd(exigerUnTexte(nom, "nom"), Collections.unmodifiableMap(copie));
    }

    /**
     * La version de cette instruction pour ce SGBD.
     *
     * @throws SgbdNonPrisEnCharge si le module n'a pas encore été porté vers ce SGBD
     */
    public String pour(Sgbd sgbd) {
        String sql = versions.get(sgbd);
        if (sql == null) {
            throw new SgbdNonPrisEnCharge(sgbd, nom);
        }
        return sql;
    }

    /** Nom de l'instruction, pour les messages. */
    public String nom() {
        return nom;
    }

    private static String exigerUnTexte(String texte, String quoi) {
        if (texte == null || texte.isBlank()) {
            throw new IllegalArgumentException("Texte vide pour « " + quoi + " ».");
        }
        return texte;
    }
}
