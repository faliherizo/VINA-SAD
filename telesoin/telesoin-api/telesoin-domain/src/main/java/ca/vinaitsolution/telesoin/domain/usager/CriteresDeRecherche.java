package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Critères distincts de recherche d'un usager (critère 3.3 du Devis) : nom, prénom, date de
 * naissance, NAM, numéro de dossier, adresse et identifiant source. Les critères donnés se cumulent.
 *
 * <p>Distincts, non un seul terme : « 1952 » est une année de naissance pour l'un, un numéro civique
 * pour l'autre, et une recherche qui devine produit des listes que personne ne sait lire. Le nom, le
 * prénom et l'adresse se cherchent par leur début, sans égard à la casse; le NAM, le numéro de dossier
 * et l'identifiant source, qui se recopient d'un document, se cherchent exactement.
 *
 * <p>Au moins un critère : une recherche sans critère rendrait tout le registre, ce que la liste du
 * registre fait déjà, paginée.
 */
public record CriteresDeRecherche(Optional<String> nom, Optional<String> prenom,
                                  Optional<LocalDate> dateDeNaissance, Optional<String> nam,
                                  Optional<String> numeroDeDossier, Optional<String> adresse,
                                  Optional<String> identifiantSource) {

    public CriteresDeRecherche {
        nom = minuscules(nom, "Le nom cherché");
        prenom = minuscules(prenom, "Le prénom cherché");
        dateDeNaissance = dateDeNaissance == null ? Optional.empty() : dateDeNaissance;
        nam = SaisieDeFiche.facultatif(nam, 20, "Le NAM cherché")
                .map(valeur -> valeur.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT));
        numeroDeDossier = SaisieDeFiche.facultatif(numeroDeDossier, 32, "Le numéro de dossier cherché")
                .map(valeur -> valeur.toUpperCase(Locale.ROOT));
        adresse = minuscules(adresse, "L'adresse cherchée");
        identifiantSource = SaisieDeFiche.facultatif(identifiantSource, 64, "L'identifiant source cherché");
        if (Stream.of(nom, prenom, dateDeNaissance, nam, numeroDeDossier, adresse, identifiantSource)
                .allMatch(Optional::isEmpty)) {
            throw new RegleMetierViolee("refus.domaine.usager.precisez-moins-critere-recherche",
                    "Précisez au moins un critère de recherche.");
        }
    }

    private static Optional<String> minuscules(Optional<String> valeur, String champ) {
        return SaisieDeFiche.facultatif(valeur, 120, champ).map(texte -> texte.toLowerCase(Locale.ROOT));
    }
}
