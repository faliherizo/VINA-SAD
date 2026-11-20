package ca.vinaitsolution.telesoin.domain.signature;

import java.util.Optional;

/**
 * La forme canonique d'un document : une ligne {@code cle=valeur} par champ, dans un ordre fixé par la
 * source, valeurs échappées (ADR-0041).
 *
 * <p>Écrite champ par champ plutôt que tirée de la représentation textuelle des objets : ajouter un
 * attribut à un enregistrement ne doit pas changer l'empreinte d'un document signé avant lui. Une source
 * qui enrichit sa forme n'ajoute une ligne que lorsque la valeur existe, pour la même raison.
 */
public final class FormeCanonique {

    private final StringBuilder texte = new StringBuilder();

    private FormeCanonique() {
    }

    /** Une forme qui commence par la nature du document, pour que deux types ne se confondent jamais. */
    public static FormeCanonique de(TypeDeDocument type) {
        return new FormeCanonique().ligne("nature", type.code());
    }

    /** Ajoute une ligne; une valeur absente s'écrit vide, jamais « null ». */
    public FormeCanonique ligne(String cle, Object valeur) {
        texte.append(cle).append('=').append(echapper(valeur == null ? "" : String.valueOf(valeur))).append('\n');
        return this;
    }

    /** Ajoute une ligne pour une valeur facultative, vide si elle est absente. */
    public FormeCanonique ligne(String cle, Optional<?> valeur) {
        return ligne(cle, valeur.orElse(null));
    }

    public String texte() {
        return texte.toString();
    }

    private static String echapper(String valeur) {
        return valeur.replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r");
    }
}
