package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Ce que la fiche SAD ajoute à l'identité de l'usager (critère 3.2 du Devis) : numéro de dossier,
 * langue, préférences, adresses, personnes-ressources et identifiants sources.
 *
 * <p>Tout y est facultatif : un usager inscrit avant la fiche n'a rien de cela, et lui prêter une
 * langue ou une adresse « par défaut » serait inventer. Les invariants portent sur ce qui est saisi :
 * une seule adresse de prestation — sinon l'intervenante ne saurait où aller —, aucun identifiant
 * source en double, et des listes bornées.
 *
 * @param numeroDeDossier numéro de dossier de l'établissement, en majuscules
 * @param langue          langue de communication (référentiel {@code langue})
 * @param preferences     préférences de l'usager : moment des visites, façon d'être joint…
 */
public record ContenuDeLaFiche(Optional<String> numeroDeDossier, Optional<IdentifiantValeur> langue,
                               Optional<String> preferences, List<AdresseDeLUsager> adresses,
                               List<PersonneRessource> personnesRessources,
                               List<IdentifiantSource> identifiantsSources) {

    static final int ADRESSES_AU_PLUS = 10;
    static final int PERSONNES_AU_PLUS = 20;
    static final int IDENTIFIANTS_AU_PLUS = 20;
    private static final Pattern NUMERO_DE_DOSSIER = Pattern.compile("[A-Z0-9][A-Z0-9./-]{0,31}");

    /** Une valeur de référentiel retenue par la fiche, avec le type auquel elle appartient. */
    public record ChoixDeReferentiel(String type, IdentifiantValeur valeur) {
    }

    public ContenuDeLaFiche {
        numeroDeDossier = numero(numeroDeDossier);
        langue = langue == null ? Optional.empty() : langue;
        preferences = SaisieDeFiche.facultatif(preferences, 1000, "Les préférences");
        adresses = borner(adresses, ADRESSES_AU_PLUS, "adresses");
        personnesRessources = borner(personnesRessources, PERSONNES_AU_PLUS, "personnes-ressources");
        identifiantsSources = borner(identifiantsSources, IDENTIFIANTS_AU_PLUS, "identifiants sources");
        if (adresses.stream().filter(AdresseDeLUsager::lieuDePrestation).count() > 1) {
            throw new RegleMetierViolee("refus.domaine.usager.seule-adresse-lieu-prestation-c-equipe-rend",
                    "Une seule adresse est le lieu de prestation : c'est là que l'équipe se rend.");
        }
        if (new HashSet<>(identifiantsSources).size() < identifiantsSources.size()) {
            throw new RegleMetierViolee("refus.domaine.usager.meme-identifiant-source-figure-deux-fois-fiche",
                    "Un même identifiant source figure deux fois à la fiche.");
        }
    }

    /** La fiche d'un usager à qui l'on n'a encore rien ajouté. */
    public static ContenuDeLaFiche vide() {
        return new ContenuDeLaFiche(Optional.empty(), Optional.empty(), Optional.empty(), List.of(), List.of(),
                List.of());
    }

    /** L'adresse où les services sont rendus, si la fiche en désigne une. */
    public Optional<AdresseDeLUsager> lieuDePrestation() {
        return adresses.stream().filter(AdresseDeLUsager::lieuDePrestation).findFirst();
    }

    /**
     * Les valeurs de référentiel que ce contenu choisit et que le précédent ne retenait pas.
     *
     * <p>Seul un choix nouveau doit porter sur une valeur active : garder une langue ou un lien
     * désactivés depuis ne réécrit rien, et l'exiger obligerait à les changer pour corriger un numéro
     * de téléphone (même règle que les rattachements, ADR-0024).
     */
    public List<ChoixDeReferentiel> choixNouveauxDepuis(ContenuDeLaFiche precedent) {
        Set<ChoixDeReferentiel> anciens = new HashSet<>(precedent.choix().toList());
        return choix().filter(choix -> !anciens.contains(choix)).distinct().toList();
    }

    /** Les identifiants sources que ce contenu ajoute au précédent : leur unicité se vérifie. */
    public List<IdentifiantSource> identifiantsAjoutesDepuis(ContenuDeLaFiche precedent) {
        return identifiantsSources.stream().filter(identifiant -> !precedent.identifiantsSources().contains(identifiant))
                .toList();
    }

    /** Les listes en clair, une ligne par élément, telles que l'historique les conserve. */
    Optional<String> adressesEnClair(Function<IdentifiantValeur, String> libelle) {
        return enLignes(adresses.stream().map(adresse -> adresse.enClair(libelle)));
    }

    Optional<String> personnesEnClair(Function<IdentifiantValeur, String> libelle) {
        return enLignes(personnesRessources.stream().map(personne -> personne.enClair(libelle)));
    }

    Optional<String> identifiantsEnClair(Function<IdentifiantValeur, String> libelle) {
        return enLignes(identifiantsSources.stream().map(identifiant -> identifiant.enClair(libelle)));
    }

    private Stream<ChoixDeReferentiel> choix() {
        return Stream.of(
                langue.stream().map(valeur -> new ChoixDeReferentiel(ReferentielsDeLaFiche.LANGUE, valeur)),
                adresses.stream().map(adresse -> new ChoixDeReferentiel(ReferentielsDeLaFiche.TYPE_D_ADRESSE,
                        adresse.type())),
                personnesRessources.stream().flatMap(personne -> Stream.of(
                        new ChoixDeReferentiel(ReferentielsDeLaFiche.LIEN_AVEC_L_USAGER, personne.lien()),
                        new ChoixDeReferentiel(ReferentielsDeLaFiche.ROLE_DE_PERSONNE_RESSOURCE, personne.role()))),
                identifiantsSources.stream().map(identifiant -> new ChoixDeReferentiel(
                        ReferentielsDeLaFiche.SYSTEME_SOURCE, identifiant.systeme())))
                .flatMap(Function.identity());
    }

    private static Optional<String> enLignes(Stream<String> lignes) {
        List<String> toutes = lignes.toList();
        return toutes.isEmpty() ? Optional.empty() : Optional.of(String.join("\n", toutes));
    }

    private static Optional<String> numero(Optional<String> saisi) {
        Optional<String> numero = SaisieDeFiche.facultatif(saisi, 32, "Le numéro de dossier").map(String::toUpperCase);
        numero.filter(valeur -> !NUMERO_DE_DOSSIER.matcher(valeur).matches()).ifPresent(valeur -> {
            throw new RegleMetierViolee("refus.domaine.usager.numero-dossier-contient-lettres-chiffres-points-tirets",
                    "Le numéro de dossier « {{valeur}} » ne contient que des lettres, des chiffres, des points, des tirets ou des barres obliques.",
                    ParametreDeRefus.texte("valeur", String.valueOf(valeur)));
        });
        return numero;
    }

    private static <T> List<T> borner(List<T> elements, int auPlus, String quoi) {
        List<T> copie = elements == null ? List.of() : List.copyOf(elements);
        if (copie.size() > auPlus) {
            throw new RegleMetierViolee("refus.domaine.usager.fiche-compte-plus",
                    "Une fiche compte au plus {{auPlus}} {{quoi}}.",
                    ParametreDeRefus.texte("auPlus", String.valueOf(auPlus)),
                    ParametreDeRefus.texte("quoi", String.valueOf(quoi)));
        }
        return copie;
    }
}
