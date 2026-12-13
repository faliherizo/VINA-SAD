package ca.vinaitsolution.telesoin.domain.usager;

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Le prénom, le nom et la date de naissance que l'usager saisit dans sa demande d'accès (US-650, ADR-0244). Les noms
 * se comparent à ceux de la fiche une fois <strong>normalisés</strong> : sans accent, sans casse, les espaces, traits
 * d'union et apostrophes ramenés à un seul blanc — « Lévesque-Côté » concorde avec « levesque cote ».
 */
public record IdentiteDeclaree(String prenom, String nom, LocalDate dateDeNaissance) {

    static final int LONGUEUR_MAXIMALE = 100;
    private static final Pattern DIACRITIQUES = Pattern.compile("\\p{M}+");
    private static final Pattern SEPARATEURS = Pattern.compile("[\\s\\-'’]+");

    public IdentiteDeclaree {
        prenom = prenom == null ? "" : prenom.strip();
        nom = nom == null ? "" : nom.strip();
        if (!renseigne(prenom) || !renseigne(nom) || dateDeNaissance == null) {
            throw DemandeDAccesInvalide.identite();
        }
    }

    /** Vrai si la fiche porte ce prénom, ce nom (normalisés) et cette date de naissance. */
    public boolean concordeAvec(Usager fiche) {
        return dateDeNaissance.equals(fiche.dateDeNaissance()) && normaliser(nom).equals(normaliser(fiche.nom()))
                && normaliser(prenom).equals(normaliser(fiche.prenom()));
    }

    /** La forme de comparaison d'un nom : sans accent ni casse, séparateurs ramenés à un blanc. */
    static String normaliser(String texte) {
        String sansAccent = DIACRITIQUES.matcher(Normalizer.normalize(texte == null ? "" : texte, Normalizer.Form.NFD))
                .replaceAll("");
        return SEPARATEURS.matcher(sansAccent).replaceAll(" ").strip().toLowerCase(Locale.ROOT);
    }

    private static boolean renseigne(String texte) {
        return !texte.isEmpty() && texte.length() <= LONGUEUR_MAXIMALE;
    }
}
