package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.AdresseDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotHistoriqueDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Sources tirées de la fiche SAD de l'usager (critères 3.2 et 4.4, US-614, ADR-0217) : sa langue de communication,
 * l'adresse de son lieu de prestation, toutes ses adresses et ses personnes-ressources.
 *
 * <p>Rangée avec le catalogue, comme {@link SourcesDeLaFicheUsager} : le module des questionnaires requiert celui des
 * usagers, non l'inverse. La fiche se lit par les ports du module « usager » ({@link DepotFichesUsager},
 * {@link DepotHistoriqueDeLaFiche}), et chaque valeur de référentiel par la liste de l'établissement, désactivée
 * comprise : ce que la fiche a retenu reste lisible. La date de la donnée est celle de la dernière révision de la
 * fiche; une fiche sans historique se date de la lecture.
 */
public class SourcesDeLaFicheSad implements SourcesDuDossier {

    public static final String LANGUE = "USAGER.LANGUE";
    public static final String LIEU_DE_PRESTATION = "USAGER.LIEU_DE_PRESTATION";
    public static final String ADRESSES = "USAGER.ADRESSES";
    public static final String PERSONNES_RESSOURCES = "USAGER.PERSONNES_RESSOURCES";

    private static final List<String> REFERENTIELS = List.of(ReferentielsDeLaFiche.LANGUE,
            ReferentielsDeLaFiche.TYPE_D_ADRESSE, ReferentielsDeLaFiche.LIEN_AVEC_L_USAGER,
            ReferentielsDeLaFiche.ROLE_DE_PERSONNE_RESSOURCE);

    private static final Map<String, BiFunction<ContenuDeLaFiche, Function<IdentifiantValeur, String>,
            Optional<String>>> LECTURES = Map.of(
                    LANGUE, (contenu, libelle) -> contenu.langue().map(libelle),
                    LIEU_DE_PRESTATION, (contenu, libelle) -> contenu.lieuDePrestation().map(AdresseDeLUsager::postale),
                    ADRESSES, (contenu, libelle) -> enLignes(contenu.adresses().stream()
                            .map(adresse -> adresse.enClair(libelle)).toList()),
                    PERSONNES_RESSOURCES, (contenu, libelle) -> enLignes(contenu.personnesRessources().stream()
                            .map(personne -> personne.enClair(libelle)).toList()));

    private final DepotFichesUsager fiches;
    private final DepotHistoriqueDeLaFiche historique;
    private final ConsulterLesReferentiels referentiels;

    public SourcesDeLaFicheSad(DepotFichesUsager fiches, DepotHistoriqueDeLaFiche historique,
                               ConsulterLesReferentiels referentiels) {
        this.fiches = fiches;
        this.historique = historique;
        this.referentiels = referentiels;
    }

    @Override
    public List<SourceDeclaree> declarees() {
        return List.of(
                new SourceDeclaree(LANGUE, "Langue de communication (fiche SAD)", TypeQuestion.TEXTE),
                new SourceDeclaree(LIEU_DE_PRESTATION, "Adresse du lieu de prestation (fiche SAD)", TypeQuestion.TEXTE),
                new SourceDeclaree(ADRESSES, "Adresses de l'usager, une par ligne (fiche SAD)", TypeQuestion.TEXTE),
                new SourceDeclaree(PERSONNES_RESSOURCES, "Personnes-ressources, une par ligne (fiche SAD)",
                        TypeQuestion.TEXTE));
    }

    @Override
    public Map<String, OrigineDuPreremplissage> lire(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                     Set<String> codes, Instant maintenant) {
        Map<String, OrigineDuPreremplissage> lues = new LinkedHashMap<>();
        Optional<FicheUsager> fiche = codes.stream().anyMatch(LECTURES::containsKey)
                ? fiches.deLUsager(contexte, usager) : Optional.empty();
        if (fiche.isEmpty()) {
            return lues;
        }
        ContenuDeLaFiche contenu = fiche.get().contenu();
        Function<IdentifiantValeur, String> libelle = libelles(contexte.etablissement());
        Instant revisee = historique.deLUsager(contexte, usager).stream().findFirst()
                .map(version -> version.modification().survenueA()).orElse(maintenant);
        declarees().stream().filter(source -> codes.contains(source.code())).forEach(source ->
                LECTURES.get(source.code()).apply(contenu, libelle).ifPresent(valeur -> lues.put(source.code(),
                        OrigineDuPreremplissage.extrait(source.code(), source.libelle(), valeur, revisee))));
        return lues;
    }

    /** Les libellés des listes que la fiche cite, chargées une fois pour la lecture, désactivées comprises. */
    private Function<IdentifiantValeur, String> libelles(IdentifiantEtablissement etablissement) {
        Map<IdentifiantValeur, String> libelles = new HashMap<>();
        REFERENTIELS.forEach(type -> referentiels.referentiel(etablissement, type).valeurs()
                .forEach(valeur -> libelles.putIfAbsent(valeur.id(), valeur.libelles().francais())));
        return id -> libelles.getOrDefault(id, "");
    }

    private static Optional<String> enLignes(List<String> lignes) {
        return lignes.isEmpty() ? Optional.empty() : Optional.of(String.join("\n", lignes));
    }
}
