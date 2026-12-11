package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Une adresse de l'usager (critère 3.2 du Devis), en champs structurés.
 *
 * <p>Structurée plutôt qu'en un seul texte : la planification et les routes (lots E et H) la
 * géocoderont, et un géocodeur lit un numéro civique, une municipalité et un code postal, non une
 * phrase. Aucune coordonnée n'est calculée ici : une position inventée enverrait une intervenante au
 * mauvais endroit, ce qui est pire que pas de position.
 *
 * @param type             nature de l'adresse (référentiel {@code type-d-adresse})
 * @param adresseCivique   numéro civique et rue
 * @param complement       appartement, unité, case postale
 * @param municipalite     municipalité
 * @param province         province ou État, s'il est précisé
 * @param codePostal       code postal canadien, normalisé « A1A 1A1 »
 * @param lieuDePrestation vrai pour l'adresse où les services sont rendus — une seule par fiche
 * @param indications      indications d'accès : entrée, stationnement, code de porte
 */
public record AdresseDeLUsager(IdentifiantValeur type, String adresseCivique, Optional<String> complement,
                               String municipalite, Optional<String> province, Optional<String> codePostal,
                               boolean lieuDePrestation, Optional<String> indications) {

    /* Les établissements visés sont au Québec : le code postal canadien est la forme attendue. */
    private static final Pattern CODE_POSTAL = Pattern.compile("[A-Z]\\d[A-Z] ?\\d[A-Z]\\d");

    public AdresseDeLUsager {
        if (type == null) {
            throw new RegleMetierViolee("refus.domaine.usager.adresse-precise-sa-nature-domicile-adresse",
                    "Une adresse précise sa nature (domicile, adresse postale…).");
        }
        adresseCivique = SaisieDeFiche.exige(adresseCivique, 200, "Le numéro civique et la rue");
        complement = SaisieDeFiche.facultatif(complement, 100, "Le complément d'adresse");
        municipalite = SaisieDeFiche.exige(municipalite, 120, "La municipalité");
        province = SaisieDeFiche.facultatif(province, 60, "La province");
        codePostal = normaliser(codePostal);
        indications = SaisieDeFiche.facultatif(indications, 500, "Les indications d'accès");
    }

    private static Optional<String> normaliser(Optional<String> codePostal) {
        Optional<String> saisi = SaisieDeFiche.facultatif(codePostal, 7, "Le code postal")
                .map(code -> code.toUpperCase().replace(" ", ""));
        saisi.filter(code -> !CODE_POSTAL.matcher(code).matches()).ifPresent(code -> {
            throw new RegleMetierViolee("refus.domaine.usager.code-postal-forme-a1a-1a1",
                    "Le code postal « {{code}} » n'a pas la forme A1A 1A1.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        });
        return saisi.map(code -> code.substring(0, 3) + " " + code.substring(3));
    }

    /**
     * L'adresse seule, en une ligne — sans sa nature ni ses indications d'accès : ce qu'un formulaire reprend quand il
     * demande où l'usager reçoit ses services (US-614).
     */
    public String postale() {
        StringJoiner ligne = new StringJoiner(", ");
        ligne.add(adresseCivique);
        complement.ifPresent(ligne::add);
        ligne.add(municipalite + province.map(valeur -> " (" + valeur + ")").orElse(""));
        codePostal.ifPresent(ligne::add);
        return ligne.toString();
    }

    /** L'adresse en une ligne, telle que l'historique la conserve et qu'un écran la lit. */
    public String enClair(Function<IdentifiantValeur, String> libelle) {
        String suite = (lieuDePrestation ? " — lieu de prestation" : "")
                + indications.map(texte -> " — accès : " + texte).orElse("");
        return libelle.apply(type) + " : " + postale() + suite;
    }
}
