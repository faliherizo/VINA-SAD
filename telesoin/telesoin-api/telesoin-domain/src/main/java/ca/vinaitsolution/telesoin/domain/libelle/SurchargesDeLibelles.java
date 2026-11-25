package ca.vinaitsolution.telesoin.domain.libelle;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Les libellés de l'interface d'un établissement : ceux qui sont livrés, et ce qu'il en a surchargé
 * (critère 1.2, ADR-0087).
 *
 * <p>Le fichier livré reste la référence : une surcharge ne vaut que pour l'établissement qui l'a
 * saisie, et la plus récente pour une clé et une langue fait foi. Une surcharge est refusée si elle
 * porte une clé inconnue, est vide, trop longue, sur plusieurs lignes, contient du HTML, ou ne garde
 * pas exactement les paramètres {@code {{nom}}} du libellé livré.
 */
public final class SurchargesDeLibelles {

    /** Assez pour renommer le plus long texte livré (522 caractères, ADR-0108); vérifié sur les fichiers livrés. */
    public static final int LONGUEUR_MAXIMALE = 1000;

    /*
     * Aucun HTML : l'interface affiche le texte tel quel, mais un chevron ou une entité saisis ici
     * finiraient tôt ou tard dans un export ou un courriel qui, lui, les interpréterait.
     */
    private static final Pattern BALISE_OU_ENTITE = Pattern.compile("[<>]|&#?\\w+;");
    private static final Pattern CARACTERE_DE_CONTROLE = Pattern.compile("\\p{Cntrl}");

    private final CatalogueDesLibelles catalogue;
    private final List<SurchargeDeLibelle> historique;

    /** @param historique les surcharges de l'établissement, de la plus ancienne à la plus récente */
    public SurchargesDeLibelles(CatalogueDesLibelles catalogue, List<SurchargeDeLibelle> historique) {
        this.catalogue = catalogue;
        this.historique = List.copyOf(historique);
    }

    public CatalogueDesLibelles catalogue() {
        return catalogue;
    }

    /** La surcharge qui fait foi pour cette clé et cette langue, s'il y en a une. */
    public Optional<SurchargeDeLibelle> enVigueur(CleDeLibelle cle, LangueDeLibelle langue) {
        return historique.reversed().stream()
                .filter(surcharge -> surcharge.cle().equals(cle) && surcharge.langue().equals(langue))
                .findFirst()
                .filter(surcharge -> !surcharge.estUnRetourAuLibelleLivre());
    }

    /** Les libellés qui s'affichent dans cette langue : la surcharge en vigueur, sinon le livré. */
    public SortedMap<CleDeLibelle, String> effectifs(LangueDeLibelle langue) {
        SortedMap<CleDeLibelle, String> effectifs = new TreeMap<>(catalogue.livres(langue));
        effectifs.replaceAll((cle, livre) -> enVigueur(cle, langue).flatMap(SurchargeDeLibelle::valeur).orElse(livre));
        return effectifs;
    }

    /** L'historique d'une clé, toutes langues, du plus ancien au plus récent. */
    public List<SurchargeDeLibelle> historique(CleDeLibelle cle) {
        return historique.stream().filter(surcharge -> surcharge.cle().equals(cle)).toList();
    }

    /**
     * Surcharge un libellé.
     *
     * @throws LibelleInvalide si la clé ou la langue est inconnue, ou si le texte viole une règle
     */
    public SurchargeDeLibelle surcharger(CleDeLibelle cle, LangueDeLibelle langue, String texte, String auteur,
                                        Instant saisieA) {
        String livre = catalogue.livre(cle, langue);
        String retenu = exigerUnTexteValide(texte);
        exigerLesMemesParametres(livre, retenu);
        return new SurchargeDeLibelle(cle, langue, Optional.of(retenu), auteur, saisieA);
    }

    /**
     * Revient au libellé livré, par une surcharge sans valeur.
     *
     * @throws LibelleInvalide si aucune surcharge n'est en vigueur : il n'y a rien à rétablir
     */
    public SurchargeDeLibelle retablir(CleDeLibelle cle, LangueDeLibelle langue, String auteur, Instant saisieA) {
        catalogue.livre(cle, langue);
        if (enVigueur(cle, langue).isEmpty()) {
            throw new LibelleInvalide("« %s » (%s) affiche déjà le libellé livré.".formatted(cle, langue));
        }
        return new SurchargeDeLibelle(cle, langue, Optional.empty(), auteur, saisieA);
    }

    private static String exigerUnTexteValide(String texte) {
        String retenu = texte == null ? "" : texte.strip();
        if (retenu.isEmpty()) {
            throw new LibelleInvalide("Le libellé ne peut pas être vide : « Revenir au libellé livré » rend celui "
                    + "d'origine.");
        }
        if (retenu.length() > LONGUEUR_MAXIMALE) {
            throw new LibelleInvalide("Le libellé compte %d caractères : %d au plus."
                    .formatted(retenu.length(), LONGUEUR_MAXIMALE));
        }
        if (CARACTERE_DE_CONTROLE.matcher(retenu).find()) {
            throw new LibelleInvalide("Le libellé tient sur une seule ligne, sans caractère de contrôle.");
        }
        if (BALISE_OU_ENTITE.matcher(retenu).find()) {
            throw new LibelleInvalide("Le libellé est du texte seul : ni chevron « < > », ni balise, ni entité HTML.");
        }
        return retenu;
    }

    private static void exigerLesMemesParametres(String livre, String retenu) {
        SortedSet<String> attendus = ParametresDInterpolation.de(livre);
        SortedSet<String> trouves = ParametresDInterpolation.de(retenu);
        if (!attendus.equals(trouves)) {
            throw new LibelleInvalide("Le libellé doit garder exactement les paramètres du libellé livré : %s (trouvés : %s)."
                    .formatted(nommer(attendus), nommer(trouves)));
        }
    }

    private static String nommer(SortedSet<String> parametres) {
        return parametres.isEmpty() ? "aucun"
                : String.join(", ", parametres.stream().map(nom -> "{{" + nom + "}}").toList());
    }
}
