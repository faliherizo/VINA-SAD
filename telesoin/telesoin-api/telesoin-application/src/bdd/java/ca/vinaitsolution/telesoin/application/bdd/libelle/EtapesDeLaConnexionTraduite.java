package ca.vinaitsolution.telesoin.application.bdd.libelle;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.libelle.GererLesLibellesDeLInterface;
import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.CleDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.DepotSurchargesDeLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.SurchargeDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Étapes de « L'écran de connexion dans la langue choisie, sans session » (US-484, CE-01 à CE-04). */
public class EtapesDeLaConnexionTraduite {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final LangueDeLibelle ANGLAIS = new LangueDeLibelle("en");

    private final Map<CleDeLibelle, String> francais = new HashMap<>();
    private final Map<CleDeLibelle, String> anglais = new HashMap<>();
    private final List<SurchargeDeLibelle> historique = new ArrayList<>();
    private final DepotSurchargesDeLibelles depot = new DepotSurchargesDeLibelles() {
        @Override
        public List<SurchargeDeLibelle> historique(IdentifiantEtablissement etablissement) {
            return List.copyOf(historique);
        }

        @Override
        public void ajouter(IdentifiantEtablissement etablissement, SurchargeDeLibelle surcharge) {
            historique.add(surcharge);
        }
    };

    private GererLesLibellesDeLInterface gerer() {
        return new GererLesLibellesDeLInterface(CatalogueDesLibelles.constituer(Map.of(LangueDeLibelle.FRANCAIS,
                francais, ANGLAIS, anglais)), depot, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
    }

    @Etantdonné("les libellés livrés {string} = {string} \\/ {string}")
    public void livres(String cle, String valeurFrancaise, String valeurAnglaise) {
        francais.put(new CleDeLibelle(cle), valeurFrancaise);
        anglais.put(new CleDeLibelle(cle), valeurAnglaise);
    }

    @Etantdonné("les libellés livrés {string} = {string} en français seulement")
    public void livresEnFrancais(String cle, String valeur) {
        francais.put(new CleDeLibelle(cle), valeur);
    }

    @Quand("l'établissement renomme {string} en {string} par {string}")
    public void renomme(String cle, String langue, String valeur) {
        gerer().surcharger(new ContexteAutorisation("admin", ICI, Set.of(), Set.of(Role.ROLE_TS_ADMINISTRATION)),
                cle, langue, valeur);
    }

    @Alors("avant la connexion, {string} se lit {string} en {string}")
    public void seLit(String cle, String valeur, String langue) {
        assertThat(gerer().avantConnexion(langue)).containsEntry(cle, valeur);
    }

    @Alors("avant la connexion, aucun libellé hors de {string} n'est rendu")
    public void rienAuDela(String prefixe) {
        assertThat(gerer().avantConnexion("fr").keySet()).isNotEmpty().allMatch(cle -> cle.startsWith(prefixe));
    }
}
