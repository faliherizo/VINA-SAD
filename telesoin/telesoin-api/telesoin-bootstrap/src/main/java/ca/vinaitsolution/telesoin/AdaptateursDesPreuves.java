package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.servicerendu.OutilsDesPreuves;
import ca.vinaitsolution.telesoin.application.signature.FournisseursDeSignatureElectronique;
import ca.vinaitsolution.telesoin.domain.route.AdresseNormalisee;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.DepotLieux;
import ca.vinaitsolution.telesoin.domain.route.Geocodeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.LieuxDesPrestations;
import ca.vinaitsolution.telesoin.domain.servicerendu.SceauDeLaPreuve;
import ca.vinaitsolution.telesoin.domain.signature.DocumentAHorodater;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;

/**
 * Les ports des mécanismes de confirmation à preuve (ADR-0103), branchés sur ce que la plateforme a déjà : le registre
 * des fournisseurs de signature électronique de l'ADR-0093, pour sceller la signature de l'usager avec le fournisseur
 * de l'établissement; le cache des lieux et le géocodeur des routes de l'ADR-0062, pour localiser le lieu d'une
 * prestation. Sans géocodeur configuré, seul le cache répond : un lieu jamais localisé reste « non localisé ».
 *
 * <p>Construits ici et non en bean : un enregistrement de la couche application ne se prête pas au mandataire des
 * aspects (voir ConfigurationDesRoutes).
 */
final class AdaptateursDesPreuves {

    private AdaptateursDesPreuves() {
    }

    /** Les outils, le géocodeur à son adresse s'il en a une. */
    static OutilsDesPreuves outils(FournisseursDeSignatureElectronique fournisseurs, DepotLieux lieux, Clock horloge,
                                   String geocodeur) {
        Optional<Geocodeur> configure = geocodeur == null || geocodeur.isBlank() ? Optional.empty()
                : Optional.of(ConfigurationDesRoutes.geocodeur(geocodeur, HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(5)).build()));
        return outils(fournisseurs, lieux, configure, horloge);
    }

    static OutilsDesPreuves outils(FournisseursDeSignatureElectronique fournisseurs, DepotLieux lieux,
                                   Optional<Geocodeur> geocodeur, Clock horloge) {
        return new OutilsDesPreuves((etablissement, empreinte) -> sceau(fournisseurs.sceller(etablissement,
                DocumentAHorodater.CONFIRMATION_DE_SERVICE, new EmpreinteDuContenu(empreinte))), lieux(lieux, geocodeur, horloge));
    }

    /** Le sceau du module des signatures, traduit pour le suivi des services rendus, qui n'en dépend pas. */
    static SceauDeLaPreuve sceau(SceauElectronique sceau) {
        return new SceauDeLaPreuve(sceau.fournisseur(), sceau.empreinte().hex(), sceau.signature(), sceau.horodate(),
                sceau.scelleLe());
    }

    static LieuxDesPrestations lieux(DepotLieux lieux, Optional<Geocodeur> geocodeur, Clock horloge) {
        return (etablissement, lieu) -> {
            if (lieu == null || lieu.isBlank()) {
                return Optional.empty();
            }
            AdresseNormalisee cle = new AdresseNormalisee(lieu);
            Optional<Coordonnees> connue = lieux.lieu(etablissement, cle);
            if (connue.isPresent() || geocodeur.isEmpty()) {
                return connue;
            }
            Optional<Coordonnees> trouvee = geocodeur.get().geocoder(lieu);
            trouvee.ifPresent(coordonnees -> lieux.retenir(etablissement, cle, coordonnees, horloge.instant()));
            return trouvee;
        };
    }
}
