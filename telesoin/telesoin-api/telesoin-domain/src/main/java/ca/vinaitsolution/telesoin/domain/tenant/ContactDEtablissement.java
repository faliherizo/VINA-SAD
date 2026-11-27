package ca.vinaitsolution.telesoin.domain.tenant;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/**
 * Une personne à joindre chez l'organisme pour un établissement (DYN-SA-01, US-548, ADR-0148) : le responsable du
 * contrat, de la sécurité de l'information, de la protection des renseignements, le contact technique…
 *
 * <p>La fonction est un texte, non une liste fermée : chaque organisme nomme ses responsables à sa manière, et la
 * plateforme ne décide rien d'après elle — c'est l'exploitation qui sait à qui écrire. Le téléphone est facultatif;
 * le courriel ne l'est pas : un contact qu'on ne peut pas joindre par écrit ne laisse pas de trace de l'échange.
 *
 * @param telephone {@code null} s'il n'est pas donné
 */
public record ContactDEtablissement(String fonction, String nom, String courriel, String telephone) {

    static final int FONCTION_AU_PLUS = 80;
    static final int NOM_AU_PLUS = 120;
    static final int COURRIEL_AU_PLUS = 254;

    private static final Pattern COURRIEL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final Pattern TELEPHONE = Pattern.compile("[0-9 +().-]{7,30}");

    public ContactDEtablissement {
        if (estVide(fonction) || fonction.strip().length() > FONCTION_AU_PLUS) {
            throw new RegleMetierViolee("refus.domaine.tenant.contact-fonction",
                    "Un contact porte sa fonction auprès de l'établissement (80 caractères au plus).");
        }
        if (estVide(nom) || nom.strip().length() > NOM_AU_PLUS) {
            throw new RegleMetierViolee("refus.domaine.tenant.contact-nom",
                    "Un contact porte un nom (120 caractères au plus).");
        }
        String adresse = courriel == null ? "" : courriel.strip();
        if (adresse.length() > COURRIEL_AU_PLUS || !COURRIEL.matcher(adresse).matches()) {
            throw new RegleMetierViolee("refus.domaine.tenant.contact-courriel",
                    "« {{courriel}} » n'est pas une adresse de courriel valide.",
                    ParametreDeRefus.texte("courriel", adresse));
        }
        String numero = estVide(telephone) ? null : telephone.strip();
        if (numero != null && !TELEPHONE.matcher(numero).matches()) {
            throw new RegleMetierViolee("refus.domaine.tenant.contact-telephone",
                    "« {{telephone}} » n'est pas un numéro de téléphone : chiffres, espaces, +, (, ), . et -, "
                            + "de 7 à 30 caractères.",
                    ParametreDeRefus.texte("telephone", numero));
        }
        fonction = fonction.strip();
        nom = nom.strip();
        courriel = adresse;
        telephone = numero;
    }

    /** Deux contacts se confondent s'ils ont la même fonction et le même courriel, casse ignorée. */
    boolean confonduAvec(ContactDEtablissement autre) {
        return fonction.equalsIgnoreCase(autre.fonction) && courriel.equalsIgnoreCase(autre.courriel);
    }

    private static boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }
}
