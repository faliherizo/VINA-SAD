package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.servicerendu.OutilsDesPreuves;
import ca.vinaitsolution.telesoin.application.signature.FournisseursDeSignatureElectronique;
import ca.vinaitsolution.telesoin.application.signature.SignatureAuthentifieeInterne;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.route.AdresseNormalisee;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.DepotLieux;
import ca.vinaitsolution.telesoin.domain.servicerendu.LieuxDesPrestations;
import ca.vinaitsolution.telesoin.domain.servicerendu.SceauDeLaPreuve;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * ADR-0103 — les ports des preuves branchés sur l'existant : le sceau du fournisseur de l'établissement traduit pour le
 * suivi des services rendus, le lieu localisé par le cache puis, s'il est configuré, par le géocodeur des routes.
 */
@DisplayName("Adaptateurs des preuves de confirmation (ADR-0103)")
class AdaptateursDesPreuvesTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("ESSAI");
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2027-03-02T15:00:00Z"), ZoneOffset.UTC);
    private static final Coordonnees DOMICILE = new Coordonnees(46.8139, -71.208);

    /** Un cache des lieux en mémoire, qui compte ce qu'on y retient. */
    private static final class Lieux implements DepotLieux {
        final Map<String, Coordonnees> connus = new HashMap<>();
        final List<String> retenus = new ArrayList<>();

        @Override
        public Optional<Coordonnees> lieu(IdentifiantEtablissement etablissement, AdresseNormalisee adresse) {
            return Optional.ofNullable(connus.get(adresse.valeur()));
        }

        @Override
        public void retenir(IdentifiantEtablissement etablissement, AdresseNormalisee adresse, Coordonnees coordonnees,
                            Instant le) {
            retenus.add(adresse.valeur());
            connus.put(adresse.valeur(), coordonnees);
        }
    }

    private final FournisseursDeSignatureElectronique fournisseurs = new FournisseursDeSignatureElectronique(
            List.of(new SignatureAuthentifieeInterne(HORLOGE)), etablissement -> SignatureAuthentifieeInterne.FOURNISSEUR);

    @Test
    @DisplayName("le sceau du fournisseur de l'établissement, sur l'empreinte seule, traduit pour le suivi")
    void sceau() {
        OutilsDesPreuves outils = AdaptateursDesPreuves.outils(fournisseurs, new Lieux(), HORLOGE, " ", "");
        String empreinte = SceauDeLaPreuve.empreinteDe("Récapitulatif");

        SceauDeLaPreuve sceau = outils.scellement().sceller(ICI, empreinte);

        assertThat(sceau.fournisseur()).isEqualTo("interne");
        assertThat(sceau.empreinte()).isEqualTo(empreinte);
        assertThat(sceau.porteSur("Récapitulatif")).isTrue();
        assertThat(sceau.scelleLe()).isEqualTo(HORLOGE.instant());
        assertThat(AdaptateursDesPreuves.outils(fournisseurs, new Lieux(), HORLOGE, (String) null, null)).isNotNull();
        assertThat(AdaptateursDesPreuves.outils(fournisseurs, new Lieux(), HORLOGE, "http://geocodeur.invalide", ""))
                .as("un géocodeur configuré se construit sans être appelé").isNotNull();
    }

    @Test
    @DisplayName("sans géocodeur, seul le cache répond; rien pour un lieu vide ou jamais localisé")
    void cacheSeul() {
        Lieux cache = new Lieux();
        cache.connus.put("12, rue des érables", DOMICILE);
        LieuxDesPrestations lieux = AdaptateursDesPreuves.lieux(cache, Optional.empty(), HORLOGE);

        assertThat(lieux.localiser(ICI, "12,  RUE des Érables")).contains(DOMICILE);
        assertThat(lieux.localiser(ICI, "Ailleurs")).isEmpty();
        assertThat(lieux.localiser(ICI, " ")).isEmpty();
        assertThat(lieux.localiser(ICI, null)).isEmpty();
    }

    @Test
    @DisplayName("avec un géocodeur : il ne reçoit que l'adresse, sa réponse est retenue; introuvable, rien")
    void geocodeur() {
        Lieux cache = new Lieux();
        List<String> adresses = new ArrayList<>();
        LieuxDesPrestations lieux = AdaptateursDesPreuves.lieux(cache, Optional.of(adresse -> {
            adresses.add(adresse);
            return adresse.startsWith("12") ? Optional.of(DOMICILE) : Optional.empty();
        }), HORLOGE);

        assertThat(lieux.localiser(ICI, "12, rue des Érables")).contains(DOMICILE);
        assertThat(lieux.localiser(ICI, "12, rue des Érables")).as("le cache répond la seconde fois").contains(DOMICILE);
        assertThat(lieux.localiser(ICI, "Nulle part")).isEmpty();
        assertThat(adresses).containsExactly("12, rue des Érables", "Nulle part");
        assertThat(cache.retenus).containsExactly("12, rue des érables");
    }
}
