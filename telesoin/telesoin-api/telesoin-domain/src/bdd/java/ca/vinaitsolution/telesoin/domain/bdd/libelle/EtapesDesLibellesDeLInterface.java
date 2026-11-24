package ca.vinaitsolution.telesoin.domain.bdd.libelle;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.CleDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.SurchargeDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.SurchargesDeLibelles;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Étapes des libellés de l'interface surchargés par l'établissement (critère 1.2, US-438, ADR-0087). */
public class EtapesDesLibellesDeLInterface {

    private static final Instant MIDI = Instant.parse("2027-03-02T17:00:00Z");
    private static final CleDeLibelle MENU = new CleDeLibelle("navigation.administration.libelle");
    private static final CleDeLibelle BANDEAU = new CleDeLibelle("coquille.environnement.bandeau");

    private CatalogueDesLibelles catalogue;
    private final List<SurchargeDeLibelle> historique = new ArrayList<>();
    private RuntimeException refus;

    @Etantdonné("les libellés livrés de l'interface")
    public void livres() {
        catalogue = CatalogueDesLibelles.constituer(Map.of(
                LangueDeLibelle.FRANCAIS, Map.of(MENU, "Administration",
                        BANDEAU, "Environnement de {{environnement}} — les données affichées ne sont pas réelles."),
                new LangueDeLibelle("en"), Map.of(MENU, "Administration",
                        BANDEAU, "{{environnement}} environment — the data shown is not real.")));
    }

    @Quand("l'administration surcharge {string} en {string} par {string}")
    public void surcharger(String cle, String langue, String texte) {
        tenter(() -> surcharges().surcharger(new CleDeLibelle(cle), new LangueDeLibelle(langue), texte, "admin",
                MIDI.plusSeconds(historique.size())));
    }

    @Quand("l'administration surcharge {string} en {string} par un texte de {int} caractères")
    public void surchargerLongueur(String cle, String langue, int longueur) {
        surcharger(cle, langue, "x".repeat(longueur));
    }

    @Quand("l'administration revient au libellé livré de {string} en {string}")
    public void retablir(String cle, String langue) {
        tenter(() -> surcharges().retablir(new CleDeLibelle(cle), new LangueDeLibelle(langue), "admin",
                MIDI.plusSeconds(historique.size())));
    }

    private SurchargesDeLibelles surcharges() {
        return new SurchargesDeLibelles(catalogue, historique);
    }

    private void tenter(Supplier<SurchargeDeLibelle> geste) {
        try {
            historique.add(geste.get());
        } catch (RegleMetierViolee refuse) {
            refus = refuse;
        }
    }

    @Alors("le libellé {string} s'affiche {string} en {string}")
    public void affiche(String cle, String attendu, String langue) {
        assertThat(surcharges().effectifs(new LangueDeLibelle(langue))).containsEntry(new CleDeLibelle(cle), attendu);
    }

    @Alors("l'historique de {string} compte {int} gestes")
    public void gestes(String cle, int nombre) {
        assertThat(surcharges().historique(new CleDeLibelle(cle))).hasSize(nombre);
    }

    @Alors("la surcharge est refusée parce que {string}")
    public void refusee(String raison) {
        assertThat(refus).isNotNull().hasMessageContaining(raison);
    }
}
