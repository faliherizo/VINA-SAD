package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee;
import ca.vinaitsolution.telesoin.domain.identite.CertificatsDuClient;
import ca.vinaitsolution.telesoin.domain.identite.CoffreDeSecrets;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.EssaiDuFournisseur;
import ca.vinaitsolution.telesoin.domain.identite.LocataireEntra;
import ca.vinaitsolution.telesoin.domain.identite.VerificationDuFournisseur;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Essai de connexion d'un fournisseur OpenID Connect, à l'écran d'exploitation (ADR-0249) : ce qu'un aller-retour
 * exigera, vérifié à l'avance, sans personne devant l'écran.
 *
 * <p>Par les mêmes chemins que la connexion — découverte confirmée, adresses gardées contre la falsification de
 * requêtes côté serveur ({@link GardeDesAdressesSortantes}) — mais relus, cache ignoré. Le détail de chaque
 * vérification est une donnée brute (motif, nombre, date); l'écran le met en mots.
 */
public class EssaiDuFournisseurOidc implements EssaiDuFournisseur {

    private final MetadonneesOidc metadonnees;
    private final CoffreDeSecrets coffre;
    private final Clock horloge;

    public EssaiDuFournisseurOidc(MetadonneesOidc metadonnees, CoffreDeSecrets coffre, Clock horloge) {
        this.metadonnees = metadonnees;
        this.coffre = coffre;
        this.horloge = horloge;
    }

    @Override
    public Resultat essayer(ConfigurationDeFederation configuration) {
        List<Verification> verifications = new ArrayList<>();
        Optional<MetadonneesOidc.Points> points = decouvrir(configuration, verifications);
        verifications.add(points.map(this::clefs)
                .orElseGet(() -> new Verification(VerificationDuFournisseur.CLEFS_PUBLIEES, false, null)));
        if (configuration.locataire() != null) {
            verifications.add(locataire(configuration.locataire(), points));
        }
        verifications.addAll(identifiantsDuClient(configuration));
        return new Resultat(verifications);
    }

    private Optional<MetadonneesOidc.Points> decouvrir(ConfigurationDeFederation configuration,
                                                       List<Verification> verifications) {
        try {
            MetadonneesOidc.Points points = metadonnees.relire(configuration.emetteur());
            verifications.add(new Verification(VerificationDuFournisseur.DECOUVERTE, true, points.emetteur()));
            return Optional.of(points);
        } catch (AttestationRefusee refus) {
            verifications.add(new Verification(VerificationDuFournisseur.DECOUVERTE, false, refus.motif().name()));
            return Optional.empty();
        }
    }

    private Verification clefs(MetadonneesOidc.Points points) {
        try {
            int nombre = metadonnees.clefsPubliees(points.clefs());
            return new Verification(VerificationDuFournisseur.CLEFS_PUBLIEES, nombre > 0, String.valueOf(nombre));
        } catch (AttestationRefusee refus) {
            return new Verification(VerificationDuFournisseur.CLEFS_PUBLIEES, false, refus.motif().name());
        }
    }

    /** L'émetteur découvert doit nommer le locataire déclaré parmi les segments de son chemin. */
    private static Verification locataire(LocataireEntra locataire, Optional<MetadonneesOidc.Points> points) {
        boolean nomme = points.map(lus -> URI.create(lus.emetteur()).getPath().toLowerCase(Locale.ROOT))
                .filter(chemin -> List.of(chemin.split("/")).contains(locataire.valeur())).isPresent();
        return new Verification(VerificationDuFournisseur.LOCATAIRE, nomme, locataire.valeur());
    }

    private List<Verification> identifiantsDuClient(ConfigurationDeFederation configuration) {
        Optional<String> revele = coffre.reveler(configuration.secret());
        if (!configuration.parCertificat()) {
            return List.of(new Verification(VerificationDuFournisseur.IDENTIFIANTS_DU_CLIENT, revele.isPresent(),
                    null));
        }
        try {
            CertificatDuClient certificat = CertificatDuClient.lire(revele.orElse(null));
            Instant echeance = certificat.echeance();
            return List.of(new Verification(VerificationDuFournisseur.IDENTIFIANTS_DU_CLIENT, true, null),
                    new Verification(VerificationDuFournisseur.ECHEANCE_DU_CERTIFICAT,
                            !CertificatsDuClient.bientotEchu(echeance, horloge.instant()), echeance.toString()));
        } catch (AttestationRefusee illisible) {
            return List.of(new Verification(VerificationDuFournisseur.IDENTIFIANTS_DU_CLIENT, false,
                            revele.isPresent() ? illisible.motif().name() : AttestationRefusee.Motif.SECRET_INDISPONIBLE.name()),
                    new Verification(VerificationDuFournisseur.ECHEANCE_DU_CERTIFICAT, false, null));
        }
    }
}
