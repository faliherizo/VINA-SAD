package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * Un champ de la fiche qui a changé, avec sa valeur avant et après (critère 3.4 du Devis).
 *
 * <p>Les valeurs sont conservées <strong>en clair</strong>, telles qu'on les lisait au moment du
 * changement — libellés de référentiel compris. L'historique dit ce que l'équipe voyait : relire un
 * identifiant de valeur renommée depuis ferait dire à l'historique ce qui n'a jamais été écrit.
 *
 * @param champ clé du champ (voir {@link #LIBELLES})
 * @param avant valeur avant, {@code null} si le champ était vide
 * @param apres valeur après, {@code null} si le champ a été vidé
 */
public record ChangementDeChamp(String champ, String avant, String apres) {

    public static final String NAM = "nam";
    public static final String NOM = "nom";
    public static final String PRENOM = "prenom";
    public static final String DATE_DE_NAISSANCE = "dateDeNaissance";
    public static final String TELEPHONE = "telephone";
    public static final String COURRIEL = "courriel";
    public static final String NUMERO_DE_DOSSIER = "numeroDeDossier";
    public static final String LANGUE = "langue";
    public static final String PREFERENCES = "preferences";
    public static final String ADRESSES = "adresses";
    public static final String PERSONNES_RESSOURCES = "personnesRessources";
    public static final String IDENTIFIANTS_SOURCES = "identifiantsSources";

    /** Libellé de chaque champ, dans l'ordre où la fiche les présente. */
    public static final Map<String, String> LIBELLES = libelles(
            NAM, "Numéro d'assurance maladie", NOM, "Nom de famille", PRENOM, "Prénom",
            DATE_DE_NAISSANCE, "Date de naissance", TELEPHONE, "Téléphone", COURRIEL, "Courriel",
            NUMERO_DE_DOSSIER, "Numéro de dossier", LANGUE, "Langue", PREFERENCES, "Préférences",
            ADRESSES, "Adresses", PERSONNES_RESSOURCES, "Personnes-ressources",
            IDENTIFIANTS_SOURCES, "Identifiants sources");

    public ChangementDeChamp {
        if (champ == null || !LIBELLES.containsKey(champ)) {
            throw new RegleMetierViolee("refus.domaine.usager.champ-fiche-inconnu",
                    "Champ de fiche inconnu : « {{champ}} ».",
                    ParametreDeRefus.texte("champ", String.valueOf(champ)));
        }
        if (Objects.equals(avant, apres)) {
            throw new RegleMetierViolee("refus.domaine.usager.changement-porte-valeur-change",
                    "Un changement porte sur une valeur qui change.");
        }
    }

    /** Le libellé du champ, tel que l'historique le présente. */
    public String libelle() {
        return LIBELLES.get(champ);
    }

    /** Les champs d'identité qui diffèrent entre deux versions de l'identité. */
    public static List<ChangementDeChamp> deLIdentite(Usager.Identite avant, Usager.Identite apres) {
        List<ChangementDeChamp> changements = new ArrayList<>();
        comparer(changements, NAM, avant.nam().valeur(), apres.nam().valeur());
        comparer(changements, NOM, avant.nom(), apres.nom());
        comparer(changements, PRENOM, avant.prenom(), apres.prenom());
        comparer(changements, DATE_DE_NAISSANCE, avant.dateDeNaissance().toString(), apres.dateDeNaissance().toString());
        comparer(changements, TELEPHONE, avant.telephone(), apres.telephone());
        comparer(changements, COURRIEL, avant.courriel(), apres.courriel());
        return List.copyOf(changements);
    }

    /** Les champs de la fiche SAD qui diffèrent entre deux contenus, les listes rendues en clair. */
    public static List<ChangementDeChamp> duContenu(ContenuDeLaFiche avant, ContenuDeLaFiche apres,
                                                    Function<IdentifiantValeur, String> libelle) {
        List<ChangementDeChamp> changements = new ArrayList<>();
        comparer(changements, NUMERO_DE_DOSSIER, avant.numeroDeDossier(), apres.numeroDeDossier());
        comparer(changements, LANGUE, avant.langue().map(libelle), apres.langue().map(libelle));
        comparer(changements, PREFERENCES, avant.preferences(), apres.preferences());
        comparer(changements, ADRESSES, avant.adressesEnClair(libelle), apres.adressesEnClair(libelle));
        comparer(changements, PERSONNES_RESSOURCES, avant.personnesEnClair(libelle), apres.personnesEnClair(libelle));
        comparer(changements, IDENTIFIANTS_SOURCES, avant.identifiantsEnClair(libelle),
                apres.identifiantsEnClair(libelle));
        return List.copyOf(changements);
    }

    private static Map<String, String> libelles(String... clesEtLibelles) {
        Map<String, String> ordonnes = new LinkedHashMap<>();
        for (int rang = 0; rang < clesEtLibelles.length; rang += 2) {
            ordonnes.put(clesEtLibelles[rang], clesEtLibelles[rang + 1]);
        }
        return Collections.unmodifiableMap(ordonnes);
    }

    private static void comparer(List<ChangementDeChamp> changements, String champ, Optional<String> avant,
                                 Optional<String> apres) {
        comparer(changements, champ, avant.orElse(null), apres.orElse(null));
    }

    private static void comparer(List<ChangementDeChamp> changements, String champ, String avant, String apres) {
        if (!Objects.equals(avant, apres)) {
            changements.add(new ChangementDeChamp(champ, avant, apres));
        }
    }
}
