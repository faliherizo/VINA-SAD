package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Une fonctionnalité à l'intérieur d'un module, que l'exploitation peut retirer à un établissement sans retirer le
 * module (US-567, ADR-0167) : la messagerie avec l'usager, un type de rapport. Elle est déclarée par le module, et
 * son état par établissement est un réglage booléen du module, vrai par défaut : la retirer se signe et se versionne
 * comme tout réglage (DYN-SA-05).
 *
 * @param module module qui la déclare et qui doit être actif pour qu'elle soit offerte
 * @param nom    nom court, en camelCase, unique dans le module
 */
public record CleDeFonctionnalite(CleDeModule module, String nom) implements Comparable<CleDeFonctionnalite> {

    /** Préfixe du réglage qui porte l'état de la fonctionnalité dans le schéma du module. */
    public static final String PREFIXE_DU_REGLAGE = "fonctionnalite";

    private static final Pattern NOM = Pattern.compile("[a-z][a-zA-Z0-9]{0,40}");

    public CleDeFonctionnalite {
        if (module == null) {
            throw new RegleMetierViolee("refus.domaine.plateforme.fonctionnalite-sans-module",
                    "Une fonctionnalité appartient à un module.");
        }
        if (nom == null || !NOM.matcher(nom).matches()) {
            throw new RegleMetierViolee("refus.domaine.plateforme.nom-de-fonctionnalite-invalide",
                    "Nom de fonctionnalité invalide : « {{nom}} ».", ParametreDeRefus.texte("nom", String.valueOf(nom)));
        }
    }

    public CleDeFonctionnalite(String module, String nom) {
        this(new CleDeModule(module), nom);
    }

    /** Clé lue par l'interface, à côté des clés de modules : « communication.messagerieUsager ». */
    public String valeur() {
        return module.valeur() + "." + nom;
    }

    /** Clé du réglage booléen du module : « fonctionnaliteMessagerieUsager ». */
    public String reglage() {
        return PREFIXE_DU_REGLAGE + Character.toUpperCase(nom.charAt(0)) + nom.substring(1);
    }

    /** La fonctionnalité que porte ce réglage du module, s'il en porte une. */
    static Optional<CleDeFonctionnalite> duReglage(CleDeModule module, ChampDeConfiguration champ) {
        String cle = champ.cle();
        if (!cle.startsWith(PREFIXE_DU_REGLAGE) || cle.length() == PREFIXE_DU_REGLAGE.length()
                || !Character.isUpperCase(cle.charAt(PREFIXE_DU_REGLAGE.length()))) {
            return Optional.empty();
        }
        String reste = cle.substring(PREFIXE_DU_REGLAGE.length());
        return Optional.of(new CleDeFonctionnalite(module, Character.toLowerCase(reste.charAt(0)) + reste.substring(1)));
    }

    @Override
    public int compareTo(CleDeFonctionnalite autre) {
        return valeur().compareTo(autre.valeur());
    }

    @Override
    public String toString() {
        return valeur();
    }
}
