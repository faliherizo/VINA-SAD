package ca.vinaitsolution.telesoin.application.bdd.planification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.route.CompositionDesRoutes;
import ca.vinaitsolution.telesoin.domain.route.CompositionDesRoutes.Categorie;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Étapes de la composition des routes (US-480, critère 6.1, ADR-0119). */
public class EtapesDeLaCompositionDesRoutes {

    private static final IdentifiantValeur INFIRMIERE = new IdentifiantValeur(new UUID(48, 1));
    private static final IdentifiantValeur AUXILIAIRE = new IdentifiantValeur(new UUID(48, 2));
    private static final IdentifiantValeur SOINS = new IdentifiantValeur(new UUID(48, 3));

    private final Map<String, Categorie> personnes = new LinkedHashMap<>();
    private CompositionDesRoutes composition = CompositionDesRoutes.LIBRE;

    @Etantdonné("une infirmière interne, une auxiliaire interne et une prestataire externe")
    public void personnes() {
        personnes.put("l'infirmière", new Categorie(Optional.of(INFIRMIERE), false));
        personnes.put("l'auxiliaire", new Categorie(Optional.of(AUXILIAIRE), false));
        personnes.put("la prestataire", new Categorie(Optional.of(AUXILIAIRE), true));
    }

    @Quand("les routes se composent sans réglage")
    public void sansReglage() {
        composition = CompositionDesRoutes.LIBRE;
    }

    @Quand("les soins infirmiers sont réservés aux infirmières")
    public void reserves() {
        composition = new CompositionDesRoutes(true, false, Map.of(SOINS, Set.of(INFIRMIERE)));
    }

    @Quand("les prestataires externes sont écartés des routes")
    public void sansExternes() {
        composition = new CompositionDesRoutes(false, true, Map.of());
    }

    @Alors("{string} peuvent tenir les soins infirmiers")
    public void tiennent(String attendues) {
        Set<IdentifiantValeur> exigees = composition.exigencesDe(Set.of(), SOINS);
        assertThat(personnes.entrySet().stream().filter(personne -> composition.admet(personne.getValue()))
                .filter(personne -> composition.competencesDe(Set.of(), personne.getValue()).containsAll(exigees))
                .map(Map.Entry::getKey)).containsExactlyElementsOf(Arrays.asList(attendues.split(", ")));
    }

    @Alors("{string} entrent aux routes")
    public void entrent(String attendues) {
        assertThat(personnes.entrySet().stream().filter(personne -> composition.admet(personne.getValue()))
                .map(Map.Entry::getKey)).containsExactlyElementsOf(Arrays.asList(attendues.split(", ")));
    }
}
