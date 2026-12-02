package ca.vinaitsolution.telesoin.domain.bdd.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.usager.CriteresDeRecherche;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Quand;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Étapes de « Critères de recherche d'un usager » (US-402, CE-01 à CE-08). Une valeur entre guillemets dans le
 * tableau garde ses espaces : Cucumber rognerait sinon la cellule, et le cas d'un critère blanc disparaîtrait.
 */
public class EtapesDesCriteresDeRecherche {

    private CriteresDeRecherche criteres;
    private Throwable refus;

    @Quand("une recherche est formée sans aucun critère")
    public void sansCritere() {
        former(Map.of());
    }

    @Quand("une recherche est formée avec :")
    public void avec(Map<String, String> saisis) {
        Map<String, String> propres = new LinkedHashMap<>();
        saisis.forEach((cle, valeur) -> propres.put(cle, valeur == null ? null : valeur.replace("\"", "")));
        former(propres);
    }

    @Alors("la recherche est refusée : {string}")
    public void refusee(String raison) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(raison);
    }

    @Alors("le critère {string} cherché est {string}")
    public void critere(String cle, String attendu) {
        assertThat(refus).isNull();
        assertThat(valeurs().get(cle)).contains(attendu);
    }

    @Alors("aucun autre critère n'est cherché que {string}")
    public void seul(String cle) {
        valeurs().forEach((autre, valeur) -> {
            if (!autre.equals(cle)) {
                assertThat(valeur).as(autre).isEmpty();
            }
        });
    }

    private void former(Map<String, String> saisis) {
        refus = catchThrowable(() -> criteres = new CriteresDeRecherche(
                texte(saisis, "nom"), texte(saisis, "prenom"),
                texte(saisis, "dateDeNaissance").map(LocalDate::parse), texte(saisis, "nam"),
                texte(saisis, "numeroDeDossier"), texte(saisis, "adresse"), texte(saisis, "identifiantSource")));
    }

    private static Optional<String> texte(Map<String, String> saisis, String cle) {
        return Optional.ofNullable(saisis.get(cle));
    }

    private Map<String, Optional<String>> valeurs() {
        Map<String, Optional<String>> valeurs = new LinkedHashMap<>();
        valeurs.put("nom", criteres.nom());
        valeurs.put("prenom", criteres.prenom());
        valeurs.put("dateDeNaissance", criteres.dateDeNaissance().map(LocalDate::toString));
        valeurs.put("nam", criteres.nam());
        valeurs.put("numeroDeDossier", criteres.numeroDeDossier());
        valeurs.put("adresse", criteres.adresse());
        valeurs.put("identifiantSource", criteres.identifiantSource());
        return valeurs;
    }
}
